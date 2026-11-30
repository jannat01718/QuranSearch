package com.islamic.sangi.logic

import android.content.Context

/**
 * Remembers which alerts were already handled, so the alarm, the
 * catch-up at app start / boot and a settings change never show the same alert twice. Kept in SharedPreferences
 * (not DataStore) because the answer is needed synchronously inside a broadcast receiver.
 */
object AlertFired {
    private const val FILE = "alert_state"
    private const val KEY = "fired"
    private const val KEEP_DAYS = 2L

    /** Takes the mark back, so a later pass (app start, next alarm) may still show an alert whose delivery threw. */
    @Synchronized
    fun unmark(c: Context, e: AlertEvent) {
        val sp = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val cur = sp.getStringSet(KEY, emptySet()) ?: return
        if (e.id !in cur) return
        sp.edit().putStringSet(KEY, cur.filterTo(HashSet()) { it != e.id }).commit()
    }

    /** Returns true if [e] was not marked before (the caller may now show it); false if it was already handled. */
    @Synchronized
    fun mark(c: Context, e: AlertEvent): Boolean {
        val sp = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val cur = sp.getStringSet(KEY, emptySet()) ?: emptySet()
        if (e.id in cur) return false
        // ids start with the epoch day: forget everything older than 2 days (and anything unreadable)
        val keep = cur.filterTo(HashSet()) {
            val d = it.substringBefore(':').toLongOrNull()
            d != null && d >= e.day - KEEP_DAYS && d <= e.day + KEEP_DAYS
        }
        keep += e.id
        sp.edit().putStringSet(KEY, keep).commit()
        return true
    }
}
