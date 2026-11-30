package com.islamic.sangi.logic

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/**
 * What the Tasbeeh page shows. [tick] goes up by one on every counted tap (the screen plays the bead pop and the ripple when it
 * changes); it is not saved.
 */
data class TasbeehUiState(
    val n: Int = 0,
    val goal: Int = Rosary.DEFAULT_GOAL,
    val dhikr: Int = Rosary.DEFAULT_DHIKR,
    val tick: Int = 0,
    /** Today's count of the chosen dhikr (the ring and the number in it). [n] is the total of all of them. */
    val cur: Int = 0,
    val vibrate: Boolean = true,
    val volume: Boolean = false,
) {
    /** How many beads are gold (1..33; the count wraps every 33). */
    val lit: Int get() = if (cur == 0) 0 else ((cur - 1) % Rosary.BEADS) + 1

    /** Whole percent of the goal, 0..100. Integer maths, so 29 of 100 is exactly 29 (no floating-point rounding). */
    val pct: Int get() = minOf(100L, n.toLong() * 100 / goal).toInt()

    private fun latin(v: Int) = String.format(Locale.US, "%,d", v)

    /** Length of the Latin text, which picks the font size of the count (>= 4 / >= 6 characters). */
    val countLength: Int get() = latin(cur).length

    /** The number inside the ring: the chosen dhikr's count. */
    val countText: String get() = Bn.digits(latin(cur))

    /** The total of the day, for the progress card. */
    val totalText: String get() = Bn.digits(latin(n))
    val goalText: String get() = Bn.digits(latin(goal))
    val progText: String get() = totalText + " / " + goalText
    val pctText: String get() = Bn.digits("$pct%")

    /** 0 = "Tap to begin", 1 = "Keep going", 2 = "Daily goal complete". */
    val message: Int get() = if (n == 0) 0 else if (n >= goal) 2 else 1
}

/** Logic of the Tasbeeh page: rolling the day, counting, undo, the settings and Reset. */
class TasbeehViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tick = MutableStateFlow(0)

    /** The clock the page works from. It moves every minute and whenever the page comes back, so the day change is noticed. */
    private val clock = MutableStateFlow(System.currentTimeMillis())

    init {
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                clock.value = System.currentTimeMillis()
            }
        }
    }

    val state: StateFlow<TasbeehUiState> = combine(TasbeehStore.flow(app), tick, clock) { r, t, _ -> ui(r, t) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ui(TasbeehStore.flow(app).value, 0))

    /** The key of today's date: `yyyy-M-d`. */
    private fun today(): String {
        val c = Calendar.getInstance()
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"
    }

    /** The last tap was so recent that the count goes on over midnight instead of starting again. */
    private fun sameSession(r: RosaryState): Boolean {
        val age = System.currentTimeMillis() - r.ts
        return r.n > 0 && r.ts > 0 && age in 0..Rosary.SESSION_GRACE_MS
    }

    /** A new day starts at 0, unless the count is a session that is still going (see [sameSession]). */
    private fun rolled(r: RosaryState): RosaryState = when {
        r.day == today() -> r
        sameSession(r) -> r.copy(day = today())
        else -> r.copy(day = today(), n = 0, per = ZERO)
    }

    private fun ui(r: RosaryState, t: Int): TasbeehUiState {
        // a stale day shows 0 even before anything rolls it
        val live = r.day == today() || sameSession(r)
        val n = if (live) r.n else 0
        val cur = if (live) r.per.getOrElse(r.dhikr) { 0 } else 0
        return TasbeehUiState(n, r.goal, r.dhikr, t, cur, r.vibrate, r.volume)
    }

    private val ZERO = List(Rosary.DHIKR_COUNT) { 0 }

    private fun current() = rolled(TasbeehStore.flow(app).value)

    /** The page was opened or came back to the front: roll the day, save it and refresh what is shown. */
    fun onShow() {
        clock.value = System.currentTimeMillis()
        val r = TasbeehStore.flow(app).value
        val x = rolled(r)
        if (x != r) TasbeehStore.save(app, x)
    }

    /** One count more with vibration; true when the daily goal was reached with this tap (the screen shows the toast). */
    fun count(): Boolean {
        val r = current().let {
            val per = it.per.toMutableList().also { p -> p[it.dhikr] = p[it.dhikr] + 1 }
            it.copy(n = it.n + 1, per = per, ts = System.currentTimeMillis())
        }
        TasbeehStore.save(app, r)
        tick.value = tick.value + 1
        val reached = r.n == r.goal
        if (r.vibrate) {
            when {
                reached -> vibrate(longArrayOf(0, 30, 60, 30))
                r.per[r.dhikr] % Rosary.BEADS == 0 -> vibrate(longArrayOf(0, 20, 40, 20)) // a full round of 33 of this dhikr
                else -> vibrate(null)
            }
        }
        return reached
    }

    /** One count back of the chosen dhikr (a wrong tap), never below 0. No vibration, no bead animation. */
    fun undo() {
        val r = current()
        if (r.per[r.dhikr] > 0) {
            val per = r.per.toMutableList().also { it[r.dhikr] = it[r.dhikr] - 1 }
            TasbeehStore.save(app, r.copy(n = r.n - 1, per = per))
        }
    }

    /** Chooses the dhikr. */
    fun setDhikr(i: Int) {
        if (i in 0 until Rosary.DHIKR_COUNT) TasbeehStore.save(app, current().copy(dhikr = i))
    }

    /** Chooses the daily goal. */
    fun setGoal(goal: Int) {
        if (goal > 0) TasbeehStore.save(app, current().copy(goal = goal))
    }

    fun setVibrate(on: Boolean) = TasbeehStore.save(app, current().copy(vibrate = on))

    fun setVolume(on: Boolean) = TasbeehStore.save(app, current().copy(volume = on))

    /** Reset (the second tap): the count of every dhikr of today goes to 0. */
    fun reset() {
        TasbeehStore.save(app, current().copy(n = 0, per = ZERO))
    }

    /** A 15 ms tick for a normal tap, or the given pattern (off, on, off, on...). */
    private fun vibrate(pattern: LongArray?) {
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val effect = if (pattern == null) {
                VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                VibrationEffect.createWaveform(pattern, -1)
            }
            v?.vibrate(effect)
        }
    }
}
