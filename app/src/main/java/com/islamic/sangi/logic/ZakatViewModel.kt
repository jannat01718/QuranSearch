package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField

/** What #zakat shows (HTML `calc()` output plus the form, the open rows and the Hijri date). */
data class ZakatUiState(
    val form: ZakatForm = ZakatForm(),
    /** Keys of the category rows that are open (HTML `aria-expanded`); the first row starts open. */
    val expanded: Set<String> = setOf("cash"),
    val result: ZakatResult,
    /** HTML `#zkHijri`. */
    val hijri: String = "",
    /** HTML `histCount()`: "Saved calculations" + " (N)" when there are saved calculations. */
    val histLabel: String = "",
)

/** One row of #zakathistory (HTML `histDraw`). */
data class ZakatHistRow(val num: String, val title: String, val sub: String)

/** What #zakathistory shows. */
data class ZakatHistUiState(val rows: List<ZakatHistRow> = emptyList()) {
    /** HTML `zkHistClear.hidden = !h.length`; an empty list shows "এখনো কোনো হিসাব সংরক্ষণ করা হয়নি।". */
    val isEmpty: Boolean get() = rows.isEmpty()
}

/** Outcome of the "হিসাব করুন" button (HTML `zkGo`). */
sealed interface ZakatGo {
    /** Open category row [key] ("price") and show [msg] as a toast. */
    data class Need(val key: String, val msg: String) : ZakatGo

    /** Only a toast. */
    data class Say(val msg: String) : ZakatGo

    /** The report was built: open #zakatresult. */
    object Report : ZakatGo
}

