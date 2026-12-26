package com.pluemo.app

data class ConsoleSystem(
    val id: String, val name: String, val manufacturer: String,
    val extensions: Set<String>, val status: SupportStatus, val description: String,
    val coreFileName: String? = null
)
enum class SupportStatus { BUNDLED, PLANNED }

object ConsoleCatalog {
    val systems = listOf(
        ConsoleSystem("nes", "Nintendo Entertainment System", "Nintendo", setOf("nes", "unf"), SupportStatus.BUNDLED, "8-bit cartridge games", "nestopia_libretro_android.so"),
        ConsoleSystem("gb", "Game Boy / Color", "Nintendo", setOf("gb", "gbc", "dmg"), SupportStatus.BUNDLED, "Handheld 8-bit games", "gambatte_libretro_android.so"),
        ConsoleSystem("gba", "Game Boy Advance", "Nintendo", setOf("gba"), SupportStatus.BUNDLED, "32-bit handheld games", "mgba_libretro_android.so"),
        ConsoleSystem("snes", "Super Nintendo", "Nintendo", setOf("sfc", "smc", "swc", "fig"), SupportStatus.BUNDLED, "16-bit cartridge games", "mednafen_supafaust_libretro_android.so"),
        ConsoleSystem("megadrive", "Mega Drive / Genesis", "Sega", setOf("md", "gen", "smd"), SupportStatus.BUNDLED, "16-bit cartridge games", "genesis_plus_gx_libretro_android.so"),
        ConsoleSystem("mastersystem", "Master System", "Sega", setOf("sms", "sg"), SupportStatus.BUNDLED, "8-bit console games", "gearsystem_libretro_android.so"),
        ConsoleSystem("gamegear", "Game Gear", "Sega", setOf("gg"), SupportStatus.BUNDLED, "Portable 8-bit games", "gearsystem_libretro_android.so"),
        ConsoleSystem("pcengine", "PC Engine / TurboGrafx-16", "NEC", setOf("pce"), SupportStatus.BUNDLED, "16-bit-era HuCard games", "mednafen_pce_fast_libretro_android.so"),
        ConsoleSystem("ps1", "PlayStation", "Sony", setOf("cue", "chd", "pbp"), SupportStatus.PLANNED, "Disc images; core integration not yet available"),
        ConsoleSystem("n64", "Nintendo 64", "Nintendo", setOf("n64", "z64", "v64"), SupportStatus.PLANNED, "3D console; core integration not yet available"),
        ConsoleSystem("atari2600", "Atari 2600", "Atari", setOf("a26"), SupportStatus.PLANNED, "8-bit-era cartridge images"),
        ConsoleSystem("atari7800", "Atari 7800", "Atari", setOf("a78"), SupportStatus.PLANNED, "Cartridge images"),
        ConsoleSystem("atarilynx", "Atari Lynx", "Atari", setOf("lnx"), SupportStatus.PLANNED, "Handheld cartridge images"),
        ConsoleSystem("wonderswan", "WonderSwan / Color", "Bandai", setOf("ws", "wsc"), SupportStatus.PLANNED, "Handheld cartridge images"),
        ConsoleSystem("neogeopocket", "Neo Geo Pocket / Color", "SNK", setOf("ngp", "ngc"), SupportStatus.PLANNED, "Handheld cartridge images"),
        ConsoleSystem("coleco", "ColecoVision", "Coleco", setOf("col"), SupportStatus.PLANNED, "Cartridge images"),
        ConsoleSystem("msx", "MSX", "Microsoft / ASCII", setOf("mx1", "mx2"), SupportStatus.PLANNED, "MSX1 and MSX2 software images"),
        ConsoleSystem("virtualboy", "Virtual Boy", "Nintendo", setOf("vb"), SupportStatus.PLANNED, "3D handheld images")
    )
    fun systemForFileName(name: String): ConsoleSystem? {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension.isBlank() || extension == "bin") return null
        return systems.firstOrNull { extension in it.extensions }
    }
    fun supportedExtensions(): Set<String> = systems.flatMap { it.extensions }.toSet() - "bin"
}