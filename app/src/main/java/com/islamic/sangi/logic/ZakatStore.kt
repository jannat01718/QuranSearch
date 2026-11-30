package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** HTML `localStorage["zkSet"]` = `{ std, pu, gp, sp }`: the nisab standard, the price unit and the two prices (raw text). */
data class ZakatSettings(val std: String = "", val pu: String = "b", val gp: String = "", val sp: String = "")

/** HTML `zkHist` entry `{ date, due, net, nis, ts }` (newest first, at most [ZakatStore.MAX_HIST]). */
data class ZakatHist(val date: String, val due: Double, val net: Double, val nis: Double, val ts: Long)

/** The saved Zakat settings and the saved calculations (SharedPreferences "zakat"). Bad data falls back to the defaults, like `store.get`. */
object ZakatStore {
    private const val FILE = "zakat"
    private const val KEY_SET = "set"
    private const val KEY_HIST = "hist"
    const val MAX_HIST = 50

    private var setState: MutableStateFlow<ZakatSettings>? = null
    private var histState: MutableStateFlow<List<ZakatHist>>? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Synchronized
    private fun setSt(c: Context): MutableStateFlow<ZakatSettings> =
        setState ?: MutableStateFlow(readSet(c)).also { setState = it }

    @Synchronized
    private fun histSt(c: Context): MutableStateFlow<List<ZakatHist>> =
        histState ?: MutableStateFlow(readHist(c)).also { histState = it }

    fun settings(c: Context): StateFlow<ZakatSettings> = setSt(c)
    fun history(c: Context): StateFlow<List<ZakatHist>> = histSt(c)

    /** HTML `saveSet()`. */
    @Synchronized
    fun saveSettings(c: Context, s: ZakatSettings) {
        val o = JSONObject().put("std", s.std).put("pu", s.pu).put("gp", s.gp).put("sp", s.sp)
        prefs(c).edit().putString(KEY_SET, o.toString()).apply()
        setSt(c).value = s
    }

    /** HTML "save" action: the new entry goes first, the list is cut to 50. */
    @Synchronized
    fun addHist(c: Context, h: ZakatHist) = writeHist(c, (listOf(h) + histSt(c).value).take(MAX_HIST))

    /** HTML `h.splice(i, 1)`; an index out of range changes nothing. */
    @Synchronized
    fun removeHist(c: Context, index: Int) {
        val l = histSt(c).value
        if (index in l.indices) writeHist(c, l.filterIndexed { i, _ -> i != index })
    }

    @Synchronized
    fun clearHist(c: Context) = writeHist(c, emptyList())

    private fun writeHist(c: Context, l: List<ZakatHist>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("date", it.date).put("due", it.due).put("net", it.net).put("nis", it.nis).put("ts", it.ts)) }
        prefs(c).edit().putString(KEY_HIST, a.toString()).apply()
        histSt(c).value = l
    }

    private fun readSet(c: Context): ZakatSettings = try {
        val o = JSONObject(prefs(c).getString(KEY_SET, null) ?: "{}")
        ZakatSettings(o.optString("std", ""), o.optString("pu", "b").ifEmpty { "b" }, o.optString("gp", ""), o.optString("sp", ""))
    } catch (e: Exception) {
        ZakatSettings()
    }

    private fun readHist(c: Context): List<ZakatHist> = try {
        val a = JSONArray(prefs(c).getString(KEY_HIST, null) ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { ZakatHist(it.optString("date", ""), it.optDouble("due", 0.0), it.optDouble("net", 0.0), it.optDouble("nis", 0.0), it.optLong("ts", 0L)) }
        }
    } catch (e: Exception) {
        emptyList()
    }
}
