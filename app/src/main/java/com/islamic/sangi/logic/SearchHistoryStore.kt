package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/** The last Quran searches the person opened a result from (SharedPreferences "search_history"), newest first, at most [MAX]. */
object SearchHistoryStore {
    private const val FILE = "search_history"
    private const val KEY = "quran"
    const val MAX = 8

    private var state: MutableStateFlow<List<String>>? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Synchronized
    private fun st(c: Context): MutableStateFlow<List<String>> = state ?: MutableStateFlow(read(c)).also { state = it }

    fun flow(c: Context): StateFlow<List<String>> = st(c)

    /** Puts [q] first (an older copy of the same text is dropped). Blank text is ignored. */
    @Synchronized
    fun add(c: Context, q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        val next = (listOf(t) + st(c).value.filterNot { it.equals(t, ignoreCase = true) }).take(MAX)
        write(c, next)
    }

    @Synchronized
    fun clear(c: Context) = write(c, emptyList())

    private fun write(c: Context, list: List<String>) {
        st(c).value = list
        prefs(c).edit().putString(KEY, JSONArray(list).toString()).apply()
    }

    /** Bad or missing data = no history. */
    private fun read(c: Context): List<String> = runCatching {
        val a = JSONArray(prefs(c).getString(KEY, "[]") ?: "[]")
        (0 until a.length()).map { a.getString(it) }.filter { it.isNotBlank() }.take(MAX)
    }.getOrDefault(emptyList())
}
