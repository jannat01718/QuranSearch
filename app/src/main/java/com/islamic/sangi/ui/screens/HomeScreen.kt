package com.islamic.sangi.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.AppSearchBar
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.LocalSizeZoom
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.PlayerBadge
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontUi
import com.islamic.sangi.ui.theme.Fs
import com.islamic.sangi.ui.theme.Palette
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private val CardShadow = Palette.Green22A8 // rgba(4,106,24,.08)

/** CSS `#home { font-family: var(--font-ui) }`: all text on the Home page uses the UI (sans) font, not the serif body font. */
private fun homeText(size: TextUnit, weight: Int = 400, lineHeight: Float = 1.65f) = cssText(size, weight, lineHeight, FontUi)

@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    Box(Modifier.fillMaxSize().background(c.pale)) {
        // imePadding: the keyboard pushes the page (and the bar) up instead of covering the search box
        Column(Modifier.fillMaxSize().imePadding()) {
            AppHeader(
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = null, // Settings stays on the Home grid (tile) and on the Profile page
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(rememberScrollState())
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    NextPrayerRow(state.nextName, state.nextTime, state.nextLeft)
                    SearchBanner(actions)
                    LastReadCard(state.lastRead, actions.onLastRead)
                    Text(
                        stringResource(R.string.quick_access),
                        style = homeText(Fs.s7, 600),
                        color = c.ink,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 12.dp),
                    )
                    QuickGrid(actions)
                    PlayerCard(state.toPlayerUi(), actions, toast)
                }
            }
            BottomBar(selected = "home") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/* ---------------- Next prayer ---------------- */
@Composable
private fun NextPrayerRow(name: String, time: String, left: String) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    Row(
        Modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = CardShadow, spotColor = CardShadow)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // .nx-ic: 42px circle, gradient, white inner ring (pale), gold ring 3.5px
        Box(
            Modifier
                .size(42.dp)
                .drawBehind {
                    drawCircle(Palette.Gold62A80, radius = size.minDimension / 2 + 3.5.dp.toPx())
                    drawCircle(c.pale, radius = size.minDimension / 2 + 2.dp.toPx())
                }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.gHi, c.gLo), Offset.Zero, Offset.Infinite)),
            contentAlignment = Alignment.Center,
        ) { Image(AppIcons.NextPrayer, null, Modifier.size(26.dp)) }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.next_prayer), style = homeText(12.sp, 400, 1.35f), color = c.muted)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = homeText(Fs.s2, 700, 1.35f), color = c.ink)
                Text(time, style = homeText(Fs.s1, 400, 1.35f), color = c.ink2)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(R.string.time_left), style = homeText(12.sp, 400, 1.35f), color = c.muted)
            Text(
                left,
                style = homeText(Fs.s4, 700, 1.35f).copy(letterSpacing = 0.36.sp, fontFeatureSettings = "tnum"),
                color = c.gT2,
            )
        }
    }
}

/* ---------------- Search + chips ---------------- */
@Composable
private fun SearchBanner(a: HomeActions) {
    val c = AppTheme.colors
    // rememberSaveable: the text survives rotation and theme / font-size changes
    var query by rememberSaveable { mutableStateOf("") }
    // HTML homeSearchGo(): the box is emptied (the bar has already hidden the keyboard), then the Quran search opens
    val submit: () -> Unit = {
        val q = query.trim()
        if (q.isNotEmpty()) { query = ""; a.onSearch(q) }
    }
    // HTML: a tap on the card outside the bar, the mic and the chips opens the Quran search with the cursor in the box.
    // pointerInput, not clickable: a clickable would merge the bar, its buttons and the chips into one TalkBack item.
    Column(
        Modifier.padding(bottom = 16.dp)
            .pointerInput(Unit) { detectTapGestures { a.onSearchTab("ayah") } },
    ) {
        AppSearchBar(
            value = query,
            hint = stringResource(R.string.search_hint),
            description = stringResource(R.string.search_cd),
            onValue = { query = it },
            textStyle = homeText(Fs.s3, 400, 1.65f),
            onSearch = submit,
            onVoice = a.onVoiceSearch,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(AppIcons.SurahSolid, R.string.chip_surah, Modifier.weight(1f)) { a.onSearchTab("surah") }
            Chip(AppIcons.List, R.string.chip_ayah, Modifier.weight(1f)) { a.onSearchTab("ayah") }
            Chip(AppIcons.Flag, R.string.chip_para, Modifier.weight(1f)) { a.onSearchTab("juz") }
            Chip(AppIcons.Word, R.string.chip_word, Modifier.weight(1f)) { a.onSearchTab("word") }
        }
    }
}

