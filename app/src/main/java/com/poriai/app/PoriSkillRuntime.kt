package com.poriai.app

import android.content.Context
import android.content.Intent
import android.net.Uri

enum class PoriSkillId { OPEN_WEB, DIAL_NUMBER, COMPOSE_SMS, COMPOSE_EMAIL, OPEN_MAPS }

data class PoriSkill(val id: PoriSkillId, val title: String, val description: String)

object PoriSkillRuntime {
    val skills = listOf(
        PoriSkill(PoriSkillId.OPEN_WEB, "ওয়েবসাইট খোলা", "নির্বাচিত HTTPS ওয়েবসাইট ব্রাউজারে খুলবে"),
        PoriSkill(PoriSkillId.DIAL_NUMBER, "ফোন নম্বর ডায়াল", "ডায়ালার খুলবে; কল নিজে থেকে হবে না"),
        PoriSkill(PoriSkillId.COMPOSE_SMS, "SMS লেখা", "SMS অ্যাপ খুলবে; পাঠানোর আগে নিজে যাচাই করবে"),
        PoriSkill(PoriSkillId.COMPOSE_EMAIL, "ইমেইল লেখা", "ইমেইল অ্যাপে খসড়া খুলবে"),
        PoriSkill(PoriSkillId.OPEN_MAPS, "ম্যাপে খোঁজা", "নির্বাচিত জায়গা Maps-এ খুঁজবে")
    )

    fun execute(context: Context, id: PoriSkillId, input: String): Result<Unit> = runCatching {
        val value = input.trim()
        val intent = when (id) {
            PoriSkillId.OPEN_WEB -> {
                val url = if (value.startsWith("https://")) value else "https://$value"
                require(Uri.parse(url).scheme == "https" && Uri.parse(url).host != null) { "শুধু বৈধ HTTPS ঠিকানা ব্যবহার করো।" }
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            PoriSkillId.DIAL_NUMBER -> {
                require(value.matches(Regex("[+0-9() .-]{3,24}"))) { "সঠিক ফোন নম্বর লিখো।" }
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$value"))
            }
            PoriSkillId.COMPOSE_SMS -> {
                require(value.isNotBlank()) { "SMS-এর প্রাপক নম্বর লিখো।" }
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$value"))
            }
            PoriSkillId.COMPOSE_EMAIL -> {
                require(value.contains("@") && value.length <= 254) { "সঠিক ইমেইল ঠিকানা লিখো।" }
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$value"))
            }
            PoriSkillId.OPEN_MAPS -> {
                require(value.isNotBlank()) { "জায়গার নাম লিখো।" }
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(value)))
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        check(intent.resolveActivity(context.packageManager) != null) { "এই কাজের জন্য কোনো উপযুক্ত অ্যাপ পাওয়া যায়নি।" }
        context.startActivity(intent)
    }
}
