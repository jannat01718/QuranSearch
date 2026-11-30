package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Constants of the rosary counter: 33 beads, five dhikr, the daily goals to choose from. */
object Rosary {
    const val BEADS = 33
    const val DHIKR_COUNT = 5
    val GOALS = listOf(100, 300, 500, 1000)
    const val DEFAULT_GOAL = 300
    const val DEFAULT_DHIKR = 1

    /** A count that was tapped this recently is still the same session after midnight (a late-night dhikr must not restart at 1). */
    const val SESSION_GRACE_MS = 30 * 60 * 1000L
}

/** The saved rosary state. [day] is `yyyy-M-d` (no zero padding) of the day the count belongs to. */
data class RosaryState(
    val day: String = "",
    val n: Int = 0,
    val goal: Int = Rosary.DEFAULT_GOAL,
    val dhikr: Int = Rosary.DEFAULT_DHIKR,
    /** When the last tap was counted (ms); lets a session that runs past midnight keep its count. 0 = never. */
    val ts: Long = 0L,
    /** Today's count of each dhikr ([n] is their sum). The ring and its count show the chosen dhikr's own count. */
    val per: List<Int> = List(Rosary.DHIKR_COUNT) { 0 },
    /** Vibration on each tap (on by default). */
    val vibrate: Boolean = true,
    /** The volume buttons count while the Tasbeeh page is open (off by default: it takes over the volume keys). */
    val volume: Boolean = false,
)

/** The saved rosary state (SharedPreferences "tasbeeh"). Bad values fall back: goal <= 0 -> 300, dhikr out of range -> 1. */
object TasbeehStore {
    private const val FILE = "tasbeeh"
    private const val KEY = "rosary"

    private var state: MutableStateFlow<RosaryState>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<RosaryState> =
        state ?: MutableStateFlow(read(c.applicationContext)).also { state = it }

    fun flow(c: Context): StateFlow<RosaryState> = st(c)

    @Synchronized
    fun save(c: Context, r: RosaryState) {
        val o = JSONObject().put("day", r.day).put("n", r.n).put("goal", r.goal).put("dhikr", r.dhikr).put("ts", r.ts)
            .put("per", JSONArray(r.per)).put("vib", r.vibrate).put("vol", r.volume)
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
        st(c).value = r
    }

    private fun read(c: Context): RosaryState = try {
        val o = JSONObject(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
        val goal = o.optInt("goal", Rosary.DEFAULT_GOAL).let { if (it > 0) it else Rosary.DEFAULT_GOAL }
        val dhikr = o.optInt("dhikr", Rosary.DEFAULT_DHIKR).let { if (it in 0 until Rosary.DHIKR_COUNT) it else Rosary.DEFAULT_DHIKR }
        var n = o.optInt("n", 0).coerceAtLeast(0)
        val arr = o.optJSONArray("per")
        val per = MutableList(Rosary.DHIKR_COUNT) { i -> if (arr != null && i < arr.length()) arr.optInt(i, 0).coerceAtLeast(0) else 0 }
        if (arr == null) per[dhikr] = n // saved before each dhikr had its own count: the whole count goes to the chosen one
        else n = per.sum()
        RosaryState(
            o.optString("day", ""), n, goal, dhikr, o.optLong("ts", 0L).coerceAtLeast(0L),
            per, o.optBoolean("vib", true), o.optBoolean("vol", false),
        )
    } catch (e: Exception) {
        RosaryState()
    }
}
