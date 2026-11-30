package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One entry of the inbox: HTML `{ title, body, t }`. */
data class Notice(val title: String, val body: String, val at: Long)

/**
 * HTML `NOTICE_KEY = "ic:notices"` with `addNotice(title, body)` and the "Clear all" click:
 * the alerts that were shown, newest first, at most 30. Test alerts are never added (HTML `tag !== "ic-test"`).
 *
 * Kept in SharedPreferences (not DataStore) like [AlertFired]: an alert can arrive inside a broadcast receiver, where the
 * answer must be written synchronously. The page reads [flow], so it updates at once when an alert arrives while it is open.
 */
object NoticeStore {
    private const val FILE = "notice_inbox"
    private const val KEY = "list"
    private const val MAX = 30 // HTML list.slice(0, 30)

    private var state: MutableStateFlow<List<Notice>>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<List<Notice>> =
        state ?: MutableStateFlow(read(c.applicationContext)).also { state = it }

    /** The saved inbox, newest first. */
    fun flow(c: Context): StateFlow<List<Notice>> = st(c)

    /** HTML addNotice(title, body): put it first, keep the newest 30. */
    @Synchronized
    fun add(c: Context, title: String, body: String, at: Long = System.currentTimeMillis()) {
        val s = st(c)
        val next = (listOf(Notice(title, body, at)) + s.value).take(MAX)
        write(c.applicationContext, next)
        s.value = next
    }

    /** HTML `#noticeClear` click. */
    @Synchronized
    fun clear(c: Context) {
        val s = st(c)
        write(c.applicationContext, emptyList())
        s.value = emptyList()
    }

    private fun read(c: Context): List<Notice> {
        val raw = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                Notice(o.getString("title"), o.getString("body"), o.getLong("t"))
            }.take(MAX)
        } catch (e: Exception) {
            emptyList() // unreadable: start again, like store.get() falling back to []
        }
    }

    private fun write(c: Context, list: List<Notice>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("title", it.title).put("body", it.body).put("t", it.at)) }
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).commit()
    }
}
