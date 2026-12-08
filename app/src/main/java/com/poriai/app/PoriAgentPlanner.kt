package com.poriai.app

import java.util.Locale

/**
 * Safe first-stage agent planner. It creates a visible, task-specific checklist only;
 * it does not execute external actions, run shell commands, or bypass user approval.
 */
internal object PoriAgentPlanner {
    fun plan(goal: String): List<String> {
        val clean = goal.trim()
        if (clean.isBlank()) return emptyList()

        val text = clean.lowercase(Locale.ROOT)
        val steps = when {
            containsAny(text, "error", "সমস্যা", "ভুল", "কাজ করছে না", "fix", "troubleshoot") ->
                listOf(
                    "সমস্যাটি ও প্রত্যাশিত আচরণ নির্দিষ্ট করা",
                    "ত্রুটি পুনরুৎপাদন করে প্রমাণ ও সম্ভাব্য কারণ সংগ্রহ",
                    "সর্বনিম্ন ঝুঁকির সংশোধন প্রস্তাব",
                    "মূল পরীক্ষা ও regression পরীক্ষা চালানো"
                )
            containsAny(text, "তুলনা", "কোনটা ভালো", "compare", "versus", "সিদ্ধান্ত") ->
                listOf(
                    "বিকল্প ও ব্যবহারকারীর অগ্রাধিকার নির্ধারণ",
                    "একই মানদণ্ডে খরচ, সুবিধা ও সীমাবদ্ধতা তুলনা",
                    "ঝুঁকি ও অনিশ্চয়তা যাচাই",
                    "প্রমাণভিত্তিক সুপারিশ এবং trade-off জানানো"
                )
            containsAny(text, "research", "গবেষণা", "যাচাই", "তথ্য", "source") ->
                listOf(
                    "প্রশ্ন ও প্রয়োজনীয় প্রমাণ নির্ধারণ",
                    "বিশ্বস্ত ও সাম্প্রতিক উৎস সংগ্রহ",
                    "উৎসগুলোর দাবি মিলিয়ে দেখা",
                    "যা যাচাই হয়েছে ও যা অনিশ্চিত তা আলাদা করে জানানো"
                )
            containsAny(text, "remind", "রিমাইন্ডার", "মনে করিয়ে", "schedule", "সময়সূচি") ->
                listOf(
                    "কাজ, তারিখ ও সময় স্পষ্ট করা",
                    "সময় অঞ্চল ও notification permission যাচাই",
                    "ব্যবহারকারীর নিশ্চিতকরণের পর reminder তৈরি",
                    "সংরক্ষিত reminder ও notification ফলাফল যাচাই"
                )
            containsAny(text, "তৈরি", "বানাও", "করো", "build", "create", "develop", "implement") ->
                listOf(
                    "লক্ষ্য, গ্রহণযোগ্যতার মানদণ্ড ও সীমাবদ্ধতা নির্ধারণ",
                    "প্রয়োজনীয় উপাদান, API, অনুমতি ও নির্ভরতা যাচাই",
                    "ছোট ও পর্যালোচনাযোগ্য ধাপে বাস্তবায়ন",
                    "স্বয়ংক্রিয় পরীক্ষা ও বাস্তব ফলাফল যাচাই"
                )
            else ->
                listOf(
                    "অনুরোধ ও সফলতার মানদণ্ড বোঝা",
                    "প্রাসঙ্গিক তথ্য ও নির্ভরতা যাচাই",
                    "যাচাইযোগ্য ধাপে কাজ সম্পন্ন করা",
                    "ফলাফল, সীমাবদ্ধতা ও পরবর্তী পদক্ষেপ জানানো"
                )
        }

        return steps + "বাহ্যিক, সংবেদনশীল বা অপরিবর্তনীয় কাজের আগে ব্যবহারকারীর অনুমতি নেওয়া"
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { text.contains(it) }
}
