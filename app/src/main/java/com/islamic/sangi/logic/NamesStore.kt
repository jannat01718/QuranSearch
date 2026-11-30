package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** HTML `localStorage.namesDone` (`{ "<index>": 1 }`): the names marked as learned, as a set of 0-based indexes. */
object NamesStore {
    private const val FILE = "names"
    private const val KEY = "done"

    private var state: MutableStateFlow<Set<Int>>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<Set<Int>> =
        state ?: MutableStateFlow(read(c.applicationContext)).also { state = it }

    fun flow(c: Context): StateFlow<Set<Int>> = st(c)

    fun set(c: Context, i: Int, learned: Boolean) {
        val s = st(c)
        write(c, if (learned) s.value + i else s.value - i)
    }

    fun clear(c: Context) = write(c, emptySet())

    @Synchronized
    private fun write(c: Context, v: Set<Int>) {
        val o = JSONObject()
        v.sorted().forEach { o.put(it.toString(), 1) }
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
        st(c).value = v
    }

    private fun read(c: Context): Set<Int> = try {
        val o = JSONObject(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
        o.keys().asSequence().mapNotNull { it.toIntOrNull() }.filter { it in 0 until NamesData.all.size }.toSet()
    } catch (e: Exception) {
        emptySet()
    }
}
