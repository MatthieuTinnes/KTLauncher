/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.storescreenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import app.matthieu.ktlauncher.data.AppsRepository
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.system.AppsSource
import app.matthieu.ktlauncher.data.system.PackageEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * The apps installed on the demo TV. They are all made up — names, banners and icons — so the
 * screenshots show no one's brand; banners and icons are drawn here, as TV apps ship them
 * (320 x 180 banner, square icon).
 */
enum class FakeApp(
    val label: String,
    val from: Int,
    val to: Int,
    val glyph: Glyph,
    val font: BannerFont = BannerFont.SANS,
    val sideloaded: Boolean = false,
    val hidden: Boolean = false,
) {
    // Favorites
    LUMEN("Lumen", 0xFFE5484D.toInt(), 0xFF5B0F1A.toInt(), Glyph.PLAY),
    NEBULA("Nebula+", 0xFF6E56CF.toInt(), 0xFF1B1446.toInt(), Glyph.STAR),
    TEMPO("Tempo", 0xFF30A46C.toInt(), 0xFF0B3B26.toInt(), Glyph.BARS),
    KINOSCOPE("Kinoscope", 0xFFF5A524.toInt(), 0xFF7A3B05.toInt(), Glyph.RING, BannerFont.SERIF),
    AIRWAVE("Airwave", 0xFF12A5B5.toInt(), 0xFF073B4C.toInt(), Glyph.WAVES),
    NORTHLIGHT("Northlight", 0xFF3E63DD.toInt(), 0xFF0D1A4A.toInt(), Glyph.DIAMOND, BannerFont.SERIF),
    HEARTH("Hearth", 0xFFF76B15.toInt(), 0xFF6B1D06.toInt(), Glyph.SUN),

    // Movies & series
    CINEVILLE("Cinéville", 0xFF1F2937.toInt(), 0xFF7F1D1D.toInt(), Glyph.PLAY, BannerFont.SERIF),
    REELBOX("Reel Box", 0xFFD6409F.toInt(), 0xFF4A0D35.toInt(), Glyph.BLOCKS),
    ARCADIA("Arcadia TV", 0xFF0091FF.toInt(), 0xFF002B5C.toInt(), Glyph.PLUS),
    SPORTLINE("Sportline", 0xFF46A758.toInt(), 0xFF10331A.toInt(), Glyph.CHEVRONS, BannerFont.CONDENSED),
    VISTA("Vista News", 0xFFE54D2E.toInt(), 0xFF2A0D08.toInt(), Glyph.DIAMOND, BannerFont.CONDENSED),
    ATLAS("Atlas Weather", 0xFF4CC3FF.toInt(), 0xFF0B4F8A.toInt(), Glyph.SUN),

    // Games
    PIXEL_QUEST("Pixel Quest", 0xFF8E4EC6.toInt(), 0xFF2A1046.toInt(), Glyph.BLOCKS, BannerFont.MONO),
    ORBIT_RACER("Orbit Racer", 0xFFFFC53D.toInt(), 0xFFB4410A.toInt(), Glyph.BOLT, BannerFont.CONDENSED),
    TILE_TACTICS("Tile Tactics", 0xFF0D9488.toInt(), 0xFF053B36.toInt(), Glyph.DIAMOND),
    NEON_DRIFT("Neon Drift", 0xFFEC4899.toInt(), 0xFF1E1B4B.toInt(), Glyph.CHEVRONS, BannerFont.MONO),
    COSMO_GOLF("Cosmo Golf", 0xFF65A30D.toInt(), 0xFF1A2E05.toInt(), Glyph.RING),
    BLOCK_PARTY("Block Party", 0xFFF97316.toInt(), 0xFF7C2D12.toInt(), Glyph.BLOCKS),
    NIGHT_CHESS("Night Chess", 0xFF475569.toInt(), 0xFF0F172A.toInt(), Glyph.STAR, BannerFont.SERIF),
    STARFARM("Starfarm", 0xFF84CC16.toInt(), 0xFF166534.toInt(), Glyph.SUN),

    // Phone apps, without a TV banner
    FILENEST("FileNest", 0xFF3B82F6.toInt(), 0xFF1E3A8A.toInt(), Glyph.FOLDER, sideloaded = true),
    JOTTER("Jotter", 0xFFFBBF24.toInt(), 0xFFB45309.toInt(), Glyph.LINES, sideloaded = true),
    WAYPOINT("Waypoint", 0xFF14B8A6.toInt(), 0xFF115E59.toInt(), Glyph.RING, sideloaded = true),
    CALCULA("Calcula", 0xFF64748B.toInt(), 0xFF1E293B.toInt(), Glyph.PLUS, sideloaded = true),

    // Hidden
    SETUP("Setup Assistant", 0xFF94A3B8.toInt(), 0xFF334155.toInt(), Glyph.RING, hidden = true),
    DEMO("Store Demo", 0xFF94A3B8.toInt(), 0xFF334155.toInt(), Glyph.PLAY, hidden = true),
    ;

    val packageName: String = "com.example.${name.lowercase().replace("_", "")}"
}

