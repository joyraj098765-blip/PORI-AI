cmake_minimum_required(VERSION 3.22.1)
project(pori_audio LANGUAGES CXX)

add_library(pori_audio SHARED pori_audio_engine.cpp)
find_package(oboe REQUIRED CONFIG)
target_compile_features(pori_audio PRIVATE cxx_std_17)
target_compile_options(pori_audio PRIVATE -O3 -Wall -Wextra)
target_link_libraries(pori_audio PRIVATE oboe::oboe log android)