/** Logic of #zakat, #zakatresult and #zakathistory (HTML js/13-names-hijri-zakat.js, "Zakat" block). */
class ZakatViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    private fun initialForm(): ZakatForm {
        val s = ZakatStore.settings(app).value
        return ZakatForm(pu = s.pu, std = s.std, gp = s.gp, sp = s.sp)
    }

    private val form = MutableStateFlow(initialForm())
    private val expanded = MutableStateFlow(setOf("cash"))
    private val hijri = MutableStateFlow(hijriText())

    /** HTML `cur`: the report on #zakatresult (null until "হিসাব করুন" built one). */
    private val _report = MutableStateFlow<ZakatReport?>(null)
    val report: StateFlow<ZakatReport?> = _report

    val state: StateFlow<ZakatUiState> = combine(form, expanded, hijri, ZakatStore.history(app)) { f, e, h, hist ->
        ZakatUiState(f, e, ZakatCalc.calc(f), h, histLabel(hist.size))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ZakatUiState(form.value, expanded.value, ZakatCalc.calc(form.value), hijri.value, histLabel(ZakatStore.history(app).value.size)))

    val history: StateFlow<ZakatHistUiState> = ZakatStore.history(app).let { h ->
        h.map { l -> ZakatHistUiState(histRows(l)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ZakatHistUiState(histRows(h.value)))
    }

    private fun histLabel(n: Int) =
        if (n > 0) AppLang.s(R.string.zk_hist_label_n, Bn.digits(n)) else AppLang.s(R.string.zk_hist_label)

    private fun histRows(l: List<ZakatHist>) = l.mapIndexed { i, x ->
        ZakatHistRow(
            Bn.digits(i + 1),
            ZakatCalc.fm(x.due),
            if (x.nis > 0) AppLang.s(R.string.zk_hist_sub_nis_fmt, x.date, ZakatCalc.fm(x.net), ZakatCalc.fm(x.nis))
            else AppLang.s(R.string.zk_hist_sub_fmt, x.date, ZakatCalc.fm(x.net)),
        )
    }

    /** HTML `hijri()`: today's Hijri date (Umm al-Qura), "" when out of range. */
    private fun hijriText(): String = try {
        val s = repo.prayerNow()
        val now = System.currentTimeMillis()
        val t0 = PrayerCalc.localDate(s.location, now)
        val x = HijrahChronology.INSTANCE.date(t0)
        AppLang.s(
            R.string.pr_hijri_fmt,
            Bn.digits(x.get(ChronoField.DAY_OF_MONTH)),
            Bn.HIJRI_MONTH[x.get(ChronoField.MONTH_OF_YEAR) - 1],
            Bn.digits(x.get(ChronoField.YEAR)),
        )
    } catch (e: Exception) {
        ""
    }

    /** A Zakat page was opened: refresh the Hijri date (the HTML sets it at load and again when a report is built). */
    fun onShow() {
        hijri.value = hijriText()
    }

    // ---- #zakat form ----

    /** HTML row click: open / close a category row. */
    fun toggleRow(key: String) {
        expanded.value = expanded.value.let { if (key in it) it - key else it + key }
    }

    /** HTML `fld("k", key)` input of a money / debt category. */
    fun setMoney(key: String, text: String) {
        form.value = form.value.let { it.copy(money = it.money + (key to text)) }
    }

    /** HTML price fields `[data-k=gp]` / `[data-k=sp]` (also saved, like `saveSet()`). */
    fun setGoldPrice(text: String) = update { it.copy(gp = text) }
    fun setSilverPrice(text: String) = update { it.copy(sp = text) }

    /** HTML price unit segment ("b" / "g"). */
    fun setPriceUnit(pu: String) = update { it.copy(pu = pu) }

    /** HTML nisab standard segment ("gold" / "silver"). */
    fun setStandard(std: String) = update { it.copy(std = std) }

    private fun update(f: (ZakatForm) -> ZakatForm) {
        val n = f(form.value)
        form.value = n
        ZakatStore.saveSettings(app, ZakatSettings(n.std, n.pu, n.gp, n.sp))
    }

    fun setGold(i: Int, g: GoldItem) {
        form.value = form.value.let { f -> if (i in f.gold.indices) f.copy(gold = f.gold.toMutableList().also { it[i] = g }) else f }
    }

    fun setSilver(i: Int, s: SilverItem) {
        form.value = form.value.let { f -> if (i in f.silver.indices) f.copy(silver = f.silver.toMutableList().also { it[i] = s }) else f }
    }

    /** HTML `[data-add=gold]` / `[data-add=silver]`: a new item with the default unit (ভরি) and karat (২২ক). */
    fun addGold() { form.value = form.value.let { it.copy(gold = it.gold + GoldItem()) } }
    fun addSilver() { form.value = form.value.let { it.copy(silver = it.silver + SilverItem()) } }

    /** HTML `[data-del]`: removes the item, but the last one is only emptied (the unit / karat choice stays). */
    fun deleteGold(i: Int) {
        form.value = form.value.let { f ->
            if (i !in f.gold.indices) f
            else if (f.gold.size > 1) f.copy(gold = f.gold.filterIndexed { x, _ -> x != i })
            else f.copy(gold = listOf(f.gold[0].copy(desc = "", w = "", kc = "")))
        }
    }

    fun deleteSilver(i: Int) {
        form.value = form.value.let { f ->
            if (i !in f.silver.indices) f
            else if (f.silver.size > 1) f.copy(silver = f.silver.filterIndexed { x, _ -> x != i })
            else f.copy(silver = listOf(f.silver[0].copy(w = "", pc = "")))
        }
    }

    /** HTML "সব মুছুন" (`build(); calc()`): amounts and items are emptied, only the first row is open, the saved prices / unit / standard stay. */
    fun clearAll() {
        val s = ZakatStore.settings(app).value
        form.value = ZakatForm(pu = s.pu, std = form.value.std, gp = s.gp, sp = s.sp)
        expanded.value = setOf("cash")
    }

    /** HTML `zkGo`: checks in the HTML order, then builds the report. The screen opens the row / shows the toast / opens #zakatresult. */
    fun go(): ZakatGo {
        val r = ZakatCalc.calc(form.value)
        val msg = when {
            r.gold.pure > 0 && r.gp == 0.0 -> AppLang.s(R.string.zk_need_gold_price)
            r.silver.pure > 0 && r.sp == 0.0 -> AppLang.s(R.string.zk_need_silver_price)
            r.sd != "" && r.nis == 0.0 -> AppLang.s(R.string.zk_need_nisab_price_fmt, ZakatCalc.stdName(r.sd))
            else -> null
        }
        if (msg != null) {
            expanded.value = expanded.value + "price"
            return ZakatGo.Need("price", msg)
        }
        if (r.assets <= 0) return ZakatGo.Say(AppLang.s(R.string.zk_need_assets))
        hijri.value = hijriText()
        _report.value = ZakatCalc.report(r, hijri.value)
        return ZakatGo.Report
    }

    // ---- #zakatresult ----

    /** HTML `hooks.zakatresult`: true when there is no report yet, so the screen goes back to #zakat. */
    fun resultMissing(): Boolean = _report.value == null

    /** HTML "save" action; returns the toast text. */
    fun saveReport(): String {
        val c = _report.value ?: return ""
        if (c.saved) return AppLang.s(R.string.zk_already_saved)
        _report.value = c.copy(saved = true)
        ZakatStore.addHist(app, ZakatHist(c.date, c.due, c.r.net, c.r.nis, System.currentTimeMillis()))
        return AppLang.s(R.string.zk_saved)
    }

    /** HTML share text, null when there is no report. */
    fun shareText(): String? = _report.value?.shareText

    // ---- #zakathistory ----

    /** HTML `data-hdel`. */
    fun deleteHist(i: Int) = ZakatStore.removeHist(app, i)

    /** HTML `zkHistClear`. */
    fun clearHist() = ZakatStore.clearHist(app)
}
