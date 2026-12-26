package com.pluemo.app

import org.junit.Assert.*
import org.junit.Test

class ConsoleCatalogTest {
    @Test fun recognizesKnownExtensions() {
        assertEquals("nes", ConsoleCatalog.systemForFileName("mario.nes")?.id)
        assertEquals("gb", ConsoleCatalog.systemForFileName("Zelda.GBC")?.id)
        assertEquals("gba", ConsoleCatalog.systemForFileName("advance.gba")?.id)
        assertEquals("ps1", ConsoleCatalog.systemForFileName("disc.chd")?.id)
        assertEquals("atari7800", ConsoleCatalog.systemForFileName("homebrew.a78")?.id)
        assertEquals("wonderswan", ConsoleCatalog.systemForFileName("game.wsc")?.id)
    }

    @Test fun rejectsUnknownOrAmbiguousExtensions() {
        assertNull(ConsoleCatalog.systemForFileName("readme.txt"))
        assertNull(ConsoleCatalog.systemForFileName("no-extension"))
        assertNull(ConsoleCatalog.systemForFileName("unknown.bin"))
        assertNull(ConsoleCatalog.systemForFileName("disc.iso"))
    }

    @Test fun plannedSystemsAreNotPlayable() {
        assertEquals(SupportStatus.PLANNED, ConsoleCatalog.systems.first { it.id == "ps1" }.status)
        assertTrue(ConsoleCatalog.systems.any { it.id == "n64" && it.status == SupportStatus.PLANNED })
    }

    @Test fun extensionsAreUniqueExceptExplicitlyAmbiguousBin() {
        val mapped = ConsoleCatalog.systems.flatMap { system ->
            system.extensions.filter { it != "bin" }.map { it to system.id }
        }
        assertEquals(mapped.size, mapped.map { it.first }.toSet().size)
    }

    @Test fun configuredBuiltInCoresExistForInitialPlayerSystems() {
        val expected = mapOf(
            "nes" to "nestopia_libretro_android.so",
            "gb" to "gambatte_libretro_android.so",
            "gba" to "mgba_libretro_android.so",
            "snes" to "mednafen_supafaust_libretro_android.so",
            "megadrive" to "genesis_plus_gx_libretro_android.so",
            "mastersystem" to "gearsystem_libretro_android.so",
            "gamegear" to "gearsystem_libretro_android.so",
            "pcengine" to "mednafen_pce_fast_libretro_android.so"
        )
        expected.forEach { (id, core) ->
            assertEquals(core, ConsoleCatalog.systems.first { it.id == id }.coreFileName)
        }
    }
}
