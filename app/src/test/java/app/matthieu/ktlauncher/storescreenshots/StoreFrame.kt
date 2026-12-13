/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.storescreenshots

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.util.Locale

/** Colours of the launcher icon (ink background, white TV) and of the app's blue swatch. */
object StorePalette {
    val Ink = Color(0xFF10131F)
    val InkRule = Color(0xFF2A3042)
    val OnInk = Color(0xFFF2F4F8)
    val OnInkMuted = Color(0xFFA9B1C3)
    val Blue = Color(0xFF36A0FA)
    val Light = Color(0xFFECEFF4)
    val OnLight = Color(0xFF10131F)
    val OnLightMuted = Color(0xFF4A5366)
    val DeepBlue = Color(0xFF045CA7)
    val Bezel = Color(0xFF07080C)
}

data class StoreFonts(val sans: FontFamily, val mono: FontFamily)

enum class Backdrop(
    val background: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    /** The stand under the TV, and the faint TV outline drawn behind the closing frame. */
    val stand: Color,
) {
    INK(StorePalette.Ink, StorePalette.OnInk, StorePalette.OnInkMuted, StorePalette.Blue, Color(0xFF3A4157)),
    LIGHT(StorePalette.Light, StorePalette.OnLight, StorePalette.OnLightMuted, StorePalette.DeepBlue, Color(0xFFB9C0CE)),
}

/** Frame size unit: 1/960 of the canvas width, so the layout scales with the canvas. */
@JvmInline
value class Unit960(val dpPerUnit: Float) {
    operator fun invoke(units: Number): Dp = (units.toFloat() * dpPerUnit).dp
    fun sp(units: Number): TextUnit = (units.toFloat() * dpPerUnit).sp
}

/**
 * A feature screenshot (1920 x 1080): the copy on the left, the TV showing [screen] on the right.
 * The TV is drawn whole: the settings panels sit on the right edge of its screen.
 */
@Composable
fun FeatureFrame(copy: FeatureCopy, backdrop: Backdrop, fonts: StoreFonts, screen: ImageBitmap) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop.background)
            .clipToBounds(),
    ) {
        val u = Unit960(maxWidth.value / 960f)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = u(54))
                .width(u(268)),
        ) {
            Eyebrow(copy.eyebrow, backdrop.accent, fonts, u.sp(11.5))
            Spacer(Modifier.height(u(18)))
            HeadlineText(copy.headline, backdrop, fonts, fontSize = u.sp(34), lineHeight = u.sp(38))
            Spacer(Modifier.height(u(18)))
            Text(
                text = copy.subtitle,
                color = backdrop.muted,
                style = TextStyle(fontFamily = fonts.sans, fontSize = u.sp(14), lineHeight = u.sp(20.5)),
            )
        }
        Tv(
            screen = screen,
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = u(346), y = u(8))
                .width(u(588)),
        )
    }
}

@Composable
fun ClosingFrame(copy: ClosingCopy, fonts: StoreFonts, icon: ImageBitmap) {
    val backdrop = Backdrop.INK
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop.background)
            .clipToBounds(),
    ) {
        val u = Unit960(maxWidth.value / 960f)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .width(u(760)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                bitmap = icon,
                contentDescription = null,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(u(84))
                    .shadow(u(18), RoundedCornerShape(u(20)))
                    .clip(RoundedCornerShape(u(20)))
                    .border(u(1), backdrop.stand, RoundedCornerShape(u(20))),
            )
            Spacer(Modifier.height(u(24)))
            HeadlineText(
                copy.headline, backdrop, fonts,
                fontSize = u.sp(42), lineHeight = u.sp(46), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(u(34)))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u(22))) {
                copy.facts.forEach { fact ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .topRule(StorePalette.InkRule, u(1))
                            .padding(top = u(14)),
                    ) {
                        Text(
                            text = fact.value,
                            color = backdrop.text,
                            style = TextStyle(
                                fontFamily = fonts.sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = u.sp(32),
                                lineHeight = u.sp(36),
                                letterSpacing = (-0.02).em,
                            ),
                        )
                        Spacer(Modifier.height(u(4)))
                        Text(
                            text = fact.label,
                            color = backdrop.muted,
                            style = TextStyle(fontFamily = fonts.sans, fontSize = u.sp(12.5), lineHeight = u.sp(17)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(u(34)))
            Text(
                text = copy.footer.uppercase(Locale.ROOT),
                color = backdrop.accent,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = fonts.mono, fontSize = u.sp(11), letterSpacing = 0.08.em),
            )
        }
    }
}

