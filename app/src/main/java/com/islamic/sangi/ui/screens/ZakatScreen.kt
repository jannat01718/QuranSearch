package com.islamic.sangi.ui.screens

import com.islamic.sangi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.GoldItem
import com.islamic.sangi.logic.SilverItem
import com.islamic.sangi.logic.ZakatCalc
import com.islamic.sangi.logic.ZakatGo
import com.islamic.sangi.logic.ZakatUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.icons.strokeIcon
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.launch
import com.islamic.sangi.ui.theme.Palette

/** What the page does (HTML `#zakat` click / input handlers; the logic lives in ZakatViewModel). */
class ZakatActions(
    val onNavigate: (route: String) -> Unit = {},
    val onToggleRow: (key: String) -> Unit = {},
    val onMoney: (key: String, text: String) -> Unit = { _, _ -> },
    val onGoldPrice: (String) -> Unit = {},
    val onSilverPrice: (String) -> Unit = {},
    val onPriceUnit: (String) -> Unit = {},
    val onStandard: (String) -> Unit = {},
    val onGold: (index: Int, item: GoldItem) -> Unit = { _, _ -> },
    val onSilver: (index: Int, item: SilverItem) -> Unit = { _, _ -> },
    val onAddGold: () -> Unit = {},
    val onAddSilver: () -> Unit = {},
    val onDeleteGold: (index: Int) -> Unit = {},
    val onDeleteSilver: (index: Int) -> Unit = {},
    val onClear: () -> Unit = {},
    val onGo: () -> ZakatGo = { ZakatGo.Say("") },
)

