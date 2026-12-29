package com.ramazan.keepup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class IlServiceTests {

    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "41.0082, 28.9784, 34, Sultanahmet", "40.9900, 29.0290, 34, Kadıköy", "41.0422, 29.0067, 34, Beşiktaş sahili", "40.8740, 29.1290, 34, Büyükada",
            "39.9334, 32.8597, 6, Ankara", "38.4237, 27.1428, 35, İzmir Konak", "36.8841, 30.7056, 7, Antalya", "40.1885, 29.0610, 16, Bursa",
            "40.7654, 29.9408, 41, İzmit", "40.6550, 29.2769, 77, Yalova", "41.0027, 39.7168, 61, Trabzon", "38.5012, 43.3730, 65, Van",
            "37.0344, 27.4305, 48, Bodrum", "36.2021, 36.1600, 31, Antakya", "39.7477, 37.0179, 58, Sivas", "40.8438, 31.1565, 81, Düzce",
            "40.1553, 26.4142, 17, Çanakkale", "37.9144, 40.2306, 21, Diyarbakır", "41.6771, 26.5557, 22, Edirne", "36.7184, 37.1212, 79, Kilis",
            "37.9838, 23.7275, 0, Atina", "42.6977, 23.3219, 0, Sofya", "48.8566, 2.3522, 0, Paris"})
    void noktaninIliBulunur(double enlem, double boylam, int plaka, String yer) {
        assertEquals(plaka, IlService.plakaBul(new double[]{enlem, boylam}), yer);
    }

    @Test
    void illerAlfabetikVeEksiksiz() {
        var iller = new IlService(new KonumGizliligi("")).getIller();
        assertEquals(81, iller.stream().map(IlService.Il::plaka).distinct().count());
        assertEquals("Adana", iller.getFirst().ad());
        assertEquals("Zonguldak", iller.getLast().ad());
        var adlar = iller.stream().map(IlService.Il::ad).toList();
        assertTrue(adlar.indexOf("Isparta") < adlar.indexOf("İstanbul") && adlar.indexOf("Corum") < 0 && adlar.indexOf("Bursa") < adlar.indexOf("Çanakkale"));
    }

    @Test
    void bozukKoordinatHicbirIldeSayilmaz() {
        IlService s = new IlService(new KonumGizliligi(""));
        for (String bozuk : new String[]{null, "", "[]", "bozuk"}) assertFalse(s.ildeMi(bozuk, 34));
    }
}
