package com.katoaapps.openminilaunch.features.appearance

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateOf
import com.katoaapps.openminilaunch.model.HomeWallpaperAppearance
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class HomeWallpaperRepository(context: Context) {
    private val appContext = context.applicationContext
    private val wallpaperDirectory = File(appContext.filesDir, "appearance")
    private val wallpaperManager = WallpaperManager.getInstance(appContext)
    private val systemWallpaperAppearanceState = mutableStateOf(readSystemWallpaperAppearance())
    /** The user's retained gallery crop. Bundled wallpaper choices must not replace this file. */
    val wallpaperFile = File(wallpaperDirectory, "home-wallpaper.jpg")
    val systemWallpaperAppearance: HomeWallpaperAppearance?
        get() = systemWallpaperAppearanceState.value

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                wallpaperManager.addOnColorsChangedListener(
                    { colors, which ->
                        if (which and WallpaperManager.FLAG_SYSTEM != 0) {
                            colors?.toContrastAppearance()?.let { appearance ->
                                systemWallpaperAppearanceState.value = appearance
                            }
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
            }
        }
    }

    fun hasWallpaper(): Boolean = wallpaperFile.isFile && wallpaperFile.length() > 0L

    /** Deletes only Mink's retained gallery copy; Android's active system wallpaper is untouched. */
    fun clearStoredWallpaper(): Boolean {
        val pendingFile = File(wallpaperDirectory, "home-wallpaper.pending.jpg")
        return (!wallpaperFile.exists() || wallpaperFile.delete()) &&
            (!pendingFile.exists() || pendingFile.delete())
    }

    fun loadThumbnail(maximumSide: Int): Bitmap? = if (wallpaperFile.isFile) {
        decodeSampled(maximumSide) { options ->
            BitmapFactory.decodeFile(wallpaperFile.absolutePath, options)
        }
    } else null

    fun loadBundledThumbnail(@DrawableRes drawableRes: Int, maximumSide: Int): Bitmap? =
        decodeSampled(maximumSide) { options ->
            BitmapFactory.decodeResource(appContext.resources, drawableRes, options)
        }

    /**
     * Refreshes the contrast sample after Home becomes visible. On recent Android versions the
     * raw wallpaper may be private, so WallpaperColors' dark-text hint remains the reliable
     * fallback instead of borrowing the selected theme's unrelated background color.
     */
    suspend fun refreshSystemWallpaperAppearance() {
        val refreshed = withContext(Dispatchers.IO) {
            readSystemWallpaperPixelsAppearance() ?: readSystemWallpaperAppearance()
        }
        if (refreshed != null) systemWallpaperAppearanceState.value = refreshed
    }

    /**
     * Android may withhold the raw system wallpaper from third-party apps. Return a private,
     * recyclable thumbnail when access is available and let the caller use wallpaper colors
     * as its permission-free fallback.
     */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun loadSystemWallpaperThumbnail(maximumSide: Int): Bitmap? = runCatching {
        val drawable = wallpaperManager.drawable ?: return@runCatching null
        val source = (drawable as? BitmapDrawable)?.bitmap
        if (source != null && source.width > 0 && source.height > 0) {
            val scale = (maximumSide.toFloat() / maxOf(source.width, source.height)).coerceAtMost(1f)
            val width = (source.width * scale).roundToInt().coerceAtLeast(1)
            val height = (source.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, width, height, true)
                .takeUnless { it === source }
                ?: source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val sourceWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: maximumSide
            val sourceHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: maximumSide
            val scale = (maximumSide.toFloat() / maxOf(sourceWidth, sourceHeight)).coerceAtMost(1f)
            val width = (sourceWidth * scale).roundToInt().coerceAtLeast(1)
            val height = (sourceHeight * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                drawable.setBounds(0, 0, width, height)
                drawable.draw(Canvas(bitmap))
            }
        }
    }.getOrNull()

    private fun decodeSampled(
        maximumSide: Int,
        decode: (BitmapFactory.Options) -> Bitmap?,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maximumSide) {
            sampleSize *= 2
        }
        return decode(BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    fun readStoredAppearance(): HomeWallpaperAppearance? {
        val thumbnail = loadThumbnail(maximumSide = 256) ?: return null
        return try {
            HomeWallpaperAppearanceAnalyzer.analyze(thumbnail)
        } finally {
            thumbnail.recycle()
        }
    }

    fun readBundledAppearance(@DrawableRes drawableRes: Int): Result<HomeWallpaperAppearance> = runCatching {
        val thumbnail = checkNotNull(loadBundledThumbnail(drawableRes, maximumSide = 256)) {
            "Unable to decode bundled wallpaper"
        }
        try {
            HomeWallpaperAppearanceAnalyzer.analyze(thumbnail)
        } finally {
            thumbnail.recycle()
        }
    }

    /** Saves Mink's private copy before Android is asked to change the system wallpaper. */
    fun save(bitmap: Bitmap): Result<HomeWallpaperAppearance> = runCatching {
        val appearance = HomeWallpaperAppearanceAnalyzer.analyze(bitmap)
        wallpaperDirectory.mkdirs()
        val pendingFile = File(wallpaperDirectory, "home-wallpaper.pending.jpg")
        pendingFile.outputStream().buffered().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 94, output)) {
                "Unable to encode wallpaper"
            }
        }
        try {
            check(
                pendingFile.renameTo(wallpaperFile) ||
                    pendingFile.copyTo(wallpaperFile, overwrite = true).exists(),
            ) {
                "Unable to save wallpaper"
            }
        } finally {
            pendingFile.delete()
        }
        appearance
    }

    fun applyToSystem(): Result<Unit> = runCatching {
        check(hasWallpaper()) { "No saved wallpaper to apply" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(wallpaperFile.absolutePath, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            runCatching { wallpaperManager.suggestDesiredDimensions(bounds.outWidth, bounds.outHeight) }
        }
        wallpaperFile.inputStream().buffered().use { input ->
            wallpaperManager.setStream(
                input,
                null,
                false,
                WallpaperManager.FLAG_SYSTEM,
            )
        }
    }

    fun applyBundledToSystem(@DrawableRes drawableRes: Int): Result<Unit> = runCatching {
        appContext.resources.openRawResource(drawableRes).buffered().use { input ->
            wallpaperManager.setStream(
                input,
                null,
                false,
                WallpaperManager.FLAG_SYSTEM,
            )
        }
    }

    private fun readSystemWallpaperAppearance(): HomeWallpaperAppearance? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        return runCatching {
            wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?.toContrastAppearance()
        }.getOrNull()
    }

    private fun readSystemWallpaperPixelsAppearance(): HomeWallpaperAppearance? {
        val thumbnail = loadSystemWallpaperThumbnail(maximumSide = 256) ?: return null
        return try {
            HomeWallpaperAppearanceAnalyzer.analyze(thumbnail)
        } finally {
            thumbnail.recycle()
        }
    }
}

/**
 * WallpaperColors' primary swatch is a palette color, not necessarily the color behind launcher
 * text. Its dark-text hint is Android's explicit statement that dark foregrounds are safe across
 * the wallpaper, so represent that contrast decision with a light/dark reference surface.
 */
@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun WallpaperColors.toContrastAppearance(): HomeWallpaperAppearance {
    val supportsDarkText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
    } else {
        null
    }
    return systemWallpaperContrastAppearance(
        primaryColorArgb = primaryColor.toArgb(),
        supportsDarkText = supportsDarkText,
    )
}

internal fun systemWallpaperContrastAppearance(
    primaryColorArgb: Int,
    supportsDarkText: Boolean?,
): HomeWallpaperAppearance {
    val contrastReference = when (supportsDarkText) {
        true -> 0xFFFFFFFF.toInt()
        false -> 0xFF000000.toInt()
        null -> primaryColorArgb
    }
    return HomeWallpaperAppearance(
        averageColorArgb = contrastReference,
        headerColorArgb = contrastReference,
    )
}
