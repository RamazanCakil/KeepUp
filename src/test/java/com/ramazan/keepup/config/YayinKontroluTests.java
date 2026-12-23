package com.ramazan.keepup.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class YayinKontroluTests {

    private static MockEnvironment tamAyar() {
        return new MockEnvironment()
                .withProperty("keepup.auth.secret", "a".repeat(32))
                .withProperty("keepup.site-url", "https://k.com")
                .withProperty("spring.datasource.password", "b".repeat(12))
                .withProperty("keepup.satici.unvan", "Ad").withProperty("keepup.satici.adres", "Adres")
                .withProperty("keepup.satici.eposta", "a@b.com").withProperty("keepup.satici.sunucu", "Firma, Türkiye")
                .withProperty("keepup.satici.eposta-firmasi", "Firma, Türkiye").withProperty("keepup.posta.sunucu", "smtp.k.com")
                .withProperty("keepup.posta.kullanici", "bilgi@k.com").withProperty("keepup.posta.sifre", "x")
                .withProperty("keepup.yasal.metinler-onayli", "true");
    }

    @Test
    void satisKapaliykenTemelAyarlarYeter() {
        assertEquals(List.of(), YayinKontrolu.sorunlar(tamAyar()));
    }

    @Test
    void satisAcikkenTestAdresiVeEksikSaticiBilgisiYakalanir() {
        MockEnvironment o = tamAyar().withProperty("keepup.iyzico.api-key", "x").withProperty("keepup.iyzico.secret-key", "y")
                .withProperty("keepup.iyzico.base-url", "https://sandbox-api.iyzipay.com");
        assertEquals(4, YayinKontrolu.sorunlar(o).size()); // test adresi, telefon, kep, vergi no
        o.withProperty("keepup.iyzico.base-url", "https://api.iyzipay.com").withProperty("keepup.satici.telefon", "0532")
                .withProperty("keepup.satici.kep", "k").withProperty("keepup.satici.vergi-no", "1");
        assertEquals(List.of(), YayinKontrolu.sorunlar(o));
    }

    @Test
    void bosAyarlarlaAcilmaz() {
        assertEquals(12, YayinKontrolu.sorunlar(new MockEnvironment()).size());
    }
}