@Composable
private fun Chip(icon: ImageVector, label: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val pill = RoundedCornerShape(999.dp)
    Row(
        modifier
            .clip(pill)
            .background(c.tint)
            .border(1.dp, c.line, pill)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = c.gT2)
        Text(stringResource(label), style = homeText(Fs.s1, 600, 1.65f), color = c.gT2, maxLines = 1)
    }
}

/* ---------------- Last read ---------------- */
@Composable
private fun LastReadCard(lastRead: String, onLastRead: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    Row(
        Modifier
            .padding(bottom = 18.dp)
            .fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = CardShadow, spotColor = CardShadow)
            .border(1.dp, c.line, shape)
            .clip(shape)
            .clickable(onClick = onLastRead)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.tint2), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Book, null, Modifier.size(22.dp), tint = c.gT2)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.last_read), style = homeText(Fs.s1, 400, 1.65f), color = c.muted)
            Text(lastRead, style = homeText(Fs.s2, 600, 1.65f), color = c.gT2)
        }
        Icon(AppIcons.Chevron, null, Modifier.size(20.dp), tint = c.muted)
    }
}

/* ---------------- Quick access grid ---------------- */
private data class Tile(val route: String, @DrawableRes val img: Int, val label: Int)

private val tiles = listOf(
    Tile("quran", R.drawable.ic_menu_quran, R.string.tile_quran),
    Tile("prayer", R.drawable.ic_menu_prayer, R.string.tile_prayer),
    Tile("qibla", R.drawable.ic_menu_qibla, R.string.tile_qibla),
    Tile("adhan", R.drawable.ic_menu_adhan, R.string.tile_adhan),
    Tile("mosque", R.drawable.ic_menu_mosque, R.string.tile_mosque),
    Tile("dua", R.drawable.ic_menu_dua, R.string.tile_dua),
    Tile("tasbeeh", R.drawable.ic_menu_tasbeeh, R.string.tile_tasbeeh),
    Tile("settings", R.drawable.ic_menu_settings, R.string.tile_settings),
    Tile("audio", R.drawable.ic_menu_audio, R.string.tile_audio),
    Tile("names", R.drawable.ic_menu_names, R.string.tile_names),
    Tile("zakat", R.drawable.ic_menu_zakat, R.string.tile_zakat),
)

