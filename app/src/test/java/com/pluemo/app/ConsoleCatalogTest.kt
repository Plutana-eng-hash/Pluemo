package com.pluemo.app
import org.junit.Assert.*
import org.junit.Test
class ConsoleCatalogTest {
    @Test fun recognizesKnownExtensions() {
        assertEquals("nes", ConsoleCatalog.systemForFileName("mario.nes")?.id)
        assertEquals("gb", ConsoleCatalog.systemForFileName("Zelda.GBC")?.id)
        assertEquals("gba", ConsoleCatalog.systemForFileName("advance.gba")?.id)
    }
    @Test fun rejectsUnknownOrMissingExtensions() {
        assertNull(ConsoleCatalog.systemForFileName("readme.txt"))
        assertNull(ConsoleCatalog.systemForFileName("no-extension"))
        assertNull(ConsoleCatalog.systemForFileName("unknown.bin"))
        assertNull(ConsoleCatalog.systemForFileName("disc.iso"))
    }
    @Test fun plannedSystemsAreNotPlayable() {
        assertEquals(SupportStatus.PLANNED, ConsoleCatalog.systems.first { it.id == "ps1" }.status)
    }
}
