package com.pluemo.app

data class ConsoleSystem(
    val id: String, val name: String, val manufacturer: String,
    val extensions: Set<String>, val status: SupportStatus, val description: String
)
enum class SupportStatus { LIBRARY_ONLY, PLANNED }

object ConsoleCatalog {
    val systems = listOf(
        ConsoleSystem("nes", "Nintendo Entertainment System", "Nintendo", setOf("nes", "unf"), SupportStatus.LIBRARY_ONLY, "8-bit cartridge games"),
        ConsoleSystem("gb", "Game Boy / Color", "Nintendo", setOf("gb", "gbc"), SupportStatus.LIBRARY_ONLY, "Handheld 8-bit games"),
        ConsoleSystem("gba", "Game Boy Advance", "Nintendo", setOf("gba"), SupportStatus.LIBRARY_ONLY, "32-bit handheld games"),
        ConsoleSystem("snes", "Super Nintendo", "Nintendo", setOf("sfc", "smc"), SupportStatus.LIBRARY_ONLY, "16-bit cartridge games"),
        ConsoleSystem("megadrive", "Mega Drive / Genesis", "Sega", setOf("md", "gen", "bin"), SupportStatus.LIBRARY_ONLY, "16-bit cartridge games"),
        ConsoleSystem("mastersystem", "Master System", "Sega", setOf("sms"), SupportStatus.LIBRARY_ONLY, "8-bit console games"),
        ConsoleSystem("gamegear", "Game Gear", "Sega", setOf("gg"), SupportStatus.LIBRARY_ONLY, "Portable 8-bit games"),
        ConsoleSystem("pcengine", "PC Engine", "NEC", setOf("pce"), SupportStatus.LIBRARY_ONLY, "16-bit-era HuCard games"),
        ConsoleSystem("ps1", "PlayStation", "Sony", setOf("cue", "chd", "pbp", "iso"), SupportStatus.PLANNED, "Disc images; core integration not yet available"),
        ConsoleSystem("n64", "Nintendo 64", "Nintendo", setOf("n64", "z64", "v64"), SupportStatus.PLANNED, "3D console; core integration not yet available")
    )
    fun systemForFileName(name: String): ConsoleSystem? {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension.isBlank()) return null
        return systems.firstOrNull { extension in it.extensions }
    }
    fun supportedExtensions(): Set<String> = systems.flatMap { it.extensions }.toSet()
}
