package com.ramazan.keepup.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class KonumGizliligiTests {

    private final KonumGizliligi gizlilik = new KonumGizliligi("test-anahtari-test-anahtari-1234");

    private static double[][] oku(String json) {
        return JsonMapper.builder().build().readValue(json, double[][].class);
    }

    @Test
    void basVeSonunEnAz200MetresiHicbirZamanGorunmez() {
        Random r = new Random(7);
        for (int deneme = 0; deneme < 300; deneme++) {
            double[] bas = {36 + r.nextDouble() * 6, 26 + r.nextDouble() * 18};
            StringBuilder sb = new StringBuilder("[[" + bas[0] + "," + bas[1] + "]");
            double[] son = bas;
            for (int i = 0; i < 80; i++) {
                son = new double[]{son[0] + (r.nextDouble() - 0.3) * 0.002, son[1] + (r.nextDouble() - 0.3) * 0.002};
                sb.append(",[").append(son[0]).append(",").append(son[1]).append("]");
            }
            double[][] kalan = oku(gizlilik.kirp(sb.append("]").toString()));
            assertTrue(kalan.length > 2);
            for (double[] n : kalan) {
                assertTrue(KonumGizliligi.metre(n, bas) > 199.5, "başlangıca yakın nokta");
                assertTrue(KonumGizliligi.metre(n, son) > 199.5, "bitişe yakın nokta");
            }
        }
    }

    @Test
    void uzunIkiNoktaliCizgininOrtasiKalir() {
        double[][] kalan = oku(gizlilik.kirp("[[41.0,29.0],[41.1,29.1]]"));
        assertEquals(2, kalan.length);
        double uzunluk = KonumGizliligi.metre(kalan[0], kalan[1]), tam = KonumGizliligi.metre(new double[]{41.0, 29.0}, new double[]{41.1, 29.1});
        assertTrue(uzunluk > tam - 1300 && uzunluk < tam - 400, uzunluk + " / " + tam);
    }

    @Test
    void ortadaEveUgrayanRotadaDaEvGizlenir() {
        // başlangıç noktasından yolun ortasında yeniden geçiyor
        double[][] kalan = oku(gizlilik.kirp("[[41.0,29.0],[41.02,29.0],[41.0,29.0],[41.0,29.03]]"));
        for (double[] n : kalan) assertTrue(KonumGizliligi.metre(n, new double[]{41.0, 29.0}) > 199.5);
    }

    @Test
    void ayniYerdenBaslayanRotalarAyniDaireyleKirpilir() {
        // Daire her rotada değişseydi birkaç rotanın kesişiminden ev bulunabilirdi
        String bir = gizlilik.kirp("[[41.0,29.0],[41.1,29.0]]"), iki = gizlilik.kirp("[[41.0,29.0],[41.1,29.0]]");
        assertEquals(bir, iki);
        assertNotEquals(bir, new KonumGizliligi("baska-anahtar-baska-anahtar-1234").kirp("[[41.0,29.0],[41.1,29.0]]"));
    }

    @Test
    void kisaBozukVeBosRotaHicGosterilmezEkBilgiAtilir() {
        for (String s : new String[]{null, "", "[]", "bozuk", "{}", "[[41,29]]", "[[41.0,29.0],[41.001,29.001]]", "[[41.0],[42.0]]"}) {
            assertEquals("[]", gizlilik.kirp(s), String.valueOf(s));
        }
        for (double[] n : oku(gizlilik.kirp("[[41.0,29.0,120],[41.05,29.0,99],[41.1,29.0,5]]"))) assertEquals(2, n.length);
        assertFalse(List.of(gizlilik.kirp("[[41.0,29.0],[41.1,29.0]]")).contains("41.0,29.0]"));
    }
}
