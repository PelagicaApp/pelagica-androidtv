package app.pelagica.androidtv.data

import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

internal class StudioLogos(cacheDir: File) {
    private val cacheFile = File(cacheDir, "studio-logos.json")
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var logos: Map<String, String>? = null

    suspend fun preload() {
        load()
    }

    suspend fun logoUrl(studioName: String): String? =
        load()[studioName]?.let { "$TmdbImageBase$it" }

    private suspend fun load(): Map<String, String> = mutex.withLock {
        logos ?: withContext(Dispatchers.IO) {
            val cached = if (cacheFile.exists()) runCatching { cacheFile.inputStream().use(::parse) }.getOrNull() else null
            if (cached != null && System.currentTimeMillis() - cacheFile.lastModified() > MaxAgeMillis) {
                scope.launch { download()?.let { logos = it } }
            }
            cached ?: download() ?: emptyMap()
        }.also { logos = it }
    }

    private fun download(): Map<String, String>? = runCatching {
        val connection = URL(IndexUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 30_000
        try {
            if (connection.responseCode != 200) return null
            val temp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            val parsed = temp.inputStream().use(::parse)
            temp.renameTo(cacheFile)
            parsed
        } finally {
            connection.disconnect()
        }
    }.onFailure { Log.w(TAG, "Failed to load studio logos", it) }.getOrNull()

    private fun parse(input: InputStream): Map<String, String> {
        val result = HashMap<String, String>()
        JsonReader(input.reader()).use { reader ->
            reader.beginObject()
            while (reader.hasNext()) {
                val name = reader.nextName()
                reader.beginObject()
                while (reader.hasNext()) {
                    if (reader.nextName() == "logo_path" && reader.peek() == JsonToken.STRING) {
                        result[name] = reader.nextString()
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
            }
            reader.endObject()
        }
        return result
    }

    private companion object {
        const val TAG = "StudioLogos"
        const val IndexUrl = "https://studios.pelagica.app/companies_minimal.json"
        const val TmdbImageBase = "https://image.tmdb.org/t/p/w300_filter(duotone,ffffff,bababa)"
        const val MaxAgeMillis = 7L * 24 * 60 * 60 * 1000
    }
}