/**
 * The Play Store feature graphic (1024 x 500). Laid out in dp on a 512 x 250 dp canvas rendered
 * at 2x.
 */
@Composable
fun BannerFrame(copy: BannerCopy, appName: String, fonts: StoreFonts, icon: ImageBitmap, screen: ImageBitmap) {
    val backdrop = Backdrop.INK
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop.background)
            .clipToBounds(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
                .width(222.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .border(0.5.dp, backdrop.stand, RoundedCornerShape(7.dp)),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = appName,
                    color = backdrop.text,
                    style = TextStyle(fontFamily = fonts.sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
                )
            }
            Spacer(Modifier.height(16.dp))
            HeadlineText(copy.headline, backdrop, fonts, fontSize = 27.sp, lineHeight = 31.sp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = copy.tagline.uppercase(Locale.ROOT),
                color = backdrop.accent,
                style = TextStyle(fontFamily = fonts.mono, fontSize = 8.5.sp, letterSpacing = 0.06.em),
            )
        }
        Tv(
            screen = screen,
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 266.dp, y = 4.dp)
                .width(230.dp),
        )
    }
}

/**
 * A TV drawn like the launcher icon: a thin dark bezel and, under it, a short stand bar. The real
 * screen, captured at 1920 x 1080, is scaled down into it.
 */
@Composable
private fun Tv(screen: ImageBitmap, backdrop: Backdrop, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val width = maxWidth
        val bezel = width * 0.012f
        val outer = RoundedCornerShape(width * 0.014f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .shadow(elevation = width * 0.06f, shape = outer, spotColor = Color.Black, ambientColor = Color.Black)
                    .background(StorePalette.Bezel, outer)
                    .border(width * 0.0025f, Color(0xFF2B3040), outer)
                    .padding(bezel),
            ) {
                Image(
                    bitmap = screen,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(width * 0.004f)),
                )
            }
            Spacer(Modifier.height(width * 0.028f))
            Box(
                Modifier
                    .width(width * 0.34f)
                    .height(width * 0.011f)
                    .background(
                        Brush.horizontalGradient(listOf(backdrop.stand.copy(alpha = 0.6f), backdrop.stand, backdrop.stand.copy(alpha = 0.6f))),
                        RoundedCornerShape(50),
                    ),
            )
        }
    }
}

@Composable
private fun Eyebrow(text: String, color: Color, fonts: StoreFonts, fontSize: TextUnit) {
    Text(
        text = text.uppercase(Locale.ROOT),
        color = color,
        style = TextStyle(
            fontFamily = fonts.mono,
            fontWeight = FontWeight.Medium,
            fontSize = fontSize,
            letterSpacing = 0.08.em,
        ),
    )
}

@Composable
private fun HeadlineText(
    headline: Headline,
    backdrop: Backdrop,
    fonts: StoreFonts,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    textAlign: TextAlign = TextAlign.Start,
) {
    Text(
        text = headline.annotated(backdrop.accent),
        color = backdrop.text,
        style = TextStyle(
            fontFamily = fonts.sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            lineHeight = lineHeight,
            letterSpacing = (-0.025).em,
            textAlign = textAlign,
        ),
    )
}

private fun Headline.annotated(accentColor: Color): AnnotatedString = buildAnnotatedString {
    append(plain)
    withStyle(SpanStyle(color = accentColor)) { append(accent) }
}

private fun Modifier.topRule(color: Color, width: Dp): Modifier = drawBehind {
    drawRect(color = color, size = Size(size.width, width.toPx()))
}