enum class Glyph { PLAY, STAR, BARS, RING, WAVES, DIAMOND, SUN, BLOCKS, PLUS, CHEVRONS, BOLT, FOLDER, LINES }

enum class BannerFont { SANS, SERIF, CONDENSED, MONO }

/** The demo categories, top to bottom, with their apps in order. */
enum class DemoCategory(val apps: List<FakeApp>, val type: CategoryType, val sort: CategorySort = CategorySort.MANUAL) {
    FAVORITES(
        listOf(FakeApp.LUMEN, FakeApp.NEBULA, FakeApp.TEMPO, FakeApp.KINOSCOPE, FakeApp.AIRWAVE, FakeApp.NORTHLIGHT, FakeApp.HEARTH),
        CategoryType.ROW,
    ),
    MOVIES(
        listOf(FakeApp.CINEVILLE, FakeApp.ARCADIA, FakeApp.REELBOX, FakeApp.SPORTLINE, FakeApp.VISTA, FakeApp.ATLAS),
        CategoryType.ROW,
    ),
    GAMES(
        listOf(
            FakeApp.PIXEL_QUEST, FakeApp.ORBIT_RACER, FakeApp.TILE_TACTICS, FakeApp.NEON_DRIFT,
            FakeApp.COSMO_GOLF, FakeApp.BLOCK_PARTY, FakeApp.NIGHT_CHESS, FakeApp.STARFARM,
        ),
        CategoryType.GRID,
        CategorySort.ALPHABETICAL,
    ),
    NON_TV(FakeApp.entries.filter { it.sideloaded }, CategoryType.ROW),
    ;

    fun name(names: CategoryNames): String = when (this) {
        FAVORITES -> names.favorites
        MOVIES -> names.movies
        GAMES -> names.games
        NON_TV -> names.nonTv
    }
}

/** [AppsSource] serving the [FakeApp]s, with the banners and icons drawn once. */
class FakeAppsSource(sans: Typeface) : AppsSource {
    private val artist = AppArtist(sans)
    private val apps = FakeApp.entries.map { fake ->
        App(
            packageName = fake.packageName,
            name = fake.label,
            version = "1.0",
            banner = if (fake.sideloaded) null else artist.banner(fake),
            icon = artist.icon(fake),
            sideloaded = fake.sideloaded,
        )
    }

    override fun getApplications(): List<App> = apps
    override fun applicationExists(packageName: String): Boolean = apps.any { it.packageName == packageName }
    override fun packageEvents(): Flow<PackageEvent> = emptyFlow()
}

/**
 * Lays the demo categories out in [repository], freshly initialized with [FakeAppsSource]: the
 * default "TV applications" grid is replaced by [DemoCategory], and the hidden apps are hidden.
 */
suspend fun arrangeDemoCategories(repository: AppsRepository, names: CategoryNames) {
    fun categories(): List<Category> = repository.state.value.categoriesWithApps.map { it.category }
    fun app(fake: FakeApp): App = repository.state.value.applications.first { it.packageName == fake.packageName }

    val nonTv = categories().first { category ->
        repository.state.value.categoriesWithApps.first { it.category == category }.applications.any { it.sideloaded }
    }
    categories().filter { it.id != nonTv.id }.forEach { repository.deleteCategory(it) }
    // New categories go on top: add them bottom first.
    DemoCategory.entries.filter { it != DemoCategory.NON_TV }.reversed().forEach { demo ->
        repository.addCategory(demo.name(names))
        val category = categories().first()
        demo.apps.forEach { repository.addToCategory(app(it), category) }
        if (demo.type != CategoryType.ROW) repository.setCategoryType(category, demo.type)
        if (demo.sort != CategorySort.MANUAL) repository.setCategorySort(category, demo.sort)
    }
    repository.renameCategory(nonTv, names.nonTv)
    FakeApp.entries.filter { it.hidden }.forEach { repository.hideApplication(app(it)) }
}