@Composable
private fun QuickGrid(a: HomeActions) {
    val c = AppTheme.colors
    // CSS: .menu-logo { width: clamp(62px, 19vw, 80px) }
    // MainZoom scales dp, so the real width in dp is the screen width divided by the zoom
    val widthDp = LocalConfiguration.current.screenWidthDp / LocalSizeZoom.current
    val imgSize: Dp = (widthDp * 0.19f).coerceIn(62f, 80f).dp
    // CSS: .grid column-gap 10px, 7px up to 360px wide, 14px from 768px; .tile gap 8px, 6px up to 360px
    val vw = LocalConfiguration.current.screenWidthDp
    val colGap = when { vw <= 360 -> 7.dp; vw >= 768 -> 14.dp; else -> 10.dp }
    val tileGap = if (vw <= 360) 6.dp else 8.dp
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(colGap)) {
                row.forEach { t ->
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 132.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { a.onNavigate(t.route) }
                            .padding(bottom = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(tileGap),
                    ) {
                        Image(painterResource(t.img), null, Modifier.size(imgSize))
                        Text(
                            stringResource(t.label),
                            style = homeText(Fs.s3, 500, 1.4f),
                            color = c.ink, textAlign = TextAlign.Center,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/* ---------------- Player card ---------------- */
private const val WAVE_N = 44

/**
 * Only what the player card shows. It is its own stable type so that the card is skipped while just the prayer
 * countdown changes (once a second); it still redraws when the playback position changes.
 */
@Immutable
private data class PlayerUi(
    val surah: String, val reciter: String,
    val isPlaying: Boolean, val isLoading: Boolean,
    val progress: Float, val currentTime: String, val durationTime: String,
    val bookmarked: Boolean, val favorite: Boolean, val shuffle: Boolean, val repeat: Boolean, val speed: String,
)

private fun HomeUiState.toPlayerUi() = PlayerUi(
    surah = playerSurah, reciter = playerReciter, isPlaying = isPlaying, isLoading = isLoading,
    progress = progress, currentTime = currentTime, durationTime = durationTime,
    bookmarked = bookmarked, favorite = favorite, shuffle = shuffle, repeat = repeat, speed = speed,
)

/** A tap target of at least 48dp (Android's minimum) around a smaller icon, with a label for TalkBack. */
@Composable
private fun IconHit(
    desc: String,
    modifier: Modifier,
    state: String? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = desc
                if (state != null) stateDescription = state
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun PlayerCard(p: PlayerUi, a: HomeActions, toast: com.islamic.sangi.ui.components.ToastState) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    val goldBorder = Brush.verticalGradient(0f to c.plGoldHi, 0.52f to c.plGoldLo, 1f to c.plGold)
    val on = stringResource(R.string.cd_on)
    val off = stringResource(R.string.cd_off)
    // CSS: .player padding 12/14/8, badge 56, gap 10; up to 370px wide: padding 10/10/6, badge 50, gap 8. The 2dp border is extra.
    val compact = LocalConfiguration.current.screenWidthDp <= 370
    val hPad = if (compact) 12.dp else 16.dp
    val topPad = if (compact) 12.dp else 14.dp
    val bottomPad = if (compact) 8.dp else 10.dp
    val badge = if (compact) 50.dp else 56.dp
    val topGap = if (compact) 8.dp else 10.dp
    Box(
        Modifier
            .padding(vertical = 18.dp)
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = Palette.Green14A28, spotColor = Palette.Green14A28)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Palette.Green28_a, Palette.Green21, Palette.Green14_a), Offset.Zero, Offset.Infinite))
            .border(2.dp, goldBorder, shape),
    ) {
        PatternOverlay(Modifier.matchParentSize())
        Column(Modifier.padding(start = hPad, end = hPad, top = topPad, bottom = bottomPad)) {
            // the 48dp bookmark target sits in the top-right corner, so this row leaves (48 - side padding) free on the right
            Row(
                Modifier.fillMaxWidth().padding(end = 48.dp - hPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(topGap),
            ) {
                PlayerBadge(Modifier.size(badge).clickable(role = Role.Button) { a.onNavigate("audio") })
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.player_title),
                        style = homeText(16.sp, 700, 1.4f).copy(
                            brush = Brush.verticalGradient(listOf(Palette.Gold82, c.plGold, c.plGoldLo)),
                        ),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${p.surah} • ${p.reciter}",
                        style = homeText(Fs.s1, 500, 1.4f), color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconHit(
                    stringResource(R.string.cd_hp_favorite), Modifier.size(48.dp), state = if (p.favorite) on else off,
                    onClick = { toast.show(a.onFavorite()) },
                ) {
                    Icon(if (p.favorite) AppIcons.HeartFilled else AppIcons.Heart, null, Modifier.size(24.dp), tint = c.plGold)
                }
            }
            // controls: the five small buttons share the row width, so each is about 48dp wide or more
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SmallCtl(AppIcons.Shuffle, p.shuffle, stringResource(R.string.cd_hp_shuffle), Modifier.weight(1f), a.onShuffle)
                PlayerBtn(AppIcons.Prev, stringResource(R.string.cd_aq_prev), Modifier.weight(1f), a.onPrev)
                MainPlay(p, a.onPlayPause)
                PlayerBtn(AppIcons.Next, stringResource(R.string.cd_aq_next), Modifier.weight(1f), a.onNext)
                SmallCtl(AppIcons.Repeat, p.repeat, stringResource(R.string.cd_hp_repeat), Modifier.weight(1f), a.onRepeat)
                IconHit(stringResource(R.string.cd_hp_speed), Modifier.weight(1f), state = p.speed, onClick = a.onSpeed) {
                    Text(p.speed, style = homeText(12.sp, 700, 1.2f), color = c.plGold, modifier = Modifier.scale(.85f).alpha(.55f))
                }
            }
            SeekRow(p, a.onSeek)
        }
        // bookmark, top-right corner: a 48dp target whose icon sits where the old 28x32 one was
        IconHit(
            stringResource(R.string.cd_hp_bookmark), Modifier.align(Alignment.TopEnd).size(48.dp), state = if (p.bookmarked) on else off,
            onClick = { toast.show(a.onBookmark()) },
        ) {
            Icon(if (p.bookmarked) AppIcons.PlayerMarkOn else AppIcons.PlayerMark, null, Modifier.size(18.dp, 22.dp), tint = c.plGold)
        }
    }
}

