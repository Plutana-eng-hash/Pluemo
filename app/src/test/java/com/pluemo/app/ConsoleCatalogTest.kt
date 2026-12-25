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
        val mapped = ConsoleCatalog.systems.flatMap { system -> system.extensions.filter { it != "bin" }.map { it to system.id } }
        assertEquals(mapped.size, mapped.map { it.first }.toSet().size)
    }
}