/** Renames the demo categories, e.g. when switching the language of the screenshots. */
suspend fun renameDemoCategories(repository: AppsRepository, from: CategoryNames, to: CategoryNames) {
    DemoCategory.entries.forEach { demo ->
        val category = repository.state.value.categoriesWithApps.first { it.category.name == demo.name(from) }.category
        repository.renameCategory(category, demo.name(to))
    }
}

/** Draws the made-up banners and icons, as PNG bytes like the ones the launcher stores. */
private class AppArtist(private val sans: Typeface) {

    fun banner(app: FakeApp): ByteArray = draw(BANNER_WIDTH, BANNER_HEIGHT) { canvas ->
        val w = BANNER_WIDTH.toFloat()
        val h = BANNER_HEIGHT.toFloat()
        background(canvas, app, w, h)
        val glyphSize = h * 0.34f
        val text = textPaint(app.font)
        // Glyph and wordmark side by side, centred as one block.
        text.textSize = h * 0.21f
        val gap = h * 0.09f
        val maxText = w - glyphSize - gap - w * 0.16f
        val measured = text.measureText(app.label)
        if (measured > maxText) text.textSize *= maxText / measured
        val textWidth = text.measureText(app.label)
        val left = (w - glyphSize - gap - textWidth) / 2f
        drawGlyph(canvas, app.glyph, left + glyphSize / 2f, h / 2f, glyphSize)
        val baseline = h / 2f - (text.descent() + text.ascent()) / 2f
        canvas.drawText(app.label, left + glyphSize + gap, baseline, text)
    }

