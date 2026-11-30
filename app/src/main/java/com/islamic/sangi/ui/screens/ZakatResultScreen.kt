package com.islamic.sangi.ui.screens

import com.islamic.sangi.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.ZakatCalc
import com.islamic.sangi.logic.ZakatReport
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.ToastState
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.strokeIcon
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What #zakatresult does (HTML `[data-act]` buttons). [onSave] returns the toast text (HTML `say(...)`). */
class ZakatResultActions(
    val onNavigate: (route: String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onSave: () -> String = { "" },
)

private val ZkBack: ImageVector = strokeIcon("ZkBack", 2f, "m15 18-6-6 6-6")
private val ZkSave: ImageVector = strokeIcon("ZkSave", 2f, "M6 4a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v18l-6-4-6 4V4Z")
private val ZkShare: ImageVector = strokeIcon(
    "ZkShare", 2f,
    "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8.6 13.5l6.8 4M15.4 6.5l-6.8 4",
)
private val ZkPdf: ImageVector = strokeIcon("ZkPdf", 2f, "M6 3h9l4 4v14H6zM14 3v5h5M9 13h6M9 17h6")
private val ZkEdit: ImageVector = strokeIcon("ZkEdit", 2f, "M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4")

/** Keeps the print WebView alive until the print job has read it. */
private var printWeb: WebView? = null

/**
 * Section #zakatresult: back button, green banner with the due amount, net / nisab card with the bar, the breakdown card,
 * the used prices card, "সংরক্ষণ করুন", share / PDF / edit buttons and the note. Share = the HTML share text through the
 * Android chooser (HTML `navigator.share`); PDF = Android print dialog ("Save as PDF") of the same content (HTML `window.print()`).
 * [report] null (no calculation yet): the route sends the user back to #zakat, this screen then shows only the frame.
 */
@Composable
fun ZakatResultScreen(report: ZakatReport?, actions: ZakatResultActions) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val toast = rememberToastState()
    val shareTitle = stringResource(R.string.zk_share_title)
    ZkPage(stringResource(R.string.title_zakatresult), actions.onNavigate, toast) {
        if (report == null) return@ZkPage
        val r = report.r
        ZkBackButton(stringResource(R.string.zk_back_calc), actions.onBack)
        // banner: .zk-hd small / b 34 / small / small
        BannerSurface {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.zk_due_title), style = cssText(14.sp, 400, 1.6f), color = c.white.copy(alpha = 0.88f))
                Text(report.dueText, style = cssText(34.sp, 700, 1.25f), color = c.white, modifier = Modifier.padding(vertical = 4.dp))
                Text(report.bannerSub, style = cssText(14.sp, 400, 1.6f), color = c.white.copy(alpha = 0.88f))
                Text(report.date, style = cssText(14.sp, 400, 1.6f), color = c.white.copy(alpha = 0.88f))
            }
        }
        ZkCard {
            ZkSumRow(stringResource(R.string.zk_your_net), ZakatCalc.fm(r.net))
            if (report.ok) {
                ZkSumRow(report.nisabRowTitle, ZakatCalc.fm(r.nis))
                ZkBar(report.barPct)
                ZkSmall(report.diffText)
            } else if (report.unverifiedNote.isNotEmpty()) {
                ZkSmall(report.unverifiedNote)
            }
        }
        ZkCard {
            Text(stringResource(R.string.zk_breakdown), style = cssText(18.sp, 700, 1.5f), color = c.ink, modifier = Modifier.padding(bottom = 4.dp))
            report.rows.forEach { x ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .drawBehind { drawRect(c.rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
                        .heightIn(min = 68.dp)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
                        Text(x.num, style = cssText(18.sp, 600, 1.75f), color = c.gT, maxLines = 1)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(x.title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
                        if (x.sub.isNotEmpty()) {
                            Text(x.sub, style = cssText(14.sp, 400, 1.6f), color = c.muted, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    Text(x.value, style = cssText(18.sp, 400, 1.3f), color = c.muted, maxLines = 1, softWrap = false)
                }
            }
            ZkSumRow(stringResource(R.string.zk_total_assets), ZakatCalc.fm(r.assets))
            ZkSumRow(stringResource(R.string.zk_less_debts), "− " + ZakatCalc.fm(r.debts))
            ZkTotal(stringResource(R.string.zk_net_zakatable), ZakatCalc.fm(r.net))
        }
        ZkCard {
            Text(stringResource(R.string.zk_prices_used), style = cssText(18.sp, 700, 1.5f), color = c.ink, modifier = Modifier.padding(bottom = 4.dp))
            ZkSumRow(stringResource(R.string.zk_gold_per_bhori), ZakatCalc.priceText(r.gp))
            ZkSumRow(stringResource(R.string.zk_silver_per_bhori), ZakatCalc.priceText(r.sp))
            if (r.nG != 0.0) ZkSumRow(stringResource(R.string.zk_gold_nisab_row), ZakatCalc.fm(r.nG))
            if (r.nS != 0.0) ZkSumRow(stringResource(R.string.zk_silver_nisab_row), ZakatCalc.fm(r.nS))
            ZkSmall(report.priceFooter)
        }
        ZkBigButton(ZkSave, stringResource(R.string.zk_save)) { toast.show(actions.onSave()) }
        Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZkAlt(ZkShare, stringResource(R.string.zk_share), Modifier.weight(1f)) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report.shareText)
                }
                context.startActivity(Intent.createChooser(send, shareTitle))
            }
            ZkAlt(ZkPdf, stringResource(R.string.zk_pdf), Modifier.weight(1f)) { printReport(context, report) }
            ZkAlt(ZkEdit, stringResource(R.string.zk_edit), Modifier.weight(1f)) { actions.onBack() }
        }
        ZkNote()
    }
}

