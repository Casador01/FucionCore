package com.fusioncore.lib.bios

import com.fusioncore.common.files.safeDelete
import com.fusioncore.common.kotlin.associateByNotNull
import com.fusioncore.lib.library.SystemCoreConfig
import com.fusioncore.lib.library.SystemID
import com.fusioncore.lib.library.db.entity.Game
import com.fusioncore.lib.storage.DirectoriesManager
import com.fusioncore.lib.storage.StorageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

class BiosManager(private val directoriesManager: DirectoriesManager) {
    private val crcLookup = SUPPORTED_BIOS.associateByNotNull { it.externalCRC32 }
    private val nameLookup = SUPPORTED_BIOS.associateByNotNull { it.externalName }

    fun getMissingBiosFiles(
        coreConfig: SystemCoreConfig,
        game: Game,
    ): List<String> {
        val regionalBiosFiles = coreConfig.regionalBIOSFiles

        val gameLabels =
            Regex("\\([A-Za-z]+\\)")
                .findAll(game.title)
                .map { it.value.drop(1).dropLast(1) }
                .filter { it.isNotBlank() }
                .toSet()

        Timber.d("Found game labels: $gameLabels")

        val requiredRegionalFiles =
            gameLabels.intersect(regionalBiosFiles.keys)
                .ifEmpty { regionalBiosFiles.keys }
                .mapNotNull { regionalBiosFiles[it] }

        Timber.d("Required regional files for game: $requiredRegionalFiles")

        return (coreConfig.requiredBIOSFiles + requiredRegionalFiles)
            .filterNot(::isValidSystemBios)
    }

    fun deleteBiosBefore(timestampMs: Long) {
        Timber.i("Pruning old bios files")
        SUPPORTED_BIOS
            .map { File(directoriesManager.getSystemDirectory(), it.libretroFileName) }
            .filter { it.lastModified() < normalizeTimestamp(timestampMs) }
            .forEach {
                Timber.d("Pruning old bios file: ${it.path}")
                it.safeDelete()
            }
    }

    @Deprecated("Use the suspend variant")
    fun getBiosInfo(): BiosInfo {
        val detected = mutableListOf<Bios>()
        val invalid = mutableListOf<Bios>()
        val notDetected = mutableListOf<Bios>()
        SUPPORTED_BIOS.forEach { bios ->
            val file = File(directoriesManager.getSystemDirectory(), bios.libretroFileName)
            when {
                !file.exists() -> notDetected += bios
                isValidBios(file, bios) -> detected += bios
                else -> invalid += bios
            }
        }
        return BiosInfo(detected, notDetected, invalid)
    }

    suspend fun getBiosInfoAsync(): BiosInfo =
        withContext(Dispatchers.IO) {
            getBiosInfo()
        }

    fun tryAddBiosAfter(
        storageFile: StorageFile,
        inputStream: InputStream,
        timestampMs: Long,
    ): Boolean {
        val bios = findByCRC(storageFile) ?: findByName(storageFile) ?: return false

        Timber.i("Importing bios file: $bios")
        val directory = getSystemDirectory()
        val tempFile = File(directory, ".bios-import-${System.nanoTime()}.tmp")
        try {
            if (!copyBounded(inputStream, tempFile)) return false
            if (!isValidBios(tempFile, bios)) {
                Timber.w("Ignoring BIOS candidate with an unexpected MD5: ${storageFile.name}")
                return false
            }
            installVerifiedBios(bios, tempFile, timestampMs)
            return true
        } finally {
            tempFile.delete()
        }
    }

    suspend fun importBios(inputStream: InputStream): Bios =
        withContext(Dispatchers.IO) {
            val directory = getSystemDirectory()
            val tempFile = File(directory, ".bios-import-${System.nanoTime()}.tmp")
            try {
                if (!copyBounded(inputStream, tempFile)) {
                    throw BiosImportException("El archivo supera el tamaño máximo permitido para una BIOS.")
                }
                val bios = SUPPORTED_BIOS.firstOrNull { isValidBios(tempFile, it) }
                    ?: throw BiosImportException("El archivo no coincide con ninguna BIOS admitida.")
                installVerifiedBios(bios, tempFile, System.currentTimeMillis())
                bios
            } finally {
                tempFile.delete()
            }
        }

    private fun installVerifiedBios(bios: Bios, tempFile: File, timestampMs: Long) {
        val directory = getSystemDirectory()
        val target = File(directory, bios.libretroFileName)
        if (target.isFile && isValidBios(target, bios)) {
            target.setLastModified(normalizeTimestamp(timestampMs))
            return
        }

        val backup = File(directory, ".${bios.libretroFileName}.${System.nanoTime()}.bak")
        var movedOldFile = false
        try {
            if (target.exists()) {
                if (!target.renameTo(backup)) throw IOException("No se pudo guardar la BIOS anterior.")
                movedOldFile = true
            }
            if (!tempFile.renameTo(target)) throw IOException("No se pudo instalar la BIOS verificada.")
            target.setLastModified(normalizeTimestamp(timestampMs))
            if (movedOldFile) backup.delete()
        } catch (exception: Exception) {
            if (movedOldFile && !target.exists() && !backup.renameTo(target)) {
                exception.addSuppressed(IOException("No se pudo restaurar la BIOS anterior."))
            }
            throw exception
        }
    }