    fun icon(app: FakeApp): ByteArray = draw(ICON_SIZE, ICON_SIZE) { canvas ->
        val s = ICON_SIZE.toFloat()
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, s, s), s * 0.22f, s * 0.22f, Path.Direction.CW) }
        canvas.clipPath(clip)
        background(canvas, app, s, s)
        drawGlyph(canvas, app.glyph, s / 2f, s / 2f, s * 0.48f)
    }

    private fun background(canvas: Canvas, app: FakeApp, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w, h, app.from, app.to, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        // A soft light in the top-left corner, for some depth.
        paint.shader = RadialGradient(w * 0.2f, h * 0.1f, w * 0.7f, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun textPaint(font: BannerFont) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WHITE
        typeface = when (font) {
            BannerFont.SANS -> sans
            BannerFont.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            BannerFont.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
            BannerFont.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        letterSpacing = if (font == BannerFont.CONDENSED) 0.04f else -0.01f
    }

    private fun drawGlyph(canvas: Canvas, glyph: Glyph, cx: Float, cy: Float, size: Float) {
        val r = size / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WHITE
            style = Paint.Style.STROKE
            strokeWidth = size * 0.13f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when (glyph) {
            Glyph.PLAY -> canvas.drawPath(
                Path().apply {
                    moveTo(cx - r * 0.7f, cy - r * 0.85f)
                    lineTo(cx + r * 0.9f, cy)
                    lineTo(cx - r * 0.7f, cy + r * 0.85f)
                    close()
                },
                fill,
            )

            Glyph.STAR -> canvas.drawPath(
                Path().apply {
                    for (i in 0 until 10) {
                        val radius = if (i % 2 == 0) r else r * 0.45f
                        val angle = Math.toRadians(-90.0 + i * 36.0)
                        val x = cx + radius * cos(angle).toFloat()
                        val y = cy + radius * sin(angle).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                },
                fill,
            )

            Glyph.BARS -> listOf(0.45f, 0.9f, 0.65f, 1f).forEachIndexed { i, height ->
                val barWidth = size * 0.17f
                val x = cx - r + i * size * 0.27f
                canvas.drawRoundRect(
                    RectF(x, cy + r - size * height, x + barWidth, cy + r),
                    barWidth / 2f, barWidth / 2f, fill,
                )
            }

            Glyph.RING -> {
                canvas.drawCircle(cx, cy, r * 0.82f, stroke)
                canvas.drawCircle(cx, cy, r * 0.25f, fill)
            }

            Glyph.WAVES -> {
                canvas.drawCircle(cx - r * 0.55f, cy + r * 0.55f, size * 0.09f, fill)
                listOf(0.75f, 1.35f).forEach { radius ->
                    val box = RectF(
                        cx - r * 0.55f - r * radius, cy + r * 0.55f - r * radius,
                        cx - r * 0.55f + r * radius, cy + r * 0.55f + r * radius,
                    )
                    canvas.drawArc(box, -90f, 90f, false, stroke)
                }
            }

            Glyph.DIAMOND -> canvas.drawPath(
                Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.8f, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.8f, cy)
                    close()
                },
                fill,
            )

            Glyph.SUN -> {
                canvas.drawCircle(cx, cy, r * 0.42f, fill)
                val ray = Paint(stroke).apply { strokeWidth = size * 0.09f }
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    canvas.drawLine(
                        cx + r * 0.66f * cos(angle).toFloat(), cy + r * 0.66f * sin(angle).toFloat(),
                        cx + r * 0.95f * cos(angle).toFloat(), cy + r * 0.95f * sin(angle).toFloat(),
                        ray,
                    )
                }
            }

            Glyph.BLOCKS -> {
                val cell = size * 0.44f
                val corner = size * 0.08f
                listOf(0 to 0, 1 to 0, 0 to 1).forEach { (col, row) ->
                    val x = cx - r + col * (size - cell)
                    val y = cy - r + row * (size - cell)
                    canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), corner, corner, fill)
                }
                val x = cx + r - cell
                val y = cy + r - cell
                canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), corner, corner, stroke.apply { strokeWidth = size * 0.08f })
            }

            Glyph.PLUS -> {
                canvas.drawLine(cx - r * 0.8f, cy, cx + r * 0.8f, cy, stroke)
                canvas.drawLine(cx, cy - r * 0.8f, cx, cy + r * 0.8f, stroke)
            }

            Glyph.CHEVRONS -> listOf(-0.45f, 0.35f).forEach { dx ->
                canvas.drawPath(
                    Path().apply {
                        moveTo(cx + r * (dx - 0.3f), cy - r * 0.7f)
                        lineTo(cx + r * (dx + 0.3f), cy)
                        lineTo(cx + r * (dx - 0.3f), cy + r * 0.7f)
                    },
                    stroke,
                )
            }

            Glyph.BOLT -> canvas.drawPath(
                Path().apply {
                    moveTo(cx + r * 0.2f, cy - r)
                    lineTo(cx - r * 0.6f, cy + r * 0.15f)
                    lineTo(cx - r * 0.02f, cy + r * 0.15f)
                    lineTo(cx - r * 0.2f, cy + r)
                    lineTo(cx + r * 0.6f, cy - r * 0.15f)
                    lineTo(cx + r * 0.02f, cy - r * 0.15f)
                    close()
                },
                fill,
            )

            Glyph.FOLDER -> canvas.drawPath(
                Path().apply {
                    moveTo(cx - r, cy - r * 0.7f)
                    lineTo(cx - r * 0.2f, cy - r * 0.7f)
                    lineTo(cx, cy - r * 0.45f)
                    lineTo(cx + r, cy - r * 0.45f)
                    lineTo(cx + r, cy + r * 0.75f)
                    lineTo(cx - r, cy + r * 0.75f)
                    close()
                },
                fill,
            )

            Glyph.LINES -> listOf(1f, 1f, 0.6f).forEachIndexed { i, length ->
                val y = cy - r * 0.6f + i * r * 0.6f
                canvas.drawLine(cx - r * 0.75f, y, cx - r * 0.75f + r * 1.5f * length, y, stroke)
            }
        }
    }

    private fun draw(width: Int, height: Int, block: (Canvas) -> Unit): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        block(Canvas(bitmap))
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }.also { bitmap.recycle() }
    }

    private companion object {
        const val BANNER_WIDTH = 320
        const val BANNER_HEIGHT = 180
        const val ICON_SIZE = 192
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
