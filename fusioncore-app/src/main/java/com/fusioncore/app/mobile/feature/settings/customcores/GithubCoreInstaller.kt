package com.fusioncore.app.mobile.feature.settings.customcores

import android.content.Context
import android.net.Uri
import android.os.Build
import com.fusioncore.lib.core.custom.CustomCore
import com.fusioncore.lib.core.custom.CustomCoreRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Installs libretro cores (.so) from GitHub releases, direct URLs or local files.
 * Every library is validated (ELF header, CPU architecture, libretro entry points) before it is registered.
 */
class GithubCoreInstaller(
    private val context: Context,
    private val registry: CustomCoreRegistry,
) {
    class InstallException(message: String) : Exception(message)

    suspend fun installFromInput(
        input: String,
        onProgress: (String) -> Unit,
    ): CustomCore =
        withContext(Dispatchers.IO) {
            val text = input.trim()
            if (text.isEmpty()) throw InstallException("Escribe un repositorio (usuario/repo) o una URL.")

            val tmp = File(context.cacheDir, "core_download.tmp").apply { delete() }
            try {
                val (downloadUrl, label) =
                    if (isDirectLink(text)) {
                        text to text
                    } else {
                        val (owner, repo) = parseRepo(text) ?: throw InstallException("Formato no válido: $text")
                        onProgress("Buscando release de $owner/$repo…")
                        findAssetUrl(owner, repo) to "github.com/$owner/$repo"
                    }

                onProgress("Descargando…")
                download(downloadUrl, tmp)

                val libFile = extractLibrary(tmp, downloadUrl)
                finishInstall(libFile, label, onProgress)
            } finally {
                tmp.delete()
            }
        }

    suspend fun installFromUri(uri: Uri): CustomCore =
        withContext(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "core_import.tmp").apply { delete() }
            try {
                val input =
                    context.contentResolver.openInputStream(uri)
                        ?: throw InstallException("No se pudo abrir el archivo.")
                input.use { ins -> tmp.outputStream().use { ins.copyTo(it) } }
                val name = uri.lastPathSegment.orEmpty()
                val lib = extractLibrary(tmp, name)
                finishInstall(lib, "archivo local", {})
            } finally {
                tmp.delete()
            }
        }

    fun uninstall(core: CustomCore) {
        File(core.path).parentFile?.deleteRecursively()
        registry.remove(core.id)
    }

    // ---- internals ----

    private fun finishInstall(
        lib: File,
        source: String,
        onProgress: (String) -> Unit,
    ): CustomCore {
        onProgress("Validando núcleo…")
        LibretroLibraryValidator.validate(lib)?.let { throw InstallException(it) }

        val id = deriveId(lib.name)
        val dir = File(context.filesDir, "custom_cores/$id").apply { deleteRecursively(); mkdirs() }
        val dest = File(dir, "${id}_libretro_android.so")
        lib.copyTo(dest, overwrite = true)
        dest.setReadOnly()
        lib.delete()

        val core =
            CustomCore(
                id = id,
                displayName = id.replace('_', ' ').replaceFirstChar { it.uppercase() },
                path = dest.absolutePath,
                source = source,
                sha256 = sha256(dest),
                installedAt = System.currentTimeMillis(),
            )
        registry.add(core)
        return core
    }

    private fun deriveId(fileName: String): String {
        val base =
            fileName.lowercase()
                .removeSuffix(".so")
                .removePrefix("lib")
                .replace(Regex("_libretro(_android)?$"), "")
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
        return base.ifEmpty { "core_${System.currentTimeMillis()}" }
    }

    private fun isDirectLink(text: String): Boolean {
        val lower = text.substringBefore('?').lowercase()
        return text.startsWith("http") && (lower.endsWith(".so") || lower.endsWith(".zip"))
    }

    private fun parseRepo(text: String): Pair<String, String>? {
        Regex("github\\.com/([\\w.-]+)/([\\w.-]+)").find(text)?.let {
            return it.groupValues[1] to it.groupValues[2].removeSuffix(".git")
        }
        Regex("^([\\w.-]+)/([\\w.-]+)$").find(text)?.let { return it.groupValues[1] to it.groupValues[2] }
        return null
    }

    private fun findAssetUrl(
        owner: String,
        repo: String,
    ): String {
        val release =
            httpGetJson("https://api.github.com/repos/$owner/$repo/releases/latest", allow404 = true) as? JSONObject
                ?: (httpGetJson("https://api.github.com/repos/$owner/$repo/releases?per_page=5") as JSONArray)
                    .let { arr ->
                        (0 until arr.length()).map { arr.getJSONObject(it) }
                            .firstOrNull { !it.optBoolean("draft") }
                            ?: throw InstallException("El repositorio no tiene releases publicadas.")
                    }

        val assets = release.optJSONArray("assets") ?: JSONArray()
        val best =
            (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .map { it to scoreAsset(it.getString("name")) }
                .filter { it.second > 0 }
                .maxByOrNull { it.second }
                ?: throw InstallException(
                    "La release no incluye ningún .so/.zip compatible con ${Build.SUPPORTED_ABIS.first()}.",
                )
        return best.first.getString("browser_download_url")
    }

    private fun scoreAsset(name: String): Int {
        val n = name.lowercase()
        var score =
            when {
                n.endsWith(".so") -> 10
                n.endsWith(".zip") -> 5
                else -> return 0
            }
        val mine = ABI_TOKENS[Build.SUPPORTED_ABIS.first()].orEmpty()
        val others = ABI_TOKENS.filterKeys { it != Build.SUPPORTED_ABIS.first() }.values.flatten()
        if (mine.any { n.contains(it) }) score += 20
        else if (others.any { n.contains(it) }) return 0
        if (n.contains("android")) score += 5
        if (n.contains("libretro")) score += 3
        return score
    }

    private fun extractLibrary(
        file: File,
        hint: String,
    ): File {
        val isZip =
            FileInputStream(file).use { s ->
                val magic = ByteArray(2)
                s.read(magic) == 2 && magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()
            }
        if (!isZip) return File(context.cacheDir, "extracted_${hint.substringAfterLast('/').ifEmpty { "core.so" }}".replace(Regex("[^A-Za-z0-9._-]"), "_")).also {
            file.copyTo(it, overwrite = true)
        }

        val mine = ABI_TOKENS[Build.SUPPORTED_ABIS.first()].orEmpty()
        var bestName: String? = null
        var bestScore = -1
        var bestFile: File? = null
        ZipInputStream(FileInputStream(file)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (entry.isDirectory || !entry.name.lowercase().endsWith(".so")) return@forEach
                val score = if (mine.any { entry.name.lowercase().contains(it) }) 2 else 1
                if (score > bestScore) {
                    // Only the base name is used: zip paths are never written to disk (no zip-slip).
                    val safe = entry.name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val out = File(context.cacheDir, "extracted_$safe")
                    out.outputStream().use { zip.copyTo(it, MAX_SIZE) }
                    bestFile?.delete()
                    bestFile = out
                    bestName = safe
                    bestScore = score
                }
            }
        }
        return bestFile ?: throw InstallException("El .zip no contiene ningún archivo .so.")
    }

    private fun InputStream.copyTo(
        out: java.io.OutputStream,
        limit: Long,
    ) {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = read(buf)
            if (n < 0) break
            total += n
            if (total > limit) throw InstallException("Archivo demasiado grande.")
            out.write(buf, 0, n)
        }
    }

    private fun ZipInputStream.copyTo(
        out: java.io.OutputStream,
        limit: Long,
    ) = (this as InputStream).copyTo(out, limit)

    private fun download(
        url: String,
        dest: File,
    ) {
        val conn = openConnection(url)
        try {
            if (conn.responseCode !in 200..299) throw InstallException("Descarga fallida (HTTP ${conn.responseCode}).")
            conn.inputStream.use { ins -> dest.outputStream().use { ins.copyTo(it, MAX_SIZE) } }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetJson(
        url: String,
        allow404: Boolean = false,
    ): Any? {
        val conn = openConnection(url)
        try {
            when (conn.responseCode) {
                200 -> {
                    val body = conn.inputStream.bufferedReader().readText()
                    return if (body.trimStart().startsWith("[")) JSONArray(body) else JSONObject(body)
                }
                404 -> if (allow404) return null else throw InstallException("Repositorio no encontrado.")
                403, 429 -> throw InstallException("Límite de la API de GitHub alcanzado. Inténtalo más tarde.")
                else -> throw InstallException("GitHub respondió HTTP ${conn.responseCode}.")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Solo se permiten URLs https." }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "FusionCore-CustomCores")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { s ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_SIZE = 200L * 1024 * 1024

        private val ABI_TOKENS =
            mapOf(
                "arm64-v8a" to listOf("arm64", "aarch64"),
                "armeabi-v7a" to listOf("armeabi", "armv7", "arm32"),
                "x86_64" to listOf("x86_64", "amd64"),
                "x86" to listOf("x86_32", "i686", "-x86.", "_x86."),
            )
    }
}

object LibretroLibraryValidator {
    private val MACHINES = mapOf("arm64-v8a" to 183, "armeabi-v7a" to 40, "x86_64" to 62, "x86" to 3)

    /** Returns an error message, or null if the file looks like a libretro core for this device. */
    fun validate(file: File): String? {
        val header = ByteArray(20)
        file.inputStream().use { if (it.read(header) < 20) return "Archivo demasiado pequeño." }
        if (header[0] != 0x7F.toByte() || header[1] != 'E'.code.toByte() ||
            header[2] != 'L'.code.toByte() || header[3] != 'F'.code.toByte()
        ) return "No es una biblioteca nativa (.so) válida."

        val machine = (header[18].toInt() and 0xFF) or ((header[19].toInt() and 0xFF) shl 8)
        val supported = Build.SUPPORTED_ABIS.mapNotNull { MACHINES[it] }
        if (machine !in supported) {
            return "El núcleo está compilado para otra arquitectura (${Build.SUPPORTED_ABIS.first()} requerido)."
        }
        for (symbol in listOf("retro_api_version", "retro_run", "retro_load_game")) {
            if (!containsBytes(file, symbol.toByteArray())) return "No parece un núcleo libretro (falta $symbol)."
        }
        return null
    }

    private fun containsBytes(
        file: File,
        pattern: ByteArray,
    ): Boolean {
        val buf = ByteArray(256 * 1024)
        var carry = 0
        file.inputStream().use { s ->
            while (true) {
                val n = s.read(buf, carry, buf.size - carry)
                if (n < 0) return false
                val len = carry + n
                for (i in 0..len - pattern.size) {
                    var ok = true
                    for (j in pattern.indices) if (buf[i + j] != pattern[j]) { ok = false; break }
                    if (ok) return true
                }
                carry = minOf(pattern.size - 1, len)
                System.arraycopy(buf, len - carry, buf, 0, carry)
            }
        }
    }
}