@Composable
private fun PlayerBtn(icon: ImageVector, desc: String, modifier: Modifier, onClick: () -> Unit) {
    IconHit(desc, modifier, onClick = onClick) {
        Icon(icon, null, Modifier.size(22.dp), tint = AppTheme.colors.plGold)
    }
}

/** Shuffle / repeat. The look is scaled down by .85 on the icon only, so the tap area keeps its full size. */
@Composable
private fun SmallCtl(icon: ImageVector, on: Boolean, desc: String, modifier: Modifier, onClick: () -> Unit) {
    IconHit(desc, modifier, state = stringResource(if (on) R.string.cd_on else R.string.cd_off), onClick = onClick) {
        Icon(
            icon, null, Modifier.size(22.dp).scale(.85f).alpha(if (on) 1f else .55f),
            tint = if (on) Palette.Gold75 else AppTheme.colors.plGold,
        )
    }
}

@Composable
private fun MainPlay(p: PlayerUi, onClick: () -> Unit) {
    val c = AppTheme.colors
    val sizePx = with(LocalDensity.current) { 44.dp.toPx() }
    val desc = stringResource(
        when {
            p.isLoading -> R.string.cd_hp_loading
            p.isPlaying -> R.string.cd_hp_pause
            else -> R.string.cd_hp_play
        },
    )
    // the outer box is the tap target (52 x 52dp); the 44dp gold button with its rings is drawn inside it
    Box(
        Modifier
            .size(52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .drawBehind {
                    val r = size.minDimension / 2
                    drawCircle(c.plGold, r + 3.5.dp.toPx())
                    drawCircle(Palette.Green21, r + 2.dp.toPx())
                }
                .clip(CircleShape)
                .background(
                    // CSS: radial-gradient(circle at 35% 28%, ...) on the 44dp button, in real pixels
                    Brush.radialGradient(
                        listOf(Palette.Gold85, c.plGold, c.plGoldLo),
                        center = Offset(sizePx * 0.35f, sizePx * 0.28f), radius = sizePx * 0.8f,
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (p.isPlaying) AppIcons.Pause else AppIcons.Play, null, Modifier.size(22.dp), tint = Palette.Green14_a)
        }
        if (p.isLoading) LoadingRing(Modifier.requiredSize(58.dp))
    }
}

/** CSS `.hp-b.main.ld:after`: a gold arc (the top border only) spinning around the play button while the file loads. */
@Composable
private fun LoadingRing(modifier: Modifier) {
    val angle by rememberInfiniteTransition(label = "homeLoading").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "homeLoadingAngle",
    )
    val gold = AppTheme.colors.plGold
    Canvas(modifier) {
        val w = 3.dp.toPx()
        drawArc(
            color = gold, startAngle = angle - 135f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
            style = Stroke(w),
        )
    }
}

