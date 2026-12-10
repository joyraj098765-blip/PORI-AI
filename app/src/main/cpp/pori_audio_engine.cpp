#include <jni.h>
#include <oboe/Oboe.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <memory>
#include <string>
#include <vector>

namespace {
constexpr int32_t kInputPcmRate = 16000;
constexpr int32_t kModelPcmRate = 24000;
constexpr size_t kInputCapacity = 16384;
constexpr size_t kOutputCapacity = 32768;
constexpr size_t kInputMask = kInputCapacity - 1;
constexpr size_t kOutputMask = kOutputCapacity - 1;

int16_t toPcm16(float value) {
    value = std::max(-1.0f, std::min(1.0f, value));
    return static_cast<int16_t>(std::lrintf(value * 32767.0f));
}

class PoriAudioEngine final : public oboe::AudioStreamDataCallback,
                              public oboe::AudioStreamErrorCallback {
public:
    bool start() {
        if (running_.exchange(true)) return true;

        oboe::AudioStreamBuilder inputBuilder;
        inputBuilder.setDirection(oboe::Direction::Input)
            ->setChannelCount(1)
            ->setFormat(oboe::AudioFormat::Float)
            ->setInputPreset(oboe::InputPreset::VoiceRecognition)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setDataCallback(this)
            ->setErrorCallback(this);

        if (!openWithFallback(inputBuilder, inputStream_)) {
            running_.store(false);
            return false;
        }

        oboe::AudioStreamBuilder outputBuilder;
        outputBuilder.setDirection(oboe::Direction::Output)
            ->setChannelCount(1)
            ->setFormat(oboe::AudioFormat::Float)
            ->setUsage(oboe::Usage::Assistant)
            ->setContentType(oboe::ContentType::Speech)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setDataCallback(this)
            ->setErrorCallback(this);

        if (!openWithFallback(outputBuilder, outputStream_)) {
            closeStreams();
            running_.store(false);
            return false;
        }

        inputDeviceRate_ = inputStream_->getSampleRate();
        outputDeviceRate_ = outputStream_->getSampleRate();
        inputFramesPerBurst_ = inputStream_->getFramesPerBurst();
        outputFramesPerBurst_ = outputStream_->getFramesPerBurst();
        droppedInputSamples_.store(0, std::memory_order_relaxed);
        outputUnderrunFrames_.store(0, std::memory_order_relaxed);
        outputConsumedSamples_.store(0, std::memory_order_relaxed);
        inputPhase_ = 0.0;
        outputPhase_ = 0.0;
        inputFilter_ = 0.0f;
        outputPrimed_ = false;
        flushRequested_.store(false);
        streamError_.store(false, std::memory_order_relaxed);
        inputRead_.store(0);
        inputWrite_.store(0);
        outputRead_.store(0);
        outputWrite_.store(0);

        if (inputStream_->requestStart() != oboe::Result::OK ||
            outputStream_->requestStart() != oboe::Result::OK) {
            closeStreams();
            running_.store(false);
            return false;
        }
        return true;
    }

    void stop() {
        if (!running_.exchange(false)) return;
        closeStreams();
        inputRead_.store(0);
        inputWrite_.store(0);
        outputRead_.store(0);
        outputWrite_.store(0);
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream,
                                           void* audioData,
                                           int32_t numFrames) override {
        if (!running_.load(std::memory_order_relaxed)) {
            if (stream->getDirection() == oboe::Direction::Output) {
                std::fill_n(static_cast<float*>(audioData),
                            static_cast<size_t>(numFrames * stream->getChannelCount()), 0.0f);
            }
            return oboe::DataCallbackResult::Continue;
        }

        if (stream->getDirection() == oboe::Direction::Input) {
            capture(static_cast<const float*>(audioData), numFrames,
                    stream->getChannelCount(), stream->getSampleRate());
        } else {
            render(static_cast<float*>(audioData), numFrames,
                   stream->getChannelCount(), stream->getSampleRate());
        }
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream*, oboe::Result) override {
        streamError_.store(true, std::memory_order_relaxed);
    }

    jbyteArray readInput(JNIEnv* env, jint requestedBytes) {
        if (requestedBytes <= 0 || (requestedBytes & 1) != 0) return nullptr;
        const size_t count = static_cast<size_t>(requestedBytes / 2);
        const size_t read = inputRead_.load(std::memory_order_relaxed);
        const size_t write = inputWrite_.load(std::memory_order_acquire);
        if (write - read < count) return nullptr;

        std::vector<int16_t> local(count);
        for (size_t i = 0; i < count; ++i) {
            local[i] = inputRing_[(read + i) & kInputMask];
        }
        inputRead_.store(read + count, std::memory_order_release);

        jbyteArray result = env->NewByteArray(requestedBytes);
        if (result == nullptr) return nullptr;
        env->SetByteArrayRegion(result, 0, requestedBytes,
                                reinterpret_cast<const jbyte*>(local.data()));
        return result;
    }

    jint writeOutput(JNIEnv* env, jbyteArray source, jint requestedBytes) {
        if (source == nullptr || requestedBytes <= 0 || (requestedBytes & 1) != 0) return 0;
        const jint bytes = std::min(requestedBytes, env->GetArrayLength(source)) & ~1;
        if (bytes <= 0) return 0;

        jbyte* raw = env->GetByteArrayElements(source, nullptr);
        if (raw == nullptr) return 0;
        const auto* samples = reinterpret_cast<const int16_t*>(raw);
        const size_t count = static_cast<size_t>(bytes / 2);
        size_t write = outputWrite_.load(std::memory_order_relaxed);
        const size_t read = outputRead_.load(std::memory_order_acquire);
        size_t accepted = 0;
        while (accepted < count && write - read < kOutputCapacity - 1) {
            outputRing_[write & kOutputMask] = samples[accepted++];
            ++write;
        }
        outputWrite_.store(write, std::memory_order_release);
        env->ReleaseByteArrayElements(source, raw, JNI_ABORT);
        return static_cast<jint>(accepted * 2);
    }

    bool hasError() const { return streamError_.load(std::memory_order_relaxed); }

    std::string stats() const {
        return "input_rate=" + std::to_string(inputDeviceRate_) +
            " output_rate=" + std::to_string(outputDeviceRate_) +
            " input_burst=" + std::to_string(inputFramesPerBurst_) +
            " output_burst=" + std::to_string(outputFramesPerBurst_) +
            " input_dropped_samples=" + std::to_string(droppedInputSamples_.load(std::memory_order_relaxed)) +
            " output_ring_empty_sample_count=" + std::to_string(outputUnderrunFrames_.load(std::memory_order_relaxed)) +
            " output_consumed_samples=" + std::to_string(outputConsumedSamples_.load(std::memory_order_relaxed));
    }

    void flushOutput() {
        // The real-time output callback remains the sole writer of outputRead_.
        flushRequested_.store(true, std::memory_order_release);
    }

private:
    template <typename Builder>
    bool openWithFallback(Builder& builder,
                          std::shared_ptr<oboe::AudioStream>& stream) {
        builder.setSharingMode(oboe::SharingMode::Exclusive);
        oboe::Result result = builder.openStream(stream);
        if (result == oboe::Result::OK && stream) return true;
        stream.reset();
        builder.setSharingMode(oboe::SharingMode::Shared);
        result = builder.openStream(stream);
        return result == oboe::Result::OK && stream != nullptr;
    }

    void closeStreams() {
        if (inputStream_) {
            inputStream_->requestStop();
            inputStream_->close();
            inputStream_.reset();
        }
        if (outputStream_) {
            outputStream_->requestStop();
            outputStream_->close();
            outputStream_.reset();
        }
    }

    void pushInput(int16_t sample) {
        const size_t write = inputWrite_.load(std::memory_order_relaxed);
        const size_t read = inputRead_.load(std::memory_order_acquire);
        if (write - read >= kInputCapacity - 1) {
            droppedInputSamples_.fetch_add(1, std::memory_order_relaxed);
            return;
        }
        inputRing_[write & kInputMask] = sample;
        inputWrite_.store(write + 1, std::memory_order_release);
    }

    bool popOutput(int16_t& sample) {
        const size_t read = outputRead_.load(std::memory_order_relaxed);
        const size_t write = outputWrite_.load(std::memory_order_acquire);
        if (read == write) return false;
        sample = outputRing_[read & kOutputMask];
        outputConsumedSamples_.fetch_add(1, std::memory_order_relaxed);
        outputRead_.store(read + 1, std::memory_order_release);
        return true;
    }

    void capture(const float* data, int32_t frames, int32_t channels, int32_t rate) {
        if (data == nullptr || channels <= 0 || rate <= 0) return;
        for (int32_t frame = 0; frame < frames; ++frame) {
            float mono = 0.0f;
            for (int32_t channel = 0; channel < channels; ++channel) {
                mono += data[frame * channels + channel];
            }
            mono /= static_cast<float>(channels);
            // Lightweight anti-alias smoothing before converting device rate to 16 kHz.
            inputFilter_ += 0.5f * (mono - inputFilter_);
            inputPhase_ += static_cast<double>(kInputPcmRate);
            if (inputPhase_ >= static_cast<double>(rate)) {
                inputPhase_ -= static_cast<double>(rate);
                pushInput(toPcm16(inputFilter_));
            }
        }
    }

    void render(float* output, int32_t frames, int32_t channels, int32_t rate) {
        if (output == nullptr || channels <= 0 || rate <= 0) return;
        if (flushRequested_.exchange(false, std::memory_order_acq_rel)) {
            outputRead_.store(outputWrite_.load(std::memory_order_acquire),
                              std::memory_order_release);
            outputPrimed_ = false;
            outputPhase_ = 0.0;
        }

        if (!outputPrimed_) {
            int16_t first = 0, second = 0;
            if (!popOutput(first) || !popOutput(second)) {
                std::fill_n(output, static_cast<size_t>(frames * channels), 0.0f);
                outputUnderrunFrames_.fetch_add(static_cast<uint64_t>(frames), std::memory_order_relaxed);
                return;
            }
            outputCurrent_ = static_cast<float>(first) / 32768.0f;
            outputNext_ = static_cast<float>(second) / 32768.0f;
            outputPrimed_ = true;
        }

        for (int32_t frame = 0; frame < frames; ++frame) {
            const float fraction = static_cast<float>(outputPhase_ / static_cast<double>(rate));
            const float sample = outputCurrent_ + (outputNext_ - outputCurrent_) * fraction;
            for (int32_t channel = 0; channel < channels; ++channel) {
                output[frame * channels + channel] = sample;
            }
            outputPhase_ += static_cast<double>(kModelPcmRate);
            while (outputPhase_ >= static_cast<double>(rate)) {
                outputPhase_ -= static_cast<double>(rate);
                outputCurrent_ = outputNext_;
                int16_t next = 0;
                if (popOutput(next)) {
                    outputNext_ = static_cast<float>(next) / 32768.0f;
                } else {
                    outputNext_ = 0.0f;
                    outputUnderrunFrames_.fetch_add(1, std::memory_order_relaxed);
                }
            }
        }
    }

    std::shared_ptr<oboe::AudioStream> inputStream_;
    std::shared_ptr<oboe::AudioStream> outputStream_;
    std::atomic<bool> running_{false};
    std::atomic<bool> streamError_{false};
    std::atomic<bool> flushRequested_{false};
    std::atomic<uint64_t> droppedInputSamples_{0};
    std::atomic<uint64_t> outputUnderrunFrames_{0};
    std::atomic<uint64_t> outputConsumedSamples_{0};
    int32_t inputDeviceRate_ = 0;
    int32_t outputDeviceRate_ = 0;
    int32_t inputFramesPerBurst_ = 0;
    int32_t outputFramesPerBurst_ = 0;

    std::vector<int16_t> inputRing_ = std::vector<int16_t>(kInputCapacity);
    std::vector<int16_t> outputRing_ = std::vector<int16_t>(kOutputCapacity);
    std::atomic<size_t> inputRead_{0}, inputWrite_{0};
    std::atomic<size_t> outputRead_{0}, outputWrite_{0};

    double inputPhase_ = 0.0;
    double outputPhase_ = 0.0;
    float inputFilter_ = 0.0f;
    float outputCurrent_ = 0.0f;
    float outputNext_ = 0.0f;
    bool outputPrimed_ = false;
};

PoriAudioEngine* engineFrom(jlong handle) {
    return reinterpret_cast<PoriAudioEngine*>(handle);
}
} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeCreate(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new PoriAudioEngine());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeStart(JNIEnv*, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    return engine != nullptr && engine->start() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeReadInput(JNIEnv* env, jobject,
                                                        jlong handle, jint requestedBytes) {
    auto* engine = engineFrom(handle);
    return engine == nullptr ? nullptr : engine->readInput(env, requestedBytes);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeWriteOutput(JNIEnv* env, jobject,
                                                          jlong handle, jbyteArray source,
                                                          jint requestedBytes) {
    auto* engine = engineFrom(handle);
    return engine == nullptr ? 0 : engine->writeOutput(env, source, requestedBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeGetStats(JNIEnv* env, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    if (engine == nullptr) return env->NewStringUTF("native_engine=unavailable");
    const std::string value = engine->stats();
    return env->NewStringUTF(value.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeHasError(JNIEnv*, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    return engine != nullptr && engine->hasError() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeFlushOutput(JNIEnv*, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    if (engine != nullptr) engine->flushOutput();
}

extern "C" JNIEXPORT void JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeStop(JNIEnv*, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    if (engine != nullptr) engine->stop();
}

extern "C" JNIEXPORT void JNICALL
Java_com_poriai_app_PoriOboeAudioEngine_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    auto* engine = engineFrom(handle);
    if (engine != nullptr) {
        engine->stop();
        delete engine;
    }
}