/** HTML `window.print()`: the Android print dialog (choose "Save as PDF") for [ZakatReport.printHtml]. */
private fun printReport(context: Context, report: ZakatReport) {
    runCatching {
        val web = WebView(context)
        printWeb = web
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print(AppLang.s(R.string.zk_share_title), view.createPrintDocumentAdapter("zakat"), PrintAttributes.Builder().build())
            }
        }
        web.loadDataWithBaseURL(null, report.printHtml, "text/html", "utf-8", null)
    }
}

// ---- shared by #zakatresult and #zakathistory ----

/** The frame of the two pages: header, scrolling column (padding 8, like main), bottom bar, toast. */
@Composable
internal fun ZkPage(title: String, onNavigate: (String) -> Unit, toast: ToastState, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = title,
                onNotifications = { onNavigate("notifications") },
                onSettings = { onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 20.dp)
                        .padding(horizontal = 8.dp),
                    content = content,
                )
            }
            BottomBar(selected = null) { tab: BottomTab -> onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** `.zk-back`: margin-top 8, padding 8 4, chevron 22 + label, --g-t 16 / 600. */
@Composable
internal fun ZkBackButton(label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(ZkBack, null, Modifier.size(22.dp), tint = c.gT)
        Text(label, style = cssText(16.sp, 600, 1.5f), color = c.gT)
    }
}

/** `.zk-btn`: 54 high, margin 12 0 14, radius 16, 135deg --g-mid to --g-lo, white 18 / 600, icon 22, soft green shadow. */
@Composable
internal fun ZkBigButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .padding(top = 12.dp, bottom = 14.dp)
            .fillMaxWidth()
            .height(54.dp)
            .shadow(6.dp, shape, ambientColor = Palette.Green17A25, spotColor = Palette.Green17A25)
            .clip(shape)
            .drawBehind { drawRect(cssLinearGradient(135f, listOf(c.gMid, c.gLo), listOf(0f, 1f))) }
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = c.white)
        Text(label, style = cssText(18.sp, 600, 1.4f), color = c.white)
    }
}

/** `.zk-alt`: 68 high, 1px --line, radius 16, --surface, column with a 22px icon and a 16 / 600 label in --g-t, gap 4. */
@Composable
private fun ZkAlt(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .height(68.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = c.gT)
        Text(label, style = cssText(16.sp, 600, 1.2f), color = c.gT, maxLines = 1)
    }
}

/** `.zk-card small`: block, margin-top 4, muted 14. */
@Composable
private fun ZkSmall(text: String) {
    Text(text, style = cssText(14.sp, 400, 1.6f), color = AppTheme.colors.muted, modifier = Modifier.padding(top = 4.dp))
}

/** `.zk-bar`: 10 high, margin 14 0 8, radius 5, --tint-2, fill --g up to [pct] %, a 2px --ink tick at 50% sticking 4 out above and below. */
@Composable
private fun ZkBar(pct: Double) {
    val c = AppTheme.colors
    Box(
        Modifier
            .padding(top = 14.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(10.dp)
            .drawBehind {
                val r = CornerRadius(5.dp.toPx())
                drawRoundRect(c.tint2, Offset.Zero, size, r)
                drawRoundRect(c.g, Offset.Zero, Size(size.width * (pct / 100.0).toFloat().coerceIn(0f, 1f), size.height), r)
                drawRect(c.ink, Offset(size.width / 2, -4.dp.toPx()), Size(2.dp.toPx(), size.height + 8.dp.toPx()))
            },
    )
}

/** `.note`. */
@Composable
internal fun ZkNote() {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.sm)
    Text(
        stringResource(R.string.zk_note),
        style = cssText(14.sp, 400, 1.5f), color = c.goldText,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.cream2)
            .border(1.dp, c.creamLine, shape)
            .padding(11.dp),
    )
}
