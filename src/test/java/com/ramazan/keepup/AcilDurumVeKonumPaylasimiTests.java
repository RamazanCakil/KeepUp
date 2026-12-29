package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Canlı takipte acil durum uyarısı, yakınla konum paylaşma ve gruptan uzaklaşma */
@SpringBootTest
@TestPropertySource(properties = {"keepup.upload-dir=target/test-uploads", "keepup.uzaklasma.bekleme-saniye=0"})
class AcilDurumVeKonumPaylasimiTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired AcilDurumRepository acilDurumlar;
    @Autowired AcilDurumGorenRepository gorenler;
    @Autowired KonumPaylasimiRepository paylasimlar;
    @Autowired AcilNoktaRepository noktalar;
    @Autowired AcilKisiRepository acilKisiler;
    @Autowired GuvenlikService guvenlik;
    @Autowired BildirimService bildirimServisi;
    @Autowired EngellemeService engelleme;
    @Autowired HesapSilmeService hesapSilme;
    @Autowired PasswordEncoder kodlayici;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    // ---------------- Acil durum ----------------

    @Test
    void uyariGrubaKonumuylaGorunurGorenBilinir_kapanincaKonumSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        durum(e, ben).andExpect(jsonPath("$.uyariGorebilecekler").value(1));
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}").andExpect(status().isOk()).andExpect(jsonPath("$.acilDurumlar[0].benMi").value(true));

        String govde = durum(e, dost).andExpect(jsonPath("$.acilDurumlar", hasSize(1))).andExpect(jsonPath("$.acilDurumlar[0].lat").value(41.5))
                .andExpect(jsonPath("$.acilDurumlar[0].gordumMu").value(false)).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(govde, "$.acilDurumlar[0].id");
        istek(get("/api/notifications/count"), dost).andExpect(jsonPath("$.acilDurumlar[0].etkinlikId").value(e.getId()));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$[0].tur").value("ACIL")).andExpect(jsonPath("$[0].link").value("/events/" + e.getId() + "/emergencies"));

        for (int i = 0; i < 2; i++) istek(post(yol(e) + "/emergency/" + id + "/seen"), dost).andExpect(status().isOk());
        durum(e, ben).andExpect(jsonPath("$.acilDurumlar[0].gorenler", contains(dost.getAdSoyad())));

        istek(delete(yol(e) + "/emergency"), ben).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        assertTrue(acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).isEmpty());
        istek(get("/api/notifications/count"), dost).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$[0].tur").value("ACIL_BITTI"));
        istek(post(yol(e) + "/emergency/" + id + "/seen"), dost).andExpect(status().isNotFound());
    }

    @Test
    void konumsuzUyariDaGider_ikinciIstekAyniUyariyiGunceller() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        acil(e, ben, "{}").andExpect(status().isOk());
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar[0].lat").value(nullValue()));
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}").andExpect(status().isOk());
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar", hasSize(1))).andExpect(jsonPath("$.acilDurumlar[0].lat").value(41.5))
                .andExpect(jsonPath("$.acilDurumlar[0].ilkLat").value(41.5));
        acil(e, ben, "{\"lat\":41.6,\"lng\":29.6}").andExpect(status().isOk());
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar[0].lat").value(41.6)).andExpect(jsonPath("$.acilDurumlar[0].ilkLat").value(41.5));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$", hasSize(1)));
        acil(e, ben, "{\"lat\":999,\"lng\":29.5}").andExpect(status().isBadRequest());
    }

    @Test
    void uyariCanliTakiptekiKonumuKullanirVeIzler() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        konum(e, ben, 41.10);
        acil(e, ben, "{}");
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar[0].lat").value(41.10));
        AcilDurum a = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow();
        a.setKonumZamani(LocalDateTime.now().minusMinutes(1));
        acilDurumlar.save(a);
        konum(e, ben, 41.11);
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar[0].lat").value(41.11))
                .andExpect(jsonPath("$.acilDurumlar[0].ilkLat").value(41.10)); // ilk nokta yerinde kalır
    }

    @Test
    void konumsuzUyarininIlkNoktasiCanliTakiptenGelir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        acil(e, ben, "{}");
        konum(e, ben, 41.12);
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar[0].ilkLat").value(41.12)).andExpect(jsonPath("$.acilDurumlar[0].ilkLng").value(29.0));
    }

    @Test
    void engellenenVeYabanciUyariyiGormez() throws Exception {
        Kullanici ben = kullanici(), engelli = kullanici(), dost = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben, engelli);
        engelleme.engelle(ben, engelli.getId());
        durum(e, ben).andExpect(jsonPath("$.uyariGorebilecekler").value(1));
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}");
        durum(e, engelli).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        istek(get("/api/notifications/count"), engelli).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), engelli).andExpect(jsonPath("$", hasSize(0)));
        Long id = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow().getId();
        istek(post(yol(e) + "/emergency/" + id + "/seen"), engelli).andExpect(status().isNotFound());

        istek(get(yol(e) + "/safety"), yabanci).andExpect(status().isForbidden());
        acil(e, yabanci, "{}").andExpect(status().isForbidden());
        istek(post(yol(e) + "/location-share"), yabanci).andExpect(status().isForbidden());
        mvc.perform(get(yol(e) + "/safety")).andExpect(status().isUnauthorized());
        mvc.perform(post(yol(e) + "/emergency")).andExpect(status().isUnauthorized());
    }

    @Test
    void uyariYalnizcaEtkinlikSurerkenAcilir_eskisi24SaatteKaybolur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        acil(etkinlik(EtkinlikDurumu.PLANNED, dost, ben), ben, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.mesaj", containsString("112")));
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        acil(e, ben, "{}").andExpect(status().isOk());
        AcilDurum a = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow();
        a.setZaman(LocalDateTime.now().minusHours(25));
        acilDurumlar.save(a);
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        acil(e, ben, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.acilDurumlar", hasSize(1))); // yenisi açılabilir
        a = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow();
        a.setZaman(LocalDateTime.now().minusHours(25));
        acilDurumlar.save(a);
        guvenlik.bitenleriSil();
        assertTrue(acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).isEmpty());
    }

    @Test
    void kapatilmayanUyariyiUyeKendiEkranindanKaldirir_digerlerindeDurur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), diger = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben, diger);
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}");
        Long id = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow().getId();
        istek(post(yol(e) + "/emergency/" + id + "/dismiss"), dost).andExpect(status().isOk()).andExpect(jsonPath("$.acilDurumlar[0].gizledimMi").value(true));
        istek(get("/api/notifications/count"), dost).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        istek(get("/api/notifications/count"), diger).andExpect(jsonPath("$.acilDurumlar", hasSize(1)));
        durum(e, diger).andExpect(jsonPath("$.acilDurumlar[0].gizledimMi").value(false));
        durum(e, ben).andExpect(jsonPath("$.acilDurumlar[0].gorenler", contains(dost.getAdSoyad())));
        istek(post(yol(e) + "/emergency/" + id + "/seen"), dost); // sonradan "Gördüm" demek geri getirmez
        istek(get("/api/notifications/count"), dost).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        gecmis(e, dost).andExpect(jsonPath("$.kayitlar[0].guncel.lat").value(41.5)); // bildirimden açınca canlı konum durur
    }

    @Test
    void basilanYerUyariKapaninca_veAktiviteBitinceDeGorunur_canliKonumGorunmez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        acil(e, ben, "{}");
        gecmis(e, dost).andExpect(jsonPath("$.kayitlar[0].lat").value(nullValue()));
        konum(e, ben, 41.10);
        acil(e, ben, "{\"lat\":41.2,\"lng\":29.2}");
        gecmis(e, dost).andExpect(jsonPath("$.kayitlar", hasSize(1))).andExpect(jsonPath("$.kayitlar[0].lat").value(41.10))
                .andExpect(jsonPath("$.kayitlar[0].guncel.lat").value(41.2)).andExpect(jsonPath("$.silinebilir").value(false));
        int id = JsonPath.read(gecmis(e, dost).andReturn().getResponse().getContentAsString(), "$.kayitlar[0].id");
        istek(delete(yol(e) + "/emergencies/" + id), dost).andExpect(status().isBadRequest());

        istek(delete(yol(e) + "/emergency"), ben);
        acil(e, ben, "{\"lat\":41.3,\"lng\":29.3}"); // ikinci uyarı ayrı kayıttır
        istek(delete(yol(e) + "/emergency"), ben);
        kapat(e);
        gecmis(e, dost).andExpect(jsonPath("$.silinebilir").value(true)).andExpect(jsonPath("$.kayitlar[*].lat", contains(41.3, 41.10)))
                .andExpect(jsonPath("$.kayitlar[0].guncel").value(nullValue()));
        istek(get(yol(e) + "/emergencies"), yabanci).andExpect(status().isForbidden());
        istek(get("/events/" + e.getId() + "/emergencies"), dost).andExpect(status().isOk()).andExpect(view().name("acil-durumlar"));
        istek(get("/events/" + e.getId() + "/emergencies"), yabanci).andExpect(status().is3xxRedirection());
    }

    @Test
    void kaydiBaskasiSilerseYalnizOndan_verenSilerseHerkestenSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), diger = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben, diger);
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}");
        kapat(e);
        int id = JsonPath.read(gecmis(e, dost).andReturn().getResponse().getContentAsString(), "$.kayitlar[0].id");
        bildirimServisi.kuyruguBekle();
        istek(delete(yol(e) + "/emergencies/" + id), dost).andExpect(status().isOk()).andExpect(jsonPath("$.kayitlar", hasSize(0)));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$[?(@.tur=='ACIL')]", hasSize(0)));
        istek(get("/api/notifications/count"), dost).andExpect(jsonPath("$.acilDurumlar", hasSize(0)));
        istek(get("/api/notifications"), diger).andExpect(jsonPath("$[?(@.tur=='ACIL')]", hasSize(1)));
        istek(delete(yol(e) + "/emergencies/" + id), dost).andExpect(status().isNotFound());

        istek(delete(yol(e) + "/emergencies/" + id), ben).andExpect(status().isBadRequest()); // uyarı hâlâ açık
        istek(delete(yol(e) + "/emergency"), ben).andExpect(status().isOk());
        bildirimServisi.kuyruguBekle();
        istek(delete(yol(e) + "/emergencies/" + id), ben).andExpect(status().isOk());
        bildirimServisi.kuyruguBekle();
        gecmis(e, diger).andExpect(jsonPath("$.kayitlar", hasSize(0)));
        istek(get("/api/notifications"), diger).andExpect(jsonPath("$[?(@.tur=='ACIL' || @.tur=='ACIL_BITTI')]", hasSize(0)));
        assertTrue(noktalar.findById((long) id).isEmpty());
    }

    @Test
    void engellenenVeAyrilaninKaydiGorunmez_eskisi90GundeSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), engelli = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben, engelli);
        engelleme.engelle(ben, engelli.getId());
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}");
        gecmis(e, engelli).andExpect(jsonPath("$.kayitlar", hasSize(0)));
        AcilNokta n = noktalar.gorunenler(e.getId(), dost.getId()).getFirst();
        n.setZaman(LocalDateTime.now().minusHours(25));
        noktalar.save(n);
        guvenlik.bitenleriSil();
        assertNotNull(noktalar.findById(n.getId()).orElseThrow().getKapanmaZamani()); // 24 saatte uyarı biter, basılan yer durur
        n.setZaman(LocalDateTime.now().minusDays(91));
        noktalar.save(n);
        gecmis(e, dost).andExpect(jsonPath("$.kayitlar", hasSize(0)));
        guvenlik.bitenleriSil();
        assertTrue(noktalar.findById(n.getId()).isEmpty());

        acil(e, dost, "{\"lat\":41.6,\"lng\":29.6}");
        ayril(e, dost);
        gecmis(e, ben).andExpect(jsonPath("$.kayitlar", hasSize(0)));
    }

    // ---------------- Acil durum numaraları ----------------

    @Test
    void numaralarKaydedilirYalnizSahibineGorunur_hesaplaSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        kisiler(ben, "[{\"ad\":\" Anne \",\"telefon\":\"0532 123 45 67\"},{\"ad\":\"Kardeş\",\"telefon\":\"+49 151 23456789\"}]").andExpect(status().isOk());
        istek(get("/api/users/me/emergency-contacts"), ben).andExpect(jsonPath("$[0].ad").value("Anne"))
                .andExpect(jsonPath("$[*].telefon", contains("+905321234567", "+4915123456789")));
        istek(get("/api/users/me/emergency-contacts"), dost).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/users/me/emergency-contacts")).andExpect(status().isUnauthorized());
        for (String kotu : List.of("[{\"ad\":\"\",\"telefon\":\"05321234567\"}]", "[{\"ad\":\"A\",\"telefon\":\"112\"}]", "[{\"ad\":\"A\",\"telefon\":null}]", "[null]",
                "[{\"ad\":\"A\",\"telefon\":\"05321234567\"},{\"ad\":\"B\",\"telefon\":\"+90 532 123 45 67\"}]")) {
            kisiler(ben, kotu).andExpect(status().isBadRequest());
        }
        assertEquals(2, acilKisiler.findByKullaniciIdOrderById(ben.getId()).size()); // hatalı istek kayıtlıları bozmaz
        hesapSilme.sil(ben.getId(), "Sifre123!");
        assertTrue(acilKisiler.findByKullaniciIdOrderById(ben.getId()).isEmpty());
    }

    // ---------------- Yakınla paylaşma ----------------

    @Test
    void uyariVerinceBaglantiKendiligindenAcilir_aktiviteBitseDeUyariKapananaKadarSurer() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String yol = JsonPath.read(acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}").andReturn().getResponse().getContentAsString(), "$.paylasimYolu");
        String anahtar = yol.substring(7);
        izle(anahtar).andExpect(jsonPath("$.acil").value(true)).andExpect(jsonPath("$.lat").value(41.5));
        bitir(e, ben);
        acil(e, ben, "{\"lat\":41.6,\"lng\":29.6}");
        izle(anahtar).andExpect(jsonPath("$.lat").value(41.6));
        istek(delete(yol(e) + "/emergency"), ben).andExpect(status().isOk());
        izle(anahtar).andExpect(status().isNotFound());

        acil(e, dost, "{}");
        istek(delete(yol(e) + "/location-share"), dost).andExpect(status().isOk());
        acil(e, dost, "{\"lat\":41.7,\"lng\":29.7}"); // konum yenilemek, durdurulan paylaşımı yeniden açmaz
        durum(e, dost).andExpect(jsonPath("$.paylasimYolu").value(nullValue()));
    }

    @Test
    void baglantiGirissizYalnizcaKisininKonumunuGosterir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String anahtar = paylas(e, ben);
        assertEquals(anahtar, paylas(e, ben)); // ikinci basış aynı bağlantıyı verir
        izle(anahtar).andExpect(status().isOk()).andExpect(jsonPath("$.lat").value(nullValue()));
        konum(e, dost, 41.9);
        konum(e, ben, 41.1);
        izle(anahtar).andExpect(jsonPath("$.lat").value(41.1)).andExpect(jsonPath("$.mesafeKm").value(1.5)).andExpect(jsonPath("$.acil").value(false))
                .andExpect(jsonPath("$.ad").value(ben.getAdSoyad().split(" ")[0]))
                .andExpect(content().string(not(containsString("Soyad")))).andExpect(content().string(not(containsString("Pazar turu"))));
        acil(e, ben, "{}");
        izle(anahtar).andExpect(jsonPath("$.acil").value(true));
        durum(e, ben).andExpect(jsonPath("$.paylasimYolu").value("/konum#" + anahtar));
        durum(e, dost).andExpect(jsonPath("$.paylasimYolu").value(nullValue()));
        izle("yanlis").andExpect(status().isNotFound());
        mvc.perform(get("/konum")).andExpect(status().isOk());
    }

    @Test
    void durdurunca_bitirince_ayrilincaBaglantiOlur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String ilk = paylas(e, ben);
        istek(delete(yol(e) + "/location-share"), ben).andExpect(status().isOk());
        izle(ilk).andExpect(status().isNotFound());

        String ikinci = paylas(e, ben);
        assertNotEquals(ilk, ikinci);
        bitir(e, ben);
        izle(ikinci).andExpect(status().isNotFound());
        istek(post(yol(e) + "/location-share"), ben).andExpect(status().isBadRequest());

        String dostun = paylas(e, dost);
        acil(e, dost, "{}");
        ayril(e, dost).andExpect(status().isOk());
        izle(dostun).andExpect(status().isNotFound());
        assertTrue(acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), dost.getId()).isEmpty());
    }

    @Test
    void etkinlikKapaninca_baglantiYalnizcaAcikUyariVarsaSurer() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String benim = paylas(e, ben), onun = paylas(e, dost);
        acil(e, ben, "{\"lat\":41.5,\"lng\":29.5}");
        kapat(e);
        izle(onun).andExpect(status().isNotFound());
        izle(benim).andExpect(jsonPath("$.lat").value(41.5));
        guvenlik.bitenleriSil();
        assertEquals(1, paylasimlar.findAll().stream().filter(p -> List.of(benim, onun).contains(p.getAnahtar())).count());
        istek(delete(yol(e) + "/emergency"), ben).andExpect(status().isOk());
        izle(benim).andExpect(status().isNotFound());
    }

    @Test
    void hesapVeEtkinlikSilininceKayitlarDaSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String anahtar = paylas(e, ben);
        acil(e, ben, "{}");
        acil(e, dost, "{}");
        Long dostunki = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), dost.getId()).orElseThrow().getId();
        Long benimki = acilDurumlar.findByEtkinlikIdAndKullaniciId(e.getId(), ben.getId()).orElseThrow().getId();
        istek(post(yol(e) + "/emergency/" + dostunki + "/seen"), ben).andExpect(status().isOk());
        istek(post(yol(e) + "/emergency/" + benimki + "/seen"), dost).andExpect(status().isOk());
        hesapSilme.sil(ben.getId(), "Sifre123!");
        izle(anahtar).andExpect(status().isNotFound());
        durum(e, dost).andExpect(jsonPath("$.acilDurumlar", hasSize(1))).andExpect(jsonPath("$.acilDurumlar[0].gorenler", hasSize(0)));
        assertTrue(gorenler.findByAcilDurumIdAndKullaniciId(benimki, dost.getId()).isEmpty());

        ayril(e, dost).andExpect(jsonPath("$.etkinlikSilindi").value(true)); // son kişi: etkinlik silinir
    }

    // ---------------- Gruptan uzaklaşma ----------------

    @Test
    void uzaklasanKendisineVeGrubaBildirilir_engelliyeGosterilmez() throws Exception {
        Kullanici organizator = kullanici(), dost = kullanici(), uzak = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, organizator, dost, uzak);
        konum(e, organizator, 41.100);
        konum(e, dost, 41.101);
        konum(e, uzak, 41.150); // bisiklette 1,5 km'den fazla
        durum(e, uzak).andExpect(jsonPath("$.uzaklasanlar[0].benMi").value(true)).andExpect(jsonPath("$.uzaklasanlar[0].mesafeM", greaterThan(5000)));
        durum(e, dost).andExpect(jsonPath("$.uzaklasanlar", hasSize(1))).andExpect(jsonPath("$.uzaklasanlar[0].kullaniciId").value(uzak.getId()));
        engelleme.engelle(uzak, dost.getId());
        durum(e, dost).andExpect(jsonPath("$.uzaklasanlar", hasSize(0)));
        konum(e, uzak, 41.102);
        durum(e, uzak).andExpect(jsonPath("$.uzaklasanlar", hasSize(0)));
    }

    private Kullanici kullanici() {
        String ad = "g" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Uye" + ad.substring(0, 5) + " Soyad").email(ad + "@test.com").sifre(kodlayici.encode("Sifre123!")).build());
    }

    /** İlk kişi organizatördür */
    private GrupEtkinligi etkinlik(EtkinlikDurumu durum, Kullanici... uyeler) {
        Rota rota = rotalar.save(Rota.builder().kullanici(uyeler[0]).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
        boolean planli = durum == EtkinlikDurumu.PLANNED;
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(uyeler[0]).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(planli ? 1 : 0)).etkinlikSaati(planli ? LocalTime.NOON : LocalTime.MIDNIGHT)
                .durum(durum).baslamaZamani(planli ? null : LocalDateTime.now())
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private Aktivite aktivite(GrupEtkinligi e, Kullanici k) {
        return aktiviteler.save(Aktivite.builder().kullanici(k).grupEtkinligi(e).baslik("Bitti").aktiviteTuru(AktiviteTuru.CYCLING).build());
    }

    /** Etkinlik süresi dolup kapanmış gibi */
    private void kapat(GrupEtkinligi e) throws Exception {
        GrupEtkinligi g = oku(e);
        g.setBaslamaZamani(LocalDateTime.now().minusHours(13));
        etkinlikler.save(g);
        Kullanici uye = kullanicilar.findById(g.getKatilimcilar().getFirst().getKullaniciId()).orElseThrow();
        istek(get(yol(e) + "/status"), uye).andExpect(jsonPath("$.durum").value("COMPLETED"));
    }

    private void bitir(GrupEtkinligi e, Kullanici k) throws Exception {
        istek(post("/api/activities/finish").contentType(MediaType.APPLICATION_JSON).content("{\"etkinlikId\":" + e.getId() + "}"), k).andExpect(status().isOk());
    }

    private ResultActions gecmis(GrupEtkinligi e, Kullanici k) throws Exception {
        return istek(get(yol(e) + "/emergencies"), k).andExpect(status().isOk());
    }

    private ResultActions kisiler(Kullanici k, String govde) throws Exception {
        return istek(put("/api/users/me/emergency-contacts").contentType(MediaType.APPLICATION_JSON).content(govde), k);
    }

    private GrupEtkinligi oku(GrupEtkinligi e) {
        return etkinlikler.findById(e.getId()).orElseThrow();
    }

    private ResultActions konum(GrupEtkinligi e, Kullanici k, double lat) throws Exception {
        return istek(post(yol(e) + "/live-locations").contentType(MediaType.APPLICATION_JSON).content("{\"lat\":" + lat + ",\"lng\":29.0,\"mesafeKm\":1.5}"), k)
                .andExpect(status().isOk());
    }

    private ResultActions acil(GrupEtkinligi e, Kullanici k, String govde) throws Exception {
        return istek(post(yol(e) + "/emergency").contentType(MediaType.APPLICATION_JSON).content(govde), k);
    }

    private ResultActions durum(GrupEtkinligi e, Kullanici k) throws Exception {
        return istek(get(yol(e) + "/safety"), k).andExpect(status().isOk());
    }

    /** Paylaşımı açar, bağlantının anahtarını döndürür */
    private String paylas(GrupEtkinligi e, Kullanici k) throws Exception {
        String yol = JsonPath.read(istek(post(yol(e) + "/location-share"), k).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.paylasimYolu");
        assertTrue(yol.matches("/konum#[A-Za-z0-9_-]{43}"), yol);
        return yol.substring(7);
    }

    /** Üye olmayan yakın: giriş bilgisi yollanmaz */
    private ResultActions izle(String anahtar) throws Exception {
        return mvc.perform(post("/api/shared-location").contentType(MediaType.APPLICATION_JSON).content("{\"anahtar\":\"" + anahtar + "\"}"));
    }

    private static String yol(GrupEtkinligi e) {
        return "/api/events/" + e.getId();
    }

    private ResultActions ayril(GrupEtkinligi e, Kullanici k) throws Exception {
        return istek(post("/api/events/" + e.getId() + "/leave"), k);
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