private val ZkTrash: ImageVector = strokeIcon("ZkTrash", 2f, "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
private val ZkPlus: ImageVector = strokeIcon("ZkPlus", 2f, "M12 5v14M5 12h14")
private val ZkMoon: ImageVector = strokeIcon("ZkMoon", 2f, "M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z")
private val ZkCalc: ImageVector = strokeIcon(
    "ZkCalc", 2f, "M6 3h12v18H6zM9 7h6M9 11h.01M12 11h.01M15 11h.01M9 15h.01M12 15h.01M15 15h.01",
)

/**
 * Section #zakat of the HTML: banner (title, Hijri date, BDT chip), "saved calculations" link, nisab card with the standard
 * switch, the card of 11 collapsible rows (money fields, gold / silver items, prices), totals card, hawl hint, "সব মুছুন",
 * the big calculate button and the note. Layout numbers come from the CSS (.zk-*, .card, .item), not measured.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZakatScreen(state: ZakatUiState, actions: ZakatActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val scope = rememberCoroutineScope()
    val priceBring = remember { BringIntoViewRequester() }
    val r = state.result

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_zakat),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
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
                ) {
                    // banner: .zk-hd h3 22 white, small 14 white .88, .zk-cur chip
                    BannerSurface {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.zk_calc_title), style = cssText(22.sp, 600, 1.4f), color = c.white)
                            if (state.hijri.isNotEmpty()) {
                                Text(state.hijri, style = cssText(14.sp, 400, 1.6f), color = c.white.copy(alpha = 0.88f))
                            }
                        }
                        Text(
                            "BDT",
                            style = cssText(14.sp, 600, 1.6f), color = c.white, maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Palette.WhiteA20)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    ZkLink(state.histLabel) { actions.onNavigate("zakathistory") }

                    // nisab card
                    ZkCard {
                        Text(r.nisabTop, style = cssText(18.sp, 700, 1.5f), color = c.gT)
                        Text(r.nisabSub, style = cssText(14.sp, 400, 1.6f), color = c.muted, modifier = Modifier.padding(top = 4.dp))
                        ZkLabel(stringResource(R.string.zk_nisab_std))
                        ZkSeg(
                            listOf("gold" to stringResource(R.string.zk_std_gold_opt), "silver" to stringResource(R.string.zk_std_silver_opt)),
                            state.form.std, actions.onStandard,
                        )
                    }

                    // the 11 rows
                    ZkCard {
                        ZakatCalc.CAT.forEachIndexed { i, cat ->
                            val open = cat.key in state.expanded
                            ZkRow(
                                num = Bn.digits(i + 1),
                                title = stringResource(cat.titleRes),
                                value = r.rowValue[cat.key].orEmpty(),
                                open = open,
                                modifier = if (cat.kind == 'p') Modifier.bringIntoViewRequester(priceBring) else Modifier,
                                onClick = { actions.onToggleRow(cat.key) },
                            )
                            if (open) {
                                ZkBody {
                                    Text(stringResource(cat.hintRes), style = cssText(14.sp, 400, 1.6f), color = c.muted)
                                    when (cat.kind) {
                                        'g' -> {
                                            state.form.gold.forEachIndexed { gi, g ->
                                                GoldItemView(gi, g, r.gold.items.getOrNull(gi)?.pureText.orEmpty(), actions)
                                            }
                                            ZkAdd(stringResource(R.string.zk_add_gold), actions.onAddGold)
                                        }
                                        's' -> {
                                            state.form.silver.forEachIndexed { si, s ->
                                                SilverItemView(si, s, r.silver.items.getOrNull(si)?.pureText.orEmpty(), actions)
                                            }
                                            ZkAdd(stringResource(R.string.zk_add_silver), actions.onAddSilver)
                                        }
                                        'p' -> {
                                            val todayPrice = stringResource(R.string.zk_today_price)
                                            ZkLabel(stringResource(R.string.zk_price_unit))
                                            ZkSeg(
                                                listOf("b" to stringResource(R.string.zk_per_bhori), "g" to stringResource(R.string.zk_per_gram)),
                                                state.form.pu, actions.onPriceUnit,
                                            )
                                            ZkLabel(stringResource(R.string.zk_gold_price_lbl))
                                            ZkField(state.form.gp, todayPrice, onValue = actions.onGoldPrice)
                                            ZkLabel(stringResource(R.string.zk_silver_price_lbl))
                                            ZkField(state.form.sp, todayPrice, onValue = actions.onSilverPrice)
                                        }
                                        else -> ZkField(state.form.money[cat.key].orEmpty(), stringResource(R.string.zk_hint_taka)) { actions.onMoney(cat.key, it) }
                                    }
                                }
                            }
                        }
                    }

                    // totals
                    ZkCard {
                        ZkSumRow(stringResource(R.string.zk_total_assets), r.assetsText)
                        ZkSumRow(stringResource(R.string.zk_deductible_debts), r.debtsText)
                        ZkTotal(stringResource(R.string.zk_net_zakatable), r.netText)
                    }

                    // hawl hint
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(ZkMoon, null, Modifier.size(20.dp), tint = c.muted)
                        Text(
                            stringResource(R.string.zk_hawl),
                            style = cssText(14.sp, 400, 1.6f), color = c.muted, modifier = Modifier.weight(1f),
                        )
                    }
                    ZkLink(stringResource(R.string.zk_clear_all), actions.onClear)

                    // the big button
                    val btn = RoundedCornerShape(16.dp)
                    Row(
                        Modifier
                            .padding(top = 12.dp, bottom = 14.dp)
                            .fillMaxWidth()
                            .height(54.dp)
                            .shadow(6.dp, btn, ambientColor = Palette.Green17A25, spotColor = Palette.Green17A25)
                            .clip(btn)
                            .drawBehind { drawRect(cssLinearGradient(135f, listOf(c.gMid, c.gLo), listOf(0f, 1f))) }
                            .clickable(role = Role.Button) {
                                when (val g = actions.onGo()) {
                                    is ZakatGo.Need -> {
                                        toast.show(g.msg)
                                        scope.launch { if (g.key == "price") priceBring.bringIntoView() }
                                    }
                                    is ZakatGo.Say -> toast.show(g.msg)
                                    ZakatGo.Report -> actions.onNavigate("zakatresult")
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(ZkCalc, null, Modifier.size(22.dp), tint = c.white)
                        Text(stringResource(R.string.zk_calculate), style = cssText(18.sp, 600, 1.4f), color = c.white)
                    }

                    // .note
                    ZkNote()
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

// ---- gold / silver items ----

@Composable
private fun GoldItemView(i: Int, g: GoldItem, pure: String, actions: ZakatActions) {
    ZkItem(i, onDelete = { actions.onDeleteGold(i) }) {
        ZkLabel(stringResource(R.string.zk_desc_opt))
        ZkField(g.desc, "", decimal = false) { actions.onGold(i, g.copy(desc = it)) }
        ZkLabel(stringResource(R.string.zk_weight))
        ZkField(g.w, "0") { actions.onGold(i, g.copy(w = it)) }
        ZkSeg(
            listOf("g" to stringResource(R.string.zk_unit_gram), "b" to stringResource(R.string.zk_unit_bhori)),
            g.unit,
        ) { actions.onGold(i, g.copy(unit = it)) }
        ZkLabel(stringResource(R.string.zk_karat))
        ZkSeg(
            listOf(
                "24" to stringResource(R.string.zk_k24),
                "22" to stringResource(R.string.zk_k22),
                "21" to stringResource(R.string.zk_k21),
                "18" to stringResource(R.string.zk_k18),
                "c" to stringResource(R.string.zk_custom),
            ),
            g.karat,
        ) { actions.onGold(i, g.copy(karat = it)) }
        if (g.karat == "c") ZkField(g.kc, stringResource(R.string.zk_karat_hint)) { actions.onGold(i, g.copy(kc = it)) }
        ZkPure(pure)
    }
}

@Composable
private fun SilverItemView(i: Int, s: SilverItem, pure: String, actions: ZakatActions) {
    ZkItem(i, onDelete = { actions.onDeleteSilver(i) }) {
        ZkLabel(stringResource(R.string.zk_weight))
        ZkField(s.w, "0") { actions.onSilver(i, s.copy(w = it)) }
        ZkSeg(
            listOf("g" to stringResource(R.string.zk_unit_gram), "b" to stringResource(R.string.zk_unit_bhori)),
            s.unit,
        ) { actions.onSilver(i, s.copy(unit = it)) }
        ZkLabel(stringResource(R.string.zk_purity))
        ZkField(s.pc, "100") { actions.onSilver(i, s.copy(pc = it)) }
        ZkPure(pure)
    }
}

/** `.zk-itm`: the second and later items get margin-top 14, padding-top 8 and a dashed top line; header "Item N" + trash button. */
@Composable
private fun ZkItem(i: Int, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val c = AppTheme.colors
    val line = c.line
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (i > 0) Modifier
                    .padding(top = 14.dp)
                    .drawBehind {
                        drawLine(
                            line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        )
                    }
                    .padding(top = 8.dp)
                else Modifier,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.zk_item_fmt, Bn.digits(i + 1)), style = cssText(16.sp, 700, 1.5f), color = c.ink)
            Box(
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onDelete).padding(6.dp),
            ) { Icon(ZkTrash, stringResource(R.string.zk_delete), Modifier.size(20.dp), tint = Palette.Red58) }
        }
        content()
    }
}

