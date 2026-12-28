package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.scheduler.EtkinlikZamanlayici;
import com.ramazan.keepup.service.BildirimService;
import com.ramazan.keepup.service.EngellemeService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import com.ramazan.keepup.service.HesapSilmeService;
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
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Bildirimler ve organizatörün etkinliği düzenlemesi / iptal etmesi */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class BildirimVeEtkinlikTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired BildirimRepository bildirimler;
    @Autowired ChatMesajiRepository mesajlar;
    @Autowired GrupEtkinligiService servis;
    @Autowired BildirimService bildirimServisi;
    @Autowired EngellemeService engelleme;
    @Autowired HesapSilmeService hesapSilme;
    @Autowired EtkinlikZamanlayici zamanlayici;
    @Autowired PasswordEncoder kodlayici;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    // ---------------- Bildirimler ----------------

    @Test
    void mesajlarTekBildirimdeToplanirSohbetAcilincaOkunur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), ucuncu = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost, ucuncu);
        mesaj(e, dost);
        mesaj(e, ucuncu);
        liste(ben).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].metin").value("2 yeni mesaj. Son yazan: " + ucuncu.getAdSoyad()))
                .andExpect(jsonPath("$[0].link").value("/chat/" + e.getId())).andExpect(jsonPath("$[0].okundu").value(false));
        sayi(ben, 1);
        sayi(dost, 1); // yalnızca üçüncünün mesajı, kendi mesajı değil
        assertFalse(listeMetni(ben).contains("gizli söz"), "mesajın metni bildirime kopyalanmamalı");

        istek(post("/api/events/" + e.getId() + "/messages/read"), ben).andExpect(status().isNoContent());
        sayi(ben, 0);
        sayi(dost, 1);
        mesaj(e, dost);
        sayi(ben, 1);
        liste(ben).andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].metin").value(dost.getAdSoyad() + " mesaj yazdı."));
    }

    @Test
    void katilanYalnizcaOrganizatoreBildirilirTekrarKatilincaCogalmaz() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), yeni = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        for (String is : List.of("join", "leave", "join")) istek(post("/api/events/" + e.getId() + "/" + is), yeni).andExpect(status().isOk());
        liste(ben).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].metin").value(yeni.getAdSoyad() + " gruba katıldı."));
        sayi(dost, 0);
        sayi(yeni, 0);
    }

    @Test
    void saatiGelenEtkinlikAyniAndaSorulsaDaBirKezBaslarVeBildirilir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        saatiniGecmiseAl(e);
        try (var havuz = Executors.newFixedThreadPool(8)) {
            Callable<Object> sor = () -> mvc.perform(get("/api/events/" + e.getId() + "/status")).andExpect(status().isOk());
            for (var sonuc : havuz.invokeAll(IntStream.range(0, 8).mapToObj(i -> sor).toList())) sonuc.get();
        }
        zamanlayici.etkinlikDurumlariniGuncelle();
        assertEquals(EtkinlikDurumu.ACTIVE, oku(e).getDurum());
        for (Kullanici k : List.of(ben, dost)) {
            liste(k).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].tur").value("BASLADI")).andExpect(jsonPath("$[0].link").value("/live/" + e.getId()));
        }
        assertEquals(1, sohbet(e).stream().filter(m -> m.contains("başladı")).count());
    }

    @Test
    void elleBaslatanaBildirimGitmez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        istek(post("/api/events/" + e.getId() + "/start"), ben).andExpect(status().isOk());
        sayi(ben, 0);
        sayi(dost, 1);
    }

    @Test
    void engellenenVeAyrilaninBildirimiGorunmez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), kotu = kullanici();
        GrupEtkinligi e = etkinlik(dost, ben, kotu);
        mesaj(e, kotu);
        sayi(ben, 1);
        engelleme.engelle(ben, kotu.getId());
        sayi(ben, 0);
        liste(ben).andExpect(jsonPath("$", hasSize(0)));
        mesaj(e, kotu);
        assertEquals(1, bildirimler.findAll().stream().filter(b -> b.getAlici().getId().equals(ben.getId())).mapToInt(Bildirim::getAdet).sum());

        mesaj(e, dost);
        sayi(ben, 1);
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk());
        sayi(ben, 0);
    }

    @Test
    void listeGorulunceOkunurSonradanGelenOkunmamisKalir() throws Exception {
        Kullanici ben = kullanici(), biri = kullanici(), digeri = kullanici();
        GrupEtkinligi e = etkinlik(ben);
        istek(post("/api/events/" + e.getId() + "/join"), biri);
        bildirimServisi.kuyruguBekle();
        Long gorulen = bildirimleri(ben).getFirst().getId();
        istek(post("/api/events/" + e.getId() + "/join"), digeri);
        sayi(ben, 2);
        istek(post("/api/notifications/read?sonId=" + gorulen), ben).andExpect(status().isOk());
        sayi(ben, 1);
        istek(post("/api/notifications/read?sonId=" + Long.MAX_VALUE), biri).andExpect(status().isOk());
        sayi(ben, 1); // başkasının isteği benimkileri okumaz
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/bildirimler")).andExpect(status().is3xxRedirection());
        istek(get("/bildirimler"), ben).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString(digeri.getAdSoyad()), containsString("/events/" + e.getId()))));
    }

    @Test
    void eskiBildirimlerSilinir() throws Exception {
        Kullanici ben = kullanici();
        for (int gun : new int[]{BildirimService.SAKLAMA_GUNU + 1, BildirimService.SAKLAMA_GUNU - 1}) {
            bildirimler.save(Bildirim.builder().alici(ben).tur(BildirimTuru.IPTAL.name()).detay("gün " + gun).zaman(LocalDateTime.now().minusDays(gun)).build());
        }
        bildirimServisi.eskileriSil();
        assertEquals(List.of("gün 89"), bildirimleri(ben).stream().map(Bildirim::getDetay).toList());
    }

    // ---------------- Düzenleme ve iptal ----------------

    @Test
    void duzenleyinceNeDegistigiSohbeteVeBildirimeYazilir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        int yil = LocalDate.now().getYear() + 1;
        String govde = "{\"baslik\":\"Yeni ad\",\"etkinlikTarihi\":\"" + yil + "-05-03\",\"etkinlikSaati\":\"08:30\",\"bulusmaNoktasi\":\"Sahil\",\"uzunAciklama\":\"Su al\",\"aktiviteTuru\":\"CYCLING\",\"zorluk\":\"Orta\"}";
        duzenle(e, ben, govde).andExpect(status().isOk()).andExpect(jsonPath("$.baslik").value("Yeni ad")).andExpect(jsonPath("$.bulusmaNoktasi").value("Sahil"));
        assertEquals(LocalDateTime.of(yil, 5, 3, 8, 30), oku(e).getBaslangicZamani());
        String ozet = "Yeni zaman: 3 Mayıs " + yil + " 08:30. Yeni buluşma yeri: Sahil. Güncellenen: başlık, açıklama.";
        liste(dost).andExpect(jsonPath("$[0].metin").value(ozet)).andExpect(jsonPath("$[0].baslik").value("Yeni ad"));
        assertTrue(sohbet(e).contains("✏️ Etkinlik değişti. " + ozet));
        sayi(ben, 0);

        duzenle(e, ben, govde).andExpect(status().isOk()); // değişiklik yok
        sayi(dost, 1);
    }

    @Test
    void duzenlemeKurallari() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        String yarin = LocalDate.now().plusDays(1).toString();
        String iyi = govde(yarin, "Sahil");
        duzenle(e, dost, iyi).andExpect(status().isForbidden());
        mvc.perform(put("/api/events/" + e.getId()).contentType(MediaType.APPLICATION_JSON).content(iyi)).andExpect(status().isUnauthorized());
        duzenle(e, ben, govde(LocalDate.now().minusDays(1).toString(), "Sahil")).andExpect(status().isBadRequest());
        duzenle(e, ben, govde(yarin, " ")).andExpect(status().isBadRequest());
        duzenle(e, ben, govde(yarin, "x".repeat(201))).andExpect(status().isBadRequest());
        istek(get("/events/" + e.getId() + "/edit"), ben).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("Etkinliği Düzenle"), containsString("value=\"" + yarin + "\""), containsString("value=\"12:00\""), containsString("value=\"Park\""))));
        mvc.perform(get("/events/" + e.getId() + "/edit")).andExpect(status().is3xxRedirection());
        istek(get("/routes/" + e.getRota().getId() + "/share"), ben).andExpect(status().isOk()).andExpect(content().string(containsString("Rotayı Paylaş")));

        istek(post("/api/events/" + e.getId() + "/start"), ben).andExpect(status().isOk());
        duzenle(e, ben, iyi).andExpect(status().isBadRequest());
        istek(post("/api/events/" + e.getId() + "/cancel"), ben).andExpect(status().isBadRequest());
        assertEquals(EtkinlikDurumu.ACTIVE, oku(e).getDurum());
    }

    @Test
    void iptalEdilenEtkinlikKapanirSohbetiKalir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        istek(post("/api/events/" + e.getId() + "/cancel"), dost).andExpect(status().isForbidden());
        istek(post("/api/events/" + e.getId() + "/cancel"), ben).andExpect(status().isOk()).andExpect(jsonPath("$.durum").value("CANCELLED"));
        liste(dost).andExpect(jsonPath("$[0].metin").value("Etkinlik iptal edildi."));
        sayi(ben, 0);

        istek(post("/api/events/" + e.getId() + "/join"), yabanci).andExpect(status().isBadRequest());
        istek(post("/api/events/" + e.getId() + "/start"), ben).andExpect(status().isBadRequest());
        istek(post("/api/events/" + e.getId() + "/cancel"), ben).andExpect(status().isBadRequest());
        duzenle(e, ben, govde(LocalDate.now().plusDays(1).toString(), "Sahil")).andExpect(status().isBadRequest());
        mesaj(e, dost);
        istek(get("/api/events"), ben).andExpect(jsonPath("$[*].id", not(hasItem(e.getId().intValue()))));
        istek(get("/api/users/" + dost.getId() + "/events"), dost).andExpect(jsonPath("$[0].durum").value("CANCELLED"));
        istek(get("/live/" + e.getId()), dost).andExpect(redirectedUrl("/events/" + e.getId()));
        istek(get("/events/" + e.getId()), dost).andExpect(content().string(allOf(containsString("iptal etti"), containsString("Grup Sohbeti"), not(containsString("id=\"iptalBtn\"")))));

        saatiniGecmiseAl(e);
        zamanlayici.etkinlikDurumlariniGuncelle();
        assertEquals(EtkinlikDurumu.CANCELLED, oku(e).getDurum());
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk());
        assertTrue(oku(e).organizatorMu(ben), "kapanan etkinliğin organizatörü değişmez");
    }

    @Test
    void duzenlemeVeIptalDugmesiYalnizcaOrganizatorde() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        String dugme = "id=\"iptalBtn\"", baglanti = "/events/" + e.getId() + "/edit";
        istek(get("/events/" + e.getId()), ben).andExpect(content().string(allOf(containsString(dugme), containsString(baglanti))));
        istek(get("/events/" + e.getId()), dost).andExpect(content().string(allOf(not(containsString(dugme)), not(containsString(baglanti)))));
    }

    @Test
    void organizatorAyrilincaYenisineBildirilir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, dost);
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk());
        liste(dost).andExpect(jsonPath("$[0].tur").value("ORGANIZATOR"));
    }

    @Test
    void organizatorHesabiniSilinceKatilanlaraHaberGiderBildirimleriSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        ben.setSifre(kodlayici.encode("sifre123"));
        kullanicilar.save(ben);
        GrupEtkinligi benimki = etkinlik(ben, dost), onunki = etkinlik(dost, ben);
        mesaj(onunki, ben);
        mesaj(onunki, dost);
        sayi(ben, 1);
        hesapSilme.sil(ben.getId(), "sifre123");
        assertFalse(etkinlikler.existsById(benimki.getId()));
        liste(dost).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].baslik").value("Etkinlik kaldırıldı"))
                .andExpect(jsonPath("$[0].metin", endsWith("etkinliği kaldırıldı."))).andExpect(jsonPath("$[0].link").value(nullValue()));
        istek(get("/bildirimler"), dost).andExpect(status().isOk());
        assertFalse(kullanicilar.existsById(ben.getId()));
    }

    // ---------------- Yardımcılar ----------------

    private Kullanici kullanici() {
        String ad = "b" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    /** İlk kişi organizatördür; etkinlik yarın 12:00'de */
    private GrupEtkinligi etkinlik(Kullanici... uyeler) {
        Rota rota = rotalar.save(Rota.builder().kullanici(uyeler[0]).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING).rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(uyeler[0]).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING).bulusmaNoktasi("Park")
                .etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private void saatiniGecmiseAl(GrupEtkinligi e) {
        GrupEtkinligi g = oku(e);
        LocalDateTime az = LocalDateTime.now().minusMinutes(1);
        g.setEtkinlikTarihi(az.toLocalDate());
        g.setEtkinlikSaati(az.toLocalTime());
        etkinlikler.save(g);
    }

    private static String govde(String tarih, String yer) {
        return "{\"baslik\":\"Pazar turu\",\"etkinlikTarihi\":\"" + tarih + "\",\"etkinlikSaati\":\"12:00\",\"bulusmaNoktasi\":\"" + yer + "\"}";
    }

    private GrupEtkinligi oku(GrupEtkinligi e) {
        return etkinlikler.findById(e.getId()).orElseThrow();
    }

    private List<String> sohbet(GrupEtkinligi e) {
        return mesajlar.findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc(e.getId()).stream().map(ChatMesaji::getIcerik).toList();
    }

    private List<Bildirim> bildirimleri(Kullanici k) {
        return bildirimler.findAll().stream().filter(b -> b.getAlici().getId().equals(k.getId())).toList();
    }

    private void mesaj(GrupEtkinligi e, Kullanici k) throws Exception {
        istek(post("/api/events/" + e.getId() + "/messages").contentType(MediaType.APPLICATION_JSON).content("{\"icerik\":\"gizli söz\"}"), k).andExpect(status().isOk());
    }

    private ResultActions duzenle(GrupEtkinligi e, Kullanici k, String govde) throws Exception {
        return istek(put("/api/events/" + e.getId()).contentType(MediaType.APPLICATION_JSON).content(govde), k);
    }

    private ResultActions liste(Kullanici k) throws Exception {
        bildirimServisi.kuyruguBekle();
        return istek(get("/api/notifications"), k).andExpect(status().isOk());
    }

    private String listeMetni(Kullanici k) throws Exception {
        return liste(k).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private void sayi(Kullanici k, int beklenen) throws Exception {
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications/count"), k).andExpect(status().isOk()).andExpect(jsonPath("$.okunmamis").value(beklenen));
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
