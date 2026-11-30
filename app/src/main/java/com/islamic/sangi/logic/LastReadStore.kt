package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** HTML `last` ({ s, a }): the ayah marked as "last read". null = nothing read yet (HTML `last.none`). */
data class LastRead(val s: Int, val a: Int)

/**
 * HTML `ic:last` ({ s, a }): the ayah the person marked with the flag button in the reader.
 * null = "nothing read yet" (HTML `none`). Invalid values count as nothing (HTML okRef).
 */
object LastReadStore {
    private const val FILE = "lastread"
    private const val KEY = "last"

    private var state: MutableStateFlow<LastRead?>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<LastRead?> =
        state ?: MutableStateFlow(load(c.applicationContext)).also { state = it }

    fun flow(c: Context): StateFlow<LastRead?> = st(c)

    fun read(c: Context): LastRead? = st(c).value

    @Synchronized
    fun write(c: Context, s: Int, a: Int) {
        if (!BookmarkStore.okRef(s, a)) return
        val flow = st(c)
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, JSONObject().put("s", s).put("a", a).toString()).apply()
        flow.value = LastRead(s, a)
    }

    private fun load(c: Context): LastRead? {
        val raw = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return null
        return try {
            val o = JSONObject(raw)
            val s = o.optInt("s", 0)
            val a = o.optInt("a", 0)
            if (BookmarkStore.okRef(s, a)) LastRead(s, a) else null
        } catch (e: Exception) {
            null
        }
    }
}
