package com.wordtalk.app.data

import android.content.Context

/**
 * 学习节奏偏好（存 SharedPreferences，不联网）。
 * 目前只有一个值：每天新学几个词。0 = 今天只复习，不学新词。
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("wordtalk_prefs", Context.MODE_PRIVATE)

    fun newWordsPerDay(): Int = sp.getInt(KEY_NEW, DEFAULT_NEW).coerceIn(0, MAX_NEW)

    fun setNewWordsPerDay(n: Int) {
        sp.edit().putInt(KEY_NEW, n.coerceIn(0, MAX_NEW)).apply()
    }

    /** 新词推进到的位置：从词表的第几个开始学。 */
    fun wordCursor(): Int = sp.getInt(KEY_CURSOR, 0)

    fun setWordCursor(n: Int) {
        sp.edit().putInt(KEY_CURSOR, n.coerceAtLeast(0)).apply()
    }

    /** 触感反馈开关，默认开。 */
    fun haptics(): Boolean = sp.getBoolean(KEY_HAPTICS, true)

    fun setHaptics(on: Boolean) {
        sp.edit().putBoolean(KEY_HAPTICS, on).apply()
    }

    /** 第一次启动说明只看一次；清数据后重新出现。 */
    fun onboardingSeen(): Boolean = sp.getBoolean(KEY_ONBOARDING, false)

    fun setOnboardingSeen() {
        sp.edit().putBoolean(KEY_ONBOARDING, true).apply()
    }

    // ---------- 阅读进度（2026-12-01）----------
    // 每篇文章只记「读完没有 + 读后题得分」，不把整篇文章正文再存一遍。

    fun readingReadIds(): Set<String> =
        sp.getStringSet(KEY_READING_READ, emptySet())?.toSet() ?: emptySet()

    fun isReadingRead(id: String): Boolean = readingReadIds().contains(id)

    fun markReadingRead(id: String, score: Int) {
        val set = readingReadIds().toMutableSet()
        set.add(id)
        sp.edit()
            .putStringSet(KEY_READING_READ, set)
            .putInt(KEY_READING_SCORE + id, score)
            .apply()
    }

    fun readingScore(id: String): Int = sp.getInt(KEY_READING_SCORE + id, -1)

    companion object {
        private const val KEY_NEW = "new_words_per_day"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_CURSOR = "word_cursor"
        private const val KEY_ONBOARDING = "onboarding_seen"
        private const val KEY_READING_READ = "reading_read_ids"
        private const val KEY_READING_SCORE = "reading_score_"
        const val DEFAULT_NEW = 8
        const val MAX_NEW = 20
    }
}