    private fun getSystemDirectory(): File {
        val directory = directoriesManager.getSystemDirectory()
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("No se pudo crear la carpeta del sistema.")
        }
        return directory
    }

    private fun copyBounded(inputStream: InputStream, target: File): Boolean {
        var copied = 0L
        var tooLarge = false
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        target.outputStream().buffered().use { output ->
            while (true) {
                val count = inputStream.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val value = inputStream.read()
                    if (value < 0) break
                    copied++
                    if (copied > MAX_BIOS_SIZE_BYTES) {
                        tooLarge = true
                        break
                    }
                    output.write(value)
                    continue
                }
                copied += count
                if (copied > MAX_BIOS_SIZE_BYTES) {
                    tooLarge = true
                    break
                }
                output.write(buffer, 0, count)
            }
        }
        if (tooLarge) target.delete()
        return !tooLarge
    }

    private fun isValidSystemBios(fileName: String): Boolean {
        val file = File(directoriesManager.getSystemDirectory(), fileName)
        if (!file.isFile) return false
        val bios = SUPPORTED_BIOS.firstOrNull { it.libretroFileName == fileName } ?: return true
        return isValidBios(file, bios)
    }

    private fun isValidBios(file: File, bios: Bios): Boolean =
        file.isFile && md5(file).equals(bios.md5, ignoreCase = true)

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02X".format(it.toInt() and 0xFF) }
    }

    private fun findByCRC(storageFile: StorageFile): Bios? {
        return crcLookup[storageFile.crc]
    }

    private fun findByName(storageFile: StorageFile): Bios? {
        return nameLookup[storageFile.name]
    }

    private fun normalizeTimestamp(timestamp: Long) = (timestamp / 1000) * 1000

    data class BiosInfo(
        val detected: List<Bios>,
        val notDetected: List<Bios>,
        val invalid: List<Bios> = emptyList(),
    )

    class BiosImportException(message: String) : IOException(message)

    companion object {
        private const val MAX_BIOS_SIZE_BYTES = 16L * 1024 * 1024

        private val SUPPORTED_BIOS =
            listOf(
                Bios(
                    "scph101.bin",
                    "6E3735FF4C7DC899EE98981385F6F3D0",
                    "PS One 4.5 NTSC-U/C",
                    SystemID.PSX,
                    "171BDCEC",
                ),
                Bios(
                    "scph7001.bin",
                    "1E68C231D0896B7EADCAD1D7D8E76129",
                    "PS Original 4.1 NTSC-U/C",
                    SystemID.PSX,
                    "502224B6",
                ),
                Bios(
                    "scph5501.bin",
                    "490F666E1AFB15B7362B406ED1CEA246",
                    "PS Original 3.0 NTSC-U/C",
                    SystemID.PSX,
                    "8D8CB7E4",
                ),
                Bios(
                    "scph1001.bin",
                    "924E392ED05558FFDB115408C263DCCF",
                    "PS Original 2.2 NTSC-U/C",
                    SystemID.PSX,
                    "37157331",
                ),
                Bios(
                    "lynxboot.img",
                    "FCD403DB69F54290B51035D82F835E7B",
                    "Lynx Boot Image",
                    SystemID.LYNX,
                    "0D973C9D",
                ),
                Bios(
                    "bios_CD_E.bin",
                    "E66FA1DC5820D254611FDCDBA0662372",
                    "Sega CD E",
                    SystemID.SEGACD,
                    "529AC15A",
                ),
                Bios(
                    "bios_CD_J.bin",
                    "278A9397D192149E84E820AC621A8EDD",
                    "Sega CD J",
                    SystemID.SEGACD,
                    "9D2DA8F2",
                ),
                Bios(
                    "bios_CD_U.bin",
                    "2EFD74E3232FF260E371B99F84024F7F",
                    "Sega CD U",
                    SystemID.SEGACD,
                    "C6D10268",
                ),
                Bios(
                    "bios7.bin",
                    "DF692A80A5B1BC90728BC3DFC76CD948",
                    "Nintendo DS ARM7",
                    SystemID.NDS,
                    "1280F0D5",
                ),
                Bios(
                    "bios9.bin",
                    "A392174EB3E572FED6447E956BDE4B25",
                    "Nintendo DS ARM9",
                    SystemID.NDS,
                    "2AB23573",
                ),
                Bios(
                    "firmware.bin",
                    "E45033D9B0FA6B0DE071292BBA7C9D13",
                    "Nintendo DS Firmware",
                    SystemID.NDS,
                    "945F9DC9",
                    "nds_firmware.bin",
                ),
            )
    }
}
