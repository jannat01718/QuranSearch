package com.islamic.sangi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.GroupTitle
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText

class AboutActions(
    val onNavigate: (route: String) -> Unit = {},
)

/**
 * Section #about of the HTML ("Privacy & Security"): cards of text. CSS: `.card` (surface, 1px --line, radius lg, padding 14,
 * margin 12 0), `#about p, li` (margin 0 0 8, line-height 1.7), `ul` (padding-left 20), links inherit the colour and are underlined.
 * Android wording: "browser" -> "device"; the HTML "Fonts: Google Fonts" line is dropped (the app uses the phone's fonts).
 */
@Composable
fun AboutScreen(actions: AboutActions) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_about),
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
                        .padding(start = 8.dp, end = 8.dp, top = 0.dp, bottom = 20.dp),
                ) {
                    GroupTitle(stringResource(R.string.ab_g_data))
                    AboutCard {
                        Para(AnnotatedString(stringResource(R.string.ab_data_1)))
                        Para(AnnotatedString(stringResource(R.string.ab_data_2)))
                    }
                    GroupTitle(stringResource(R.string.ab_g_net))
                    AboutCard {
                        Bullet(labelled(R.string.ab_net_mosque_l, R.string.ab_net_mosque))
                        Bullet(labelled(R.string.ab_net_map_l, R.string.ab_net_map))
                        Bullet(labelled(R.string.ab_net_audio_l, R.string.ab_net_audio))
                        Para(AnnotatedString(stringResource(R.string.ab_net_ip)))
                    }
                    GroupTitle(stringResource(R.string.ab_g_credit))
                    AboutCard {
                        Bullet(linked(R.string.ab_cr_osm_pre, R.string.ab_cr_osm_link, R.string.ab_cr_osm_post, "https://www.openstreetmap.org/copyright"))
                        Bullet(linked(R.string.ab_cr_audio_pre, R.string.ab_cr_audio_link, R.string.ab_cr_audio_post, "https://mp3quran.net"))
                        Bullet(AnnotatedString(stringResource(R.string.ab_cr_en_tr)))
                        Bullet(AnnotatedString(stringResource(R.string.ab_cr_en_tf)))
                    }
                    GroupTitle(stringResource(R.string.ab_g_prayer))
                    AboutCard {
                        Para(AnnotatedString(stringResource(R.string.ab_prayer)))
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

@Composable
private fun labelled(label: Int, body: Int): AnnotatedString {
    val l = stringResource(label)
    val b = stringResource(body)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(l) }
        append(" ")
        append(b)
    }
}

@Composable
private fun linked(pre: Int, link: Int, post: Int, url: String): AnnotatedString {
    val a = stringResource(pre)
    val b = stringResource(link)
    val d = stringResource(post)
    return buildAnnotatedString {
        append(a)
        withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline)))) { append(b) }
        append(d)
    }
}

/** `.card`: margin 12 0 (the 12 above is the GroupTitle's bottom padding, so only the bottom margin is added here). */
@Composable
private fun AboutCard(content: @Composable () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun Para(text: AnnotatedString) {
    Text(text, style = cssText(16.sp, 400, 1.7f), color = AppTheme.colors.ink, modifier = Modifier.padding(bottom = 8.dp))
}

/** `ul` (padding-left 20) + `li`. */
@Composable
private fun Bullet(text: AnnotatedString) {
    Row(Modifier.padding(bottom = 8.dp)) {
        Text("•", style = cssText(16.sp, 400, 1.7f), color = AppTheme.colors.ink, modifier = Modifier.width(20.dp).padding(start = 6.dp))
        Text(text, style = cssText(16.sp, 400, 1.7f), color = AppTheme.colors.ink)
    }
}
