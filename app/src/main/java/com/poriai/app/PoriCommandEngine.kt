package com.poriai.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.util.Locale

internal data class PoriDeviceCommand(
    val kind: Kind,
    val target: String = "",
    val payload: String = "",
    val requiresConfirmation: Boolean = false,
    val confirmTitle: String = "অনুমতি দাও",
    val confirmMessage: String = "এই কাজটি চালিয়ে যাব?",
) {
    enum class Kind { OPEN_APP, OPEN_SETTINGS, WEB_SEARCH, SMS_DRAFT, SHARE_TEXT }
}

internal object PoriCommandEngine {
    private data class AppTarget(val label: String, val packageName: String, val aliases: List<String>)

    private val apps = listOf(
        AppTarget("Facebook", "com.facebook.katana", listOf("facebook", "ফেসবুক")),
        AppTarget("Messenger", "com.facebook.orca", listOf("messenger", "মেসেঞ্জার")),
        AppTarget("Instagram", "com.instagram.android", listOf("instagram", "ইনস্টাগ্রাম")),
        AppTarget("WhatsApp", "com.whatsapp", listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ")),
        AppTarget("Telegram", "org.telegram.messenger", listOf("telegram", "টেলিগ্রাম")),
        AppTarget("TikTok", "com.zhiliaoapp.musically", listOf("tiktok", "টিকটক")),
        AppTarget("YouTube", "com.google.android.youtube", listOf("youtube", "ইউটিউব")),
        AppTarget("X", "com.twitter.android", listOf("twitter", "x app", "এক্স")),
        AppTarget("Snapchat", "com.snapchat.android", listOf("snapchat", "স্ন্যাপচ্যাট")),
        AppTarget("LinkedIn", "com.linkedin.android", listOf("linkedin", "লিংকডইন")),
        AppTarget("Chrome", "com.android.chrome", listOf("chrome", "ক্রোম")),
        AppTarget("Gmail", "com.google.android.gm", listOf("gmail", "জিমেইল"))
    )

    fun parse(raw: String): PoriDeviceCommand? {
        val text = raw.trim().lowercase(Locale.ROOT)
        val openIntent = listOf("ওপেন করো", "খোলো", "চালু করো", "open ", "launch ", "খুলে দাও")
        if (openIntent.any(text::contains)) {
            val target = apps.firstOrNull { app -> app.aliases.any { alias -> text.contains(alias) } }
            if (target != null) return PoriDeviceCommand(
                PoriDeviceCommand.Kind.OPEN_APP, target.packageName, target.label
            )
            when {
                listOf("সেটিংস", "settings").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "settings")
                listOf("ওয়াইফাই", "ওয়াইফাই", "wifi", "wi-fi").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "wifi")
                listOf("ব্লুটুথ", "bluetooth").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "bluetooth")
                listOf("অ্যাক্সেসিবিলিটি", "accessibility").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "accessibility")
                listOf("লোকেশন", "location").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "location")
                listOf("অ্যালার্ম", "alarm").any(text::contains) ->
                    return PoriDeviceCommand(PoriDeviceCommand.Kind.OPEN_SETTINGS, "alarms")
            }
        }

        val sms = Regex("""(?:sms|এসএমএস|মেসেজ পাঠাও)\s*(?:to|নম্বর)?\s*(\+?[0-9][0-9 -]{5,})\s*(?:message|লিখো|বল যে|:)\s*(.+)""", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (sms != null) return PoriDeviceCommand(
            kind = PoriDeviceCommand.Kind.SMS_DRAFT,
            target = sms.groupValues[1].replace(" ", "").replace("-", ""),
            payload = sms.groupValues[2].trim(),
            requiresConfirmation = true,
            confirmTitle = "SMS খসড়া খুলব?",
            confirmMessage = "এই নম্বরে একটি SMS খসড়া খুলব: ${sms.groupValues[1]}\n\nবার্তা: ${sms.groupValues[2].trim()}\n\nPORI বার্তাটি নিজে পাঠাবে না; মেসেজিং অ্যাপে তুমি দেখে Send চাপবে।"
        )

        val sharePrefixes = listOf("শেয়ার করো:", "শেয়ার করো:", "share this:", "share:")
        val prefix = sharePrefixes.firstOrNull { raw.trim().lowercase(Locale.ROOT).startsWith(it) }
        if (prefix != null) {
            val body = raw.trim().substring(prefix.length).trim()
            if (body.isNotBlank()) return PoriDeviceCommand(
                PoriDeviceCommand.Kind.SHARE_TEXT,
                payload = body,
                requiresConfirmation = true,
                confirmTitle = "শেয়ার করার অনুমতি?",
                confirmMessage = "নিচের লেখাটি Android Share Sheet-এ পাঠানো হবে। কোন অ্যাপে শেয়ার করবে, সেটি তুমি বেছে নেবে।\n\n$body"
            )
        }

        val searchPrefix = listOf("গুগলে খোঁজো:", "ওয়েবে খোঁজো:", "ওয়েবে খোঁজো:", "search web:", "search for ")
            .firstOrNull { raw.trim().lowercase(Locale.ROOT).startsWith(it) }
        if (searchPrefix != null) {
            val query = raw.trim().substring(searchPrefix.length).trim()
            if (query.isNotBlank()) return PoriDeviceCommand(PoriDeviceCommand.Kind.WEB_SEARCH, payload = query)
        }
        return null
    }

    fun execute(context: Context, command: PoriDeviceCommand): String = runCatching {
        when (command.kind) {
            PoriDeviceCommand.Kind.OPEN_APP -> {
                val launch = context.packageManager.getLaunchIntentForPackage(command.target)
                if (launch == null) {
                    "এই অ্যাপটি ইনস্টল করা নেই অথবা Android এটি খুঁজে পায়নি।"
                } else {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    "${command.payload} খোলার নির্দেশ পাঠানো হয়েছে।"
                }
            }
            PoriDeviceCommand.Kind.OPEN_SETTINGS -> {
                val action = when (command.target) {
                    "wifi" -> Settings.ACTION_WIFI_SETTINGS
                    "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                    "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
                    "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
                    "alarms" -> "android.intent.action.SHOW_ALARMS"
                    else -> Settings.ACTION_SETTINGS
                }
                context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "${command.target} সেটিংস খোলা হয়েছে।"
            }
            PoriDeviceCommand.Kind.WEB_SEARCH -> {
                val url = Uri.parse("https://www.google.com/search?q=" + Uri.encode(command.payload))
                context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "ওয়েব সার্চ খুলেছি: ${command.payload}"
            }
            PoriDeviceCommand.Kind.SMS_DRAFT -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(command.target)}"))
                    .putExtra("sms_body", command.payload)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                "SMS খসড়া মেসেজিং অ্যাপে খোলা হয়েছে। পাঠানোর আগে প্রাপক ও লেখা যাচাই করে Send চাপো।"
            }
            PoriDeviceCommand.Kind.SHARE_TEXT -> {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, command.payload)
                }
                context.startActivity(Intent.createChooser(send, "PORI দিয়ে শেয়ার").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "শেয়ার মেনু খোলা হয়েছে। গন্তব্য অ্যাপ বেছে নিয়ে নিজে চূড়ান্তভাবে শেয়ার করো।"
            }
        }
    }.getOrElse { error ->
        "কাজটি করা যায়নি: ${error.message ?: "Android অনুমতি বা অ্যাপের সীমাবদ্ধতা"}"
    }
}
