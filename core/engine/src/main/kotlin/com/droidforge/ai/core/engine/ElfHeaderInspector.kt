package com.droidforge.ai.core.engine

import java.io.File
import java.io.RandomAccessFile

data class ElfInspectionResult(
    val isValidElf64: Boolean,
    val machine: String,
    val interpreter: String?,
    val isAndroidBionic: Boolean,
    val isGlibcDesktopBinary: Boolean
)

object ElfHeaderInspector {

    private const val EM_AARCH64 = 183
    private const val PT_INTERP = 3

    fun inspect(file: File): ElfInspectionResult {
        if (!file.exists() || !file.isFile || file.length() < 64) {
            return ElfInspectionResult(false, "invalid", null, false, false)
        }
        return RandomAccessFile(file, "r").use { raf ->
            val ehdr = ByteArray(64)
            raf.readFully(ehdr)
            if (ehdr[0] != 0x7F.toByte() || ehdr[1] != 'E'.code.toByte() ||
                ehdr[2] != 'L'.code.toByte() || ehdr[3] != 'F'.code.toByte()
            ) {
                return@use ElfInspectionResult(false, "not-elf", null, false, false)
            }
            val elfClass = ehdr[4].toInt() and 0xFF
            if (elfClass != 2) {
                return@use ElfInspectionResult(false, "elf32", null, false, false)
            }

            val machineInt = ((ehdr[19].toInt() and 0xFF) shl 8) or (ehdr[18].toInt() and 0xFF)
            val machine = when (machineInt) {
                EM_AARCH64 -> "aarch64"
                62 -> "x86_64"
                else -> "machine-$machineInt"
            }

            val ePhoff = readLeLong(ehdr, 32)
            val ePhentsize = ((ehdr[55].toInt() and 0xFF) shl 8) or (ehdr[54].toInt() and 0xFF)
            val ePhnum = ((ehdr[57].toInt() and 0xFF) shl 8) or (ehdr[56].toInt() and 0xFF)

            var interp: String? = null
            if (ePhoff > 0 && ePhentsize >= 56 && ePhnum in 1..64) {
                val phdr = ByteArray(56)
                for (i in 0 until ePhnum) {
                    val pos = ePhoff + i * ePhentsize.toLong()
                    if (pos + 56 > file.length()) break
                    raf.seek(pos)
                    raf.readFully(phdr)
                    val pType = readLeInt(phdr, 0)
                    if (pType == PT_INTERP) {
                        val pOffset = readLeLong(phdr, 8)
                        val pFilesz = readLeLong(phdr, 32).toInt().coerceIn(0, 256)
                        if (pOffset > 0 && pOffset + pFilesz <= file.length()) {
                            val strBuf = ByteArray(pFilesz)
                            raf.seek(pOffset)
                            raf.readFully(strBuf)
                            interp = String(strBuf, Charsets.US_ASCII).trimEnd('\u0000')
                        }
                        break
                    }
                }
            }

            val isBionic = interp?.contains("linker64") == true || interp == "/system/bin/linker64"
            val isGlibc = interp?.contains("ld-linux") == true || interp?.contains("ld-musl") == true
            ElfInspectionResult(true, machine, interp, isBionic, isGlibc)
        }
    }

    private fun readLeInt(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
    }

    private fun readLeLong(b: ByteArray, off: Int): Long {
        var res = 0L
        for (i in 0 until 8) res = res or ((b[off + i].toLong() and 0xFFL) shl (8 * i))
        return res
    }
}
