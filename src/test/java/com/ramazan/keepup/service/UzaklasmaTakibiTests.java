package com.ramazan.keepup.service;

import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.service.UzaklasmaTakibi.Kisi;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UzaklasmaTakibiTests {

    /** Kuzeye doğru verilen metre kadar ileride */
    private static Kisi kisi(long id, double metre) {
        return new Kisi(id, 41 + metre / 111_195, 29);
    }

    @Test
    void uzunAmaKopmayanGruptaKimseUzakSayilmaz() {
        assertTrue(UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(1, 0), kisi(2, 350), kisi(3, 700)), 1L, 400).isEmpty());
    }

    @Test
    void gruptanKopaninEnYakinKisiyeUzakligiBulunur() {
        Map<Long, Integer> uzak = UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(1, 0), kisi(2, 100), kisi(3, 1100)), 3L, 400);
        assertEquals(Set.of(3L), uzak.keySet()); // organizatör de olsa kalabalık olan taraf gruptur
        assertEquals(1000, uzak.get(3L), 2);
    }

    @Test
    void esitlikteOrganizatorunYanindakilerGruptur() {
        assertEquals(Set.of(1L), UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(1, 0), kisi(2, 900)), 2L, 400).keySet());
        assertEquals(Set.of(2L), UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(1, 0), kisi(2, 900)), 1L, 400).keySet());
        assertEquals(Set.of(2L), UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(2, 0), kisi(1, 900)), null, 400).keySet());
    }

    @Test
    void tekKisiYaDaBosGruptaUyariOlmaz() {
        assertTrue(UzaklasmaTakibi.gruptanUzaklar(List.of(kisi(1, 0)), 1L, 400).isEmpty());
        assertTrue(UzaklasmaTakibi.gruptanUzaklar(List.of(), 1L, 400).isEmpty());
    }

    @Test
    void kisaAyrilikUyariVermezSurenVerir() throws Exception {
        UzaklasmaTakibi t = new UzaklasmaTakibi(1);
        List<Kisi> uzakta = List.of(kisi(1, 0), kisi(2, 900)), yakin = List.of(kisi(1, 0), kisi(2, 50));
        assertTrue(t.uzaklasanlar(5L, 1L, AktiviteTuru.HIKING, 1L, uzakta).isEmpty());
        Thread.sleep(1100);
        assertEquals(Set.of(2L), t.uzaklasanlar(5L, 1L, AktiviteTuru.HIKING, 1L, uzakta).keySet());
        assertTrue(t.uzaklasanlar(5L, 1L, AktiviteTuru.HIKING, 1L, yakin).isEmpty()); // dönünce hemen kalkar
        assertTrue(t.uzaklasanlar(5L, 1L, AktiviteTuru.HIKING, 1L, uzakta).isEmpty()); // süre baştan sayılır
        assertTrue(t.uzaklasanlar(5L, 1L, AktiviteTuru.CYCLING, 1L, uzakta).isEmpty()); // bisiklette eşik daha geniş
    }
}
