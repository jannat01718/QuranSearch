package com.islamic.sangi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.delay

/** HTML toast(): one message at a time, hidden after 2600 ms; a new message restarts the timer. */
@Stable
class ToastState {
    var message by mutableStateOf<String?>(null)
        private set
    internal var token by mutableIntStateOf(0)
        private set
    /** HTML toast(msg, { label, fn }): a button after the message (Undo). */
    internal var actionLabel by mutableStateOf<String?>(null)
        private set
    private var action: (() -> Unit)? = null

    fun show(msg: String) {
        message = msg
        actionLabel = null
        action = null
        token++
    }

    /** A toast with a button; it stays 5 s instead of 2.6 s and goes away when the button is tapped. */
    fun show(msg: String, label: String, onAction: () -> Unit) {
        message = msg
        actionLabel = label
        action = onAction
        token++
    }

    internal fun act() {
        val a = action
        hide()
        a?.invoke()
    }

    internal fun hide() {
        message = null
        actionLabel = null
        action = null
    }
}

@Composable
fun rememberToastState() = remember { ToastState() }

/** CSS .toast: bottom 90 + inset, max-width min(88vw, 380px), 10x16 padding, --ink background, white 16sp text. */
@Composable
fun BoxScope.ToastHost(state: ToastState) {
    LaunchedEffect(state.token) {
        if (state.token > 0) {
            delay(if (state.actionLabel != null) 5000 else 2600)
            state.hide()
        }
    }
    val msg = state.message ?: return
    val c = AppTheme.colors
    val maxW = minOf(LocalConfiguration.current.screenWidthDp * 0.88f, 380f)
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 90.dp),
    ) {
        val label = state.actionLabel
        if (label == null) {
            Text(
                msg,
                style = cssText(16.sp, 400, 1.65f),
                color = c.white,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = maxW.dp)
                    .background(c.ink, RoundedCornerShape(Radius.lg))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else {
            // `.toast-act`: margin-left 12, padding 4 8, gold-soft, weight 600
            Row(
                Modifier
                    .widthIn(max = maxW.dp)
                    .background(c.ink, RoundedCornerShape(Radius.lg))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(msg, style = cssText(16.sp, 400, 1.65f), color = c.white,
                    modifier = Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite })
                Text(
                    label,
                    style = cssText(16.sp, 600, 1.65f),
                    color = c.goldSoft,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clickable(role = Role.Button, onClick = state::act)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
