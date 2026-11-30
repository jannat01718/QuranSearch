package com.islamic.sangi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/**
 * The one search bar of every page (Quran, Home, Names, Mosque): a 56dp pill made of three parts,
 * `[ find icon ][ rounded input (x) ] | [ action ]`.
 *
 * - Outer pill: --surface with a 1px --line border; while the box has the cursor the border is --gold-soft with a 3px halo.
 * - Input: a smaller rounded field (--pale, 1px --row-line border), 16sp (or [textStyle]); a clear (x) button shows inside
 *   it while there is text. The box keeps its own text, so the cursor never jumps; [value] is only followed when it changes
 *   elsewhere.
 * - Action button on the right (bare --gold-text glyph, 48dp+ tap target). With an empty box that is not focused and an
 *   [onVoice] it is a mic (it turns back into the search button as soon as the cursor is in the box).
 *   Otherwise: [onSearch] given = run the search (Mosque); not given = the page searches as you type, so the button only
 *   hides the keyboard when there is text and puts the cursor in the box when there is none.
 * - The Enter key hides the keyboard and runs [onSearch]; a tap anywhere on the bar puts the cursor in the box.
 * - [description] names the box and the action button for TalkBack. Auto-correct is off: the keyboard must not
 *   "fix" Arabic words or names such as "ইয়াসীন".
 */
@Composable
fun AppSearchBar(
    value: String,
    hint: String,
    description: String,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    textStyle: TextStyle = cssText(16.sp, 400, 1.75f),
    onSearch: (() -> Unit)? = null,
    onVoice: (() -> Unit)? = null,
) {
    val c = AppTheme.colors
    val pill = RoundedCornerShape(999.dp)
    val field = RoundedCornerShape(16.dp)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(value) { if (text != value) text = value }

    val edit: (String) -> Unit = { text = it; onValue(it) }
    val search: () -> Unit = { focusManager.clearFocus(); onSearch?.invoke() }
    // the mic shows only while the box is empty AND not in use: after the x (the cursor stays in the box) the button is the
    // search button, so a second tap on the same spot never opens the voice sheet by mistake
    val mic = onVoice != null && text.isBlank() && !focused
    val voiceLabel = stringResource(R.string.search_voice_cd)
    val press: () -> Unit = {
        when {
            mic -> onVoice?.invoke()
            onSearch != null -> search()
            text.isNotBlank() -> focusManager.clearFocus()
            else -> { focusRequester.requestFocus(); keyboard?.show() }
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind {
                if (focused) {
                    val w = 3.dp.toPx()
                    drawRoundRect(
                        Palette.Gold62A25, Offset(-w / 2, -w / 2),
                        Size(size.width + w, size.height + w),
                        CornerRadius(size.height / 2 + w / 2), Stroke(w),
                    )
                }
            }
            .clip(pill)
            .background(c.surface)
            .border(1.dp, if (focused) c.goldSoft else c.line, pill)
            // a tap on the bar itself puts the cursor in the box (no semantics: the buttons stay separate for TalkBack)
            .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus(); keyboard?.show() } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(48.dp).fillMaxHeight(), Alignment.Center) {
            Icon(AppIcons.Find, null, Modifier.size(20.dp), tint = c.muted)
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .clip(field)
                .background(c.pale)
                .border(1.dp, c.rowLine, field)
                .padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(end = 4.dp)) {
                if (text.isEmpty()) {
                    Text(hint, style = textStyle, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = text,
                    onValueChange = edit,
                    singleLine = true,
                    textStyle = textStyle.copy(color = c.ink),
                    cursorBrush = SolidColor(c.ink),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = description },
                )
            }
            if (text.isNotEmpty()) SearchClearButton(stringResource(R.string.search_clear)) { edit("") }
        }
        Box(Modifier.padding(start = 10.dp).width(1.dp).height(26.dp).background(c.line))
        Box(
            Modifier
                .width(56.dp)
                .fillMaxHeight()
                .clickable(role = Role.Button, onClick = press)
                .semantics { contentDescription = if (mic) voiceLabel else description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (mic) AppIcons.Mic else AppIcons.Find, null, Modifier.size(22.dp), tint = c.goldText)
        }
    }
}

/** The clear (x) button of a search box: a 48dp tap target (Material minimum) around the 18dp cross. */
@Composable
fun SearchClearButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcons.Close, null, Modifier.size(18.dp), tint = AppTheme.colors.muted)
    }
}

/** `.pill`: 40 high, pill shape, 1px --line border, padding 8 14, 16sp; `.pill.on` / `.pill.active` white on --g. */
@Composable
fun FilterPill(label: String, on: Boolean, modifier: Modifier = Modifier, role: Role = Role.Button, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(if (on) c.g else Color.Transparent)
            .border(BorderStroke(1.dp, if (on) c.g else c.line), shape)
            .clickable(role = role, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.2f), color = if (on) Color.White else c.ink, maxLines = 1, softWrap = false)
    }
}
