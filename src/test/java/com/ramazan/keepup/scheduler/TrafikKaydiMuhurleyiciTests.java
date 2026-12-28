package com.ramazan.keepup.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrafikKaydiMuhurleyiciTests {

    @TempDir Path klasor;

    @Test
    void bitenGunlerBirKezMuhurlenirBugunkuDosyayaDokunulmaz() throws Exception {
        Files.writeString(klasor.resolve("trafik.2026-12-26.log"), "a");
        Files.writeString(klasor.resolve("trafik.2026-12-27.log"), "b");
        Files.writeString(klasor.resolve("trafik.2026-12-28.log"), "c");
        var m = new TrafikKaydiMuhurleyici(klasor.toString());
        m.muhurle(LocalDate.of(2026, 12, 28));
        m.muhurle(LocalDate.of(2026, 12, 28));
        List<String> satirlar = Files.readAllLines(klasor.resolve("ozetler.txt"));
        assertEquals(2, satirlar.size());
        assertTrue(satirlar.get(0).startsWith("2026-12-26 ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb "));
        m.muhurle(LocalDate.of(2026, 12, 29));
        satirlar = Files.readAllLines(klasor.resolve("ozetler.txt"));
        assertEquals(3, satirlar.size());
        assertEquals(3, satirlar.stream().map(s -> s.split(" ")[2]).distinct().count());
    }
}
