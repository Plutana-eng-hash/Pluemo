package com.pluemo.app

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/** Installs a core compiled from upstream Libretro source into Pluemo's private storage. */
object EmbeddedCoreInstaller {
    private const val TAG = "PluemoCore"

    fun ensureInstalled(context: Context, coreFileName: String): File {
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it == "arm64-v8a" }
            ?: throw IllegalStateException("This build currently includes arm64-v8a emulator cores only.")
        require(coreFileName.matches(Regex("[A-Za-z0-9_]+\\.so"))) { "Invalid emulator core name." }
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        val targetDir = File(context.filesDir, "emulator/cores/$abi/$version").apply { mkdirs() }
        val target = File(targetDir, coreFileName)
        if (target.isFile && target.length() > 4096L) return target
        val temporary = File(targetDir, "$coreFileName.tmp")
        try {
            context.assets.open("cores/$abi/$coreFileName").use { input ->
                FileOutputStream(temporary).use { output -> input.copyTo(output) }
            }
            require(temporary.length() > 4096L) { "Bundled core is missing or incomplete: $coreFileName" }
            val magic = ByteArray(4)
            val magicBytesRead = temporary.inputStream().use { it.read(magic) }
            require(magicBytesRead == 4 && magic[0] == 0x7f.toByte() && magic[1] == 'E'.code.toByte() &&
                magic[2] == 'L'.code.toByte() && magic[3] == 'F'.code.toByte()) {
                "Bundled core is not a valid Android ELF library: $coreFileName"
            }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) { "Could not install emulator core: $coreFileName" }
            Log.i(TAG, "Installed $coreFileName (${target.length()} bytes)")
            return target
        } catch (error: Exception) {
            temporary.delete()
            Log.e(TAG, "Core installation failed for $coreFileName", error)
            throw IllegalStateException("Could not prepare built-in emulator ($coreFileName): ${error.message}", error)
        }
    }

    fun saveDirectory(context: Context): File = File(context.filesDir, "emulator/saves").apply { mkdirs() }
    fun systemDirectory(context: Context): File = File(context.filesDir, "emulator/system").apply { mkdirs() }
}