@Composable
private fun SeekRow(s: PlayerUi, onSeek: (Float) -> Unit) {
    val c = AppTheme.colors
    val label = homeText(Fs.s1, 400, 1.2f)
    val seekDesc = stringResource(R.string.cd_hp_seek)
    // the knob is 18dp (+2dp halo) and sticks out on both ends, so the bar keeps 11dp of room on each side
    val padPx = with(LocalDensity.current) { 11.dp.toPx() }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s.currentTime, style = label, color = Color.White.copy(alpha = .62f), modifier = Modifier.widthIn(min = 38.dp))
        var widthPx by remember { mutableStateOf(1f) }   // width of the bar itself, without the side room
        var dragFrac by remember { mutableStateOf(-1f) }
        // the gesture block is started once: always call the newest onSeek (it depends on the file length)
        val seek by rememberUpdatedState(onSeek)
        val shown = if (dragFrac >= 0f) dragFrac else s.progress
        Box(
            Modifier
                .weight(1f)
                .height(30.dp)
                .onSizeChanged { widthPx = max(1f, it.width - 2 * padPx) }
                .pointerInput(Unit) {
                    // like the Audio page: the bar follows the finger, the file moves once when the finger is lifted
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var last = ((down.position.x - padPx) / widthPx).coerceIn(0f, 1f)
                        dragFrac = last
                        val finished = drag(down.id) { ch ->
                            last = ((ch.position.x - padPx) / widthPx).coerceIn(0f, 1f)
                            dragFrac = last
                            ch.consume()
                        }
                        dragFrac = -1f
                        if (finished) seek(last)
                    }
                }
                // TalkBack: announced as a slider that can be adjusted
                .semantics {
                    contentDescription = seekDesc
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    setProgress { v -> seek(v.coerceIn(0f, 1f)); true }
                }
                .padding(horizontal = 11.dp),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // track: 5px, rgba(255,255,255,.2)
                drawRoundRect(Color.White.copy(alpha = .2f), Offset(0f, size.height / 2 - 2.5.dp.toPx()), Size(size.width, 5.dp.toPx()),
                    androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                // waveform: 44 bars, same formula as the HTML script
                val on = (shown * WAVE_N).roundToInt()
                val barW = 3.dp.toPx()
                val step = (size.width - barW) / (WAVE_N - 1)
                for (i in 0 until WAVE_N) {
                    val v = abs(sin(i * 0.9 + 1) * cos(i * 0.33)) * 0.75 + abs(sin(i * 2.3)) * 0.25
                    val h = max(5.0, (v * (0.45 + 0.55 * sin(PI * (i + 0.5) / WAVE_N)) * 26).roundToInt().toDouble()).dp.toPx()
                    if (i < on) {
                        val x = i * step
                        drawRoundRect(
                            Brush.verticalGradient(listOf(c.plGoldHi, c.plGoldLo), startY = size.height / 2 - h / 2, endY = size.height / 2 + h / 2),
                            Offset(x, size.height / 2 - h / 2), Size(barW, h), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                        )
                    }
                }
                // knob 18px at progress
                val kx = size.width * shown
                val kr = 9.dp.toPx()
                drawCircle(Color.White.copy(alpha = .18f), kr + 2.dp.toPx(), Offset(kx, size.height / 2))
                drawCircle(
                    Brush.radialGradient(listOf(Palette.Gold87, c.plGold, c.plGoldLo), Offset(kx - kr * .3f, size.height / 2 - kr * .4f), kr * 1.6f),
                    kr, Offset(kx, size.height / 2),
                )
            }
        }
        Text(s.durationTime, style = label, color = Color.White.copy(alpha = .62f), textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 38.dp))
    }
}

/** CSS #home .player:before — 56px tile pattern, faded from the right edge to 75% width. */
@Composable
private fun PatternOverlay(modifier: Modifier) {
    val tile = remember { PathParser().parsePathString("M10 10h36v36H10zM28 0l28 28-28 28L0 28z").toPath() }
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val t = 56.dp.toPx(); val k = t / 56f
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
                    drawPath(tile, Palette.Gold61A30, style = Stroke(1.2f))
                }
                x += t
            }
            y += t
        }
        drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, 0.25f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = size.width),
            blendMode = BlendMode.DstIn,
        )
    }
}
