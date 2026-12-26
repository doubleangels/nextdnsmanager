package com.doubleangels.nextdnsmanagement.design.favicon

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.core.favicon.FaviconUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import java.io.File
import java.io.IOException
import java.net.IDN
import java.util.concurrent.TimeUnit

/**
 * Loads service icons from NextDNS's favicon service (D7, ADR 0008).
 *
 * The client is separate from the API client and has no key interceptor, so the API key can
 * never reach this host. Icons are kept in memory for the process and on disk for as long as
 * the service allows (a week). A missing icon is remembered for the process, so a list full of
 * unknown domains asks once per domain. Network failures are not remembered and retry later.
 */
class Favicons(context: Context, userAgent: String) {
    private val client = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "favicons"), DISK_BYTES))
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build()) }
        .build()

    private val memory = LruCache<String, Any>(MEMORY_ENTRIES)
    private val gate = Semaphore(PARALLEL)

    /** The icon already in memory, or null. Lets a row draw its icon in the first frame. */
    fun cached(domain: String, pixels: Int, dark: Boolean): ImageBitmap? =
        key(domain, pixels, dark)?.let { memory.get(it) as? ImageBitmap }

    /** The icon for [domain], or null when the service has none or cannot be reached. */
    suspend fun load(domain: String, pixels: Int, dark: Boolean): ImageBitmap? {
        val key = key(domain, pixels, dark) ?: return null
        when (val hit = memory.get(key)) {
            is ImageBitmap -> return hit
            MISSING -> return null
        }
        val url = FaviconUrl.of(domain, pixels, dark) ?: return null
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                try {
                    client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                        val image = if (response.isSuccessful) decode(response.body.source()) else null
                        // A 404, an oversized body or an undecodable image will not improve on retry.
                        if (image != null || response.code in 400..499 || response.isSuccessful) memory.put(key, image ?: MISSING)
                        image
                    }
                } catch (_: IOException) {
                    null
                }
            }
        }
    }

    /** Reads at most [MAX_BYTES]. A larger body is not an icon, whatever its headers say. */
    private fun decode(source: BufferedSource): ImageBitmap? {
        if (source.request(MAX_BYTES + 1)) return null
        val bytes = source.buffer.readByteArray()
        return if (bytes.isEmpty()) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }

    private fun key(domain: String, pixels: Int, dark: Boolean): String? =
        FaviconUrl.normalize(domain)?.let { "$it|${FaviconUrl.sizeFor(pixels)}|$dark" }

    private companion object {
        val MISSING = Any()
        const val MEMORY_ENTRIES = 300
        const val DISK_BYTES = 8L * 1024 * 1024
        const val MAX_BYTES = 64L * 1024
        const val PARALLEL = 4
    }
}

/** The loader for the window. Previews and screenshot tests leave it null and show monograms. */
val LocalFavicons = staticCompositionLocalOf<Favicons?> { null }

/**
 * A domain's favicon, with a monogram while it loads and when there is none. Decorative: the
 * domain is always written next to it, so it has no content description.
 */
@Composable
fun DomainIcon(domain: String, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val favicons = LocalFavicons.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState(favicons?.cached(domain, pixels, dark), favicons, domain, pixels, dark) {
        if (value == null && favicons != null) value = favicons.load(domain, pixels, dark)
    }
    Box(modifier.size(size).clip(RoundedCornerShape(size / 4)), contentAlignment = Alignment.Center) {
        val image = icon
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Text(monogram(domain), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The first letter of the name under the top-level domain: `i.instagram.com` gives `I`. */
private fun monogram(domain: String): String {
    val labels = (FaviconUrl.normalize(domain) ?: return "?").split('.').filter { it.isNotEmpty() }
    val label = if (labels.size >= 2) labels[labels.size - 2] else labels.firstOrNull().orEmpty()
    // `xn--bcher-kva` is shown as `bücher`, so its monogram is B, not X.
    val name = if (label.startsWith("xn--")) runCatching { IDN.toUnicode(label) }.getOrDefault(label) else label
    return name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
}