@Composable
private fun ZkPure(text: String) {
    if (text.isEmpty()) return
    Text(text, style = cssText(14.sp, 400, 1.6f), color = AppTheme.colors.gT, modifier = Modifier.padding(top = 8.dp))
}

// ---- small pieces ----

/** `.card`: surface, 1px --line, radius 8, padding 14, margin 12 0. */
@Composable
internal fun ZkCard(content: @Composable () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(14.dp),
    ) { content() }
}

/** `.zk-link`: centred, padding 8 16, --g-t 16 / 600, margin-bottom 10. */
@Composable
internal fun ZkLink(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), Alignment.Center) {
        Text(
            text,
            style = cssText(16.sp, 600, 1.5f), color = AppTheme.colors.gT, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** `.zk-lbl`: margin-top 10, muted 14. */
@Composable
private fun ZkLabel(text: String) {
    Text(text, style = cssText(14.sp, 400, 1.6f), color = AppTheme.colors.muted, modifier = Modifier.padding(top = 10.dp))
}

/** `.zk-fld`: 46 high, margin-top 8, padding 0 14, 1px --line, radius 12, --page background, 16sp. */
@Composable
private fun ZkField(value: String, placeholder: String, decimal: Boolean = true, onValue: (String) -> Unit) {
    val c = AppTheme.colors
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(value) { if (text != value) text = value }
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = text,
        onValueChange = { text = it; onValue(it) },
        singleLine = true,
        textStyle = cssText(16.sp, 400, 1.5f).copy(color = c.ink),
        cursorBrush = SolidColor(c.ink),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(c.page)
            .border(1.dp, c.line, shape),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), Alignment.CenterStart) {
                if (text.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = cssText(16.sp, 400, 1.5f), color = c.muted2, maxLines = 1)
                }
                inner()
            }
        },
    )
}

