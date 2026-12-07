package com.poriai.app

/**
 * Safe first-stage agent planner. It creates a visible checklist only;
 * it does not execute external actions or run shell commands.
 */
internal object PoriAgentPlanner {
    fun plan(goal: String): List<String> {
        val clean = goal.trim()
        if (clean.isBlank()) return emptyList()
        return listOf(
            "লক্ষ্যটি বুঝে প্রয়োজনীয় তথ্য যাচাই করা",
            "কাজটিকে ছোট ও যাচাইযোগ্য ধাপে ভাগ করা",
            "প্রতিটি ধাপের ফলাফল পরীক্ষা করা",
            "বাহ্যিক পরিবর্তন বা সংবেদনশীল কাজের আগে আপনার অনুমতি নেওয়া"
        )
    }
}
