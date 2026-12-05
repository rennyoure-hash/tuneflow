package com.tuneflow.music.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ColorExtractor {
    private val cache = LruCache<String, Int>(48)

    suspend fun extractDominantColor(
        context: Context,
        imageUrl: String?,
        fallback: Color = Color(0xFF282828)
    ): Color {
        if (imageUrl.isNullOrBlank()) return fallback
        cache.get(imageUrl)?.let { return Color(it) }

        return withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching fallback
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching fallback
                val palette = Palette.from(bitmap).generate()
                val rawInt = palette.getDarkVibrantColor(
                    palette.getVibrantColor(
                        palette.getDarkMutedColor(
                            palette.getDominantColor(0xFF282828.toInt())
                        )
                    )
                )
                val extracted = Color(rawInt)
                val tuned = lerp(extracted, SpotifyBlack, 0.25f)
                cache.put(imageUrl, tuned.value.toInt())
                tuned
            }.getOrElse { fallback }
        }
    }
}

@Composable
fun rememberDominantColor(
    imageUrl: String?,
    fallback: Color = Color(0xFF282828)
): Color {
    val context = LocalContext.current
    var color by remember(imageUrl) { mutableStateOf(fallback) }

    LaunchedEffect(imageUrl) {
        color = ColorExtractor.extractDominantColor(context, imageUrl, fallback)
    }
    return color
}