/** `.zk-seg`: gap 4, margin-top 8, padding 4, radius 12, --tint-2; buttons 40+ high, radius 9; the pressed one is --surface, --g-t, 600, 1px ring. */
@Composable
private fun ZkSeg(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.tint2)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (v, label) ->
            val on = v == selected
            val shape = RoundedCornerShape(9.dp)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(shape)
                    .background(if (on) c.surface else Color.Transparent)
                    .then(if (on) Modifier.border(1.dp, c.line, shape) else Modifier)
                    .clickable(role = Role.Button) { onSelect(v) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = cssText(16.sp, if (on) 600 else 500, 1.3f), color = if (on) c.gT else c.ink,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** `.zk-add`: 46 high, margin-top 12, dashed 1px --g-t, radius 12, --g-t 16 / 600 with a 20px plus. */
@Composable
private fun ZkAdd(text: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val color = c.gT
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                val w = 1.dp.toPx()
                drawRoundRect(
                    color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(12.dp.toPx()),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(ZkPlus, null, Modifier.size(20.dp), tint = color)
        Text(text, style = cssText(16.sp, 600, 1.3f), color = color)
    }
}

/** `.item.tap` of the category list: 40px mint number circle, title 18 / 500, value (18, muted), chevron that turns 90 degrees when open; 1px --rule under it. */
@Composable
private fun ZkRow(num: String, title: String, value: String, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val rule = c.rule
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind { drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .heightIn(min = 68.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
            Text(num, style = cssText(18.sp, 600, 1.75f), color = c.gT, maxLines = 1)
        }
        Text(title, style = cssText(18.sp, 500, 1.3f), color = c.ink, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(value, style = cssText(18.sp, 400, 1.3f), color = c.muted, maxLines = 1, softWrap = false)
        }
        Icon(AppIcons.RowChevron, null, Modifier.size(21.dp).rotate(if (open) 90f else 0f), tint = c.muted2)
    }
}

/** `.zk-in`: padding 0 0 14 54 (icon 40 + gap 14), 0.25px --rule under it. */
@Composable
private fun ZkBody(content: @Composable () -> Unit) {
    val rule = AppTheme.colors.rule
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .padding(start = 54.dp, bottom = 14.dp),
    ) { content() }
}

/** `.zk-row`: space-between, gap 12, padding 6 0, muted 16; the value is ink and bold. */
@Composable
internal fun ZkSumRow(label: String, value: String) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = cssText(16.sp, 400, 1.6f), color = c.muted, modifier = Modifier.weight(1f))
        Text(value, style = cssText(16.sp, 700, 1.6f), color = c.ink, maxLines = 1, softWrap = false)
    }
}

/** `.zk-tot`: margin-top 6, padding 12 0 6, 1px --line on top, 18 / 600 label, value 18 / bold in --g-t. */
@Composable
internal fun ZkTotal(label: String, value: String) {
    val c = AppTheme.colors
    val line = c.line
    Row(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) }
            .padding(top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = cssText(18.sp, 600, 1.5f), color = c.ink, modifier = Modifier.weight(1f))
        Text(value, style = cssText(18.sp, 700, 1.5f), color = c.gT, maxLines = 1, softWrap = false)
    }
}
