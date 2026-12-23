package dk.joachim.shopping.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dk.joachim.shopping.data.network.NetworkConfig
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request

// Only retry while this selection is active. A fresh foreground entry can try again.
internal suspend fun <T : Any> loadThemeWithRetry(
    pause: suspend (Long) -> Unit = { delay(it) },
    load: suspend () -> T?,
): T? {
    for (wait in listOf(1000L, 3000L)) {
        load()?.let { return it }
        pause(wait)
    }
    return load()
}

internal class ThemeRepository(context: Context) {
    val updates = ThemeUpdateSchedule()
    private val preferences = context.getSharedPreferences("theme_updates", Context.MODE_PRIVATE)
    private val directory = File(context.filesDir, "themes")
    private val manifest = AtomicFile(File(directory, "manifest.json"))
    private val bundled = context.assets.open("manifest.json").bufferedReader().use {
        ThemeCatalog.parse(it.readText())
    }
    val initial = runCatching { ThemeCatalog.parse(manifest.readFully().decodeToString()) }
        .getOrNull()?.takeIf { it.revision >= bundled.revision } ?: bundled

    fun lastChecked(catalog: ThemeCatalog): Long =
        if (preferences.getInt("revision", -1) == catalog.revision) preferences.getLong("checked", 0L) else 0L

    suspend fun refresh(current: ThemeCatalog): ThemeCatalog? = withContext(Dispatchers.IO) {
        try {
            val bytes = download("catalog/manifest.json", 128 * 1024)
            val next = ThemeCatalog.parse(bytes.decodeToString())
            val latest = if (next.revision > current.revision) {
                manifest.replace(bytes)
                next
            } else current
            preferences.edit()
                .putInt("revision", latest.revision)
                .putLong("checked", System.currentTimeMillis())
                .apply()
            latest
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ThemeRepository", "Keeping local theme catalogue", e)
            null
        }
    }

    suspend fun sheets(
        catalog: ThemeCatalog,
        spec: ThemeSpec,
        cacheOnly: Boolean,
    ): Map<String, ImageBitmap>? = withContext(Dispatchers.IO) {
        if (spec.assets.keys != spec.sheets.keys) return@withContext null
        val result = mutableMapOf<String, ImageBitmap>()
        for ((slot, digest) in spec.assets) {
            ensureActive()
            val file = AtomicFile(File(directory, "${spec.id}/$slot.png"))
            val dimensions = spec.sheets.getValue(slot)
            val previous = cacheLock.withLock { runCatching { file.readFully() }.getOrNull() }
            try {
                val cached = previous != null && previous.sha256() == digest
                if (!cached && cacheOnly) return@withContext null
                val bytes = if (cached) requireNotNull(previous) else download(catalog.assetPath(spec, slot), 8 * 1024 * 1024)
                require(cached || bytes.sha256() == digest)
                ensureActive()
                val image = decode(bytes, dimensions)
                if (!cached) cacheLock.withLock {
                    ensureActive()
                    file.replace(bytes)
                }
                result[slot] = image
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ThemeRepository", "Theme unavailable at $slot", e)
                return@withContext null
            }
        }
        result
    }

    private fun decode(bytes: ByteArray, dimensions: Pair<Int, Int>): ImageBitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outMimeType == "image/png")
        require(bounds.outWidth == dimensions.first && bounds.outHeight == dimensions.second)
        return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)).asImageBitmap()
    }

    private fun ByteArray.sha256() = MessageDigest.getInstance("SHA-256").digest(this)
        .joinToString("") { "%02x".format(it) }

    private fun AtomicFile.replace(bytes: ByteArray) {
        val stream = startWrite()
        try {
            stream.write(bytes)
            finishWrite(stream)
        } catch (e: Exception) {
            failWrite(stream)
            throw e
        }
    }

    private fun download(path: String, limit: Int): ByteArray {
        val request = Request.Builder().url(NetworkConfig.BASE_URL + "themes/" + path)
            .apply { if (path.endsWith(".json")) header("Cache-Control", "no-cache") }
            .build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Theme download HTTP ${response.code}" }
            val source = requireNotNull(response.body).source()
            require(!source.request(limit.toLong() + 1)) { "Theme download too large" }
            source.readByteArray()
        }
    }

    private companion object {
        val cacheLock = Mutex()
        val client by lazy {
            OkHttpClient.Builder().followRedirects(false).callTimeout(15, TimeUnit.SECONDS).build()
        }
    }
}
