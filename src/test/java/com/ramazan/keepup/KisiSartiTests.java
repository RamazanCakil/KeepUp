package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.data_transfer.EtkinlikOlusturmaIstegi;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.BildirimService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Kişi sayısı şartı: sayı tamamlanana kadar sohbet ve aktivite kapalı, katılanların profilleri gizli */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class KisiSartiTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired GrupEtkinligiService servis;
    @Autowired BildirimService bildirimServisi;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void sayiTamamlanincaSohbetAcilirVeProfillerGorunur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), ucuncu = kullanici();
        GrupEtkinligi e = paylas(ben, 3);
        String yol = "/api/events/" + e.getId();
        katil(e, dost).andExpect(jsonPath("$.kisiBekleniyor").value(true)).andExpect(jsonPath("$.chatUrl").value("/events/" + e.getId()));
        istek(get(yol + "/messages"), dost).andExpect(status().isForbidden());
        istek(post(yol + "/messages").contentType(MediaType.APPLICATION_JSON).content("{\"icerik\":\"selam\"}"), ben).andExpect(status().isForbidden());

        katil(e, ucuncu).andExpect(jsonPath("$.kisiBekleniyor").value(false)).andExpect(jsonPath("$.chatUrl").value("/chat/" + e.getId()));
        istek(get(yol), dost).andExpect(jsonPath("$.katilimcilar", hasSize(3))).andExpect(jsonPath("$.kisiBekleniyor").value(false));
        istek(post(yol + "/messages").contentType(MediaType.APPLICATION_JSON).content("{\"icerik\":\"selam\"}"), dost).andExpect(status().isOk());
        istek(post(yol + "/start"), ben).andExpect(status().isOk());

        // Sayı tamamlandıktan sonra da katılınabilir; ayrılan olunca grup yeniden kapanmaz
        katil(e, kullanici()).andExpect(status().isOk());
        servis.etkinliktenAyril(e.getId(), dost);
        servis.etkinliktenAyril(e.getId(), ucuncu);
        istek(get(yol + "/messages"), ben).andExpect(status().isOk());
    }

    @Test
    void beklerkenKatilanHicbirYerdeGorunmez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), vazgecen = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = paylas(ben, 4);
        String yol = "/api/events/" + e.getId(), sayfa = "/events/" + e.getId();
        katil(e, dost);
        katil(e, vazgecen);
        bildirimServisi.kuyruguBekle();

        // Organizatör dahil kimse adını, kullanıcı adını ya da kimliğini almaz; sayı görünür
        for (Kullanici bakan : new Kullanici[]{ben, vazgecen, yabanci}) {
            for (String adres : new String[]{yol, "/api/events", sayfa, "/routes", "/api/notifications"}) {
                istek(get(adres), bakan).andExpect(status().isOk()).andExpect(content().string(not(containsString(dost.getKullaniciAdi()))));
            }
        }
        for (String adres : new String[]{"/chat/" + e.getId(), sayfa}) {
            istek(get(adres), ben).andExpect(status().isOk()).andExpect(content().string(containsString("3/4 kişi")))
                    .andExpect(content().string(not(containsString(vazgecen.getKullaniciAdi()))));
        }
        istek(get(yol), dost).andExpect(jsonPath("$.katilimcilar[*].kullaniciId", containsInAnyOrder(ben.getId().intValue(), dost.getId().intValue())))
                .andExpect(jsonPath("$.katilimciSayisi").value(3));
        // Profilindeki etkinliklerden de anlaşılmaz, kendisi ise görür
        istek(get("/api/users/" + dost.getId() + "/events"), ben).andExpect(jsonPath("$", hasSize(0)));
        istek(get("/api/users/" + dost.getId() + "/events"), dost).andExpect(jsonPath("$", hasSize(1)));
        istek(get("/live/" + e.getId()), ben).andExpect(redirectedUrl(sayfa));
        istek(get("/api/notifications"), ben).andExpect(jsonPath("$[*].metin", hasItem("Gruba yeni biri katıldı: 2/4 kişi.")));

        // Tamamlanmadan ayrılanın adı, sohbet açılınca da okunmaz
        servis.etkinliktenAyril(e.getId(), vazgecen);
        katil(e, kullanici());
        katil(e, kullanici());
        istek(get(yol + "/messages"), ben).andExpect(status().isOk()).andExpect(content().string(not(containsString(vazgecen.getAdSoyad()))));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$[0].metin", startsWith("Kişi sayısı tamamlandı!")))
                .andExpect(jsonPath("$[0].link").value("/chat/" + e.getId()));
    }

    @Test
    void sayiTamamlanmadanAktiviteBaslamaz() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = paylas(ben, 3);
        katil(e, dost);
        String yol = "/api/events/" + e.getId();
        istek(post(yol + "/start"), ben).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("3 kişi olunca başlayabilir. Şu an 2 kişi var.")));
        istek(post("/api/activities/finish").contentType(MediaType.APPLICATION_JSON).content("{\"etkinlikId\":" + e.getId() + "}"), dost)
                .andExpect(status().isBadRequest());

        saatiAyarla(e, LocalDateTime.now().minusMinutes(30));
        assertEquals(EtkinlikDurumu.PLANNED, servis.durumuGuncelle(oku(e)).getDurum());
        // Saati geçtikten sonra tamamlanırsa hemen başlar
        katil(e, kullanici());
        assertEquals(EtkinlikDurumu.ACTIVE, servis.durumuGuncelle(oku(e)).getDurum());
    }

    @Test
    void suresindeTamamlanmazsaIptalOlur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = paylas(ben, 3);
        katil(e, dost);
        saatiAyarla(e, LocalDateTime.now().minusHours(GrupEtkinligiService.KISI_BEKLEME_SAATI).minusMinutes(1));
        assertEquals(EtkinlikDurumu.CANCELLED, servis.durumuGuncelle(oku(e)).getDurum());
        bildirimServisi.kuyruguBekle();
        for (Kullanici k : new Kullanici[]{ben, dost}) {
            istek(get("/api/notifications"), k).andExpect(jsonPath("$[0].metin").value("Yeterli kişi toplanmadığı için etkinlik iptal edildi."));
            istek(get("/events/" + e.getId()), k).andExpect(content().string(containsString("kişi sayısı tamamlanmadan iptal edildi")));
            istek(get("/chat/" + e.getId()), k).andExpect(content().string(containsString("Grup sohbeti açılmadı")));
        }
        istek(get("/api/events/" + e.getId()), ben).andExpect(content().string(not(containsString(dost.getKullaniciAdi()))));
        istek(post("/api/events/" + e.getId() + "/join"), kullanici()).andExpect(status().isBadRequest());
    }

    @Test
    void organizatorAyrilirsaSiradakininAdiAciklanmazEtkinlikIptalOlur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = paylas(ben, 3);
        katil(e, dost);
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk()).andExpect(jsonPath("$.etkinlikSilindi").value(false));
        assertEquals(EtkinlikDurumu.CANCELLED, oku(e).getDurum());
        assertFalse(oku(e).organizatorMu(dost));
        istek(get("/api/events/" + e.getId()), ben).andExpect(content().string(not(containsString(dost.getKullaniciAdi()))));
        bildirimServisi.kuyruguBekle();
        istek(get("/api/notifications"), dost).andExpect(jsonPath("$[0].metin").value("Organizatör gruptan ayrıldığı için etkinlik iptal edildi."));
    }

    @Test
    void sinirsizdaEskisiGibiHemenAcilirVeDuzenlemeSartiDegistirmez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi serbest = paylas(ben, null);
        istek(get("/api/events/" + serbest.getId() + "/messages"), ben).andExpect(status().isOk());
        katil(serbest, dost).andExpect(jsonPath("$.kisiBekleniyor").value(false));
        istek(get("/api/events/" + serbest.getId()), ben).andExpect(jsonPath("$.katilimcilar", hasSize(2))).andExpect(jsonPath("$.kisiSarti").value(nullValue()));

        GrupEtkinligi sartli = paylas(ben, 6);
        istek(put("/api/events/" + sartli.getId()).contentType(MediaType.APPLICATION_JSON).content("{\"baslik\":\"Yeni ad\",\"etkinlikTarihi\":\""
                + LocalDate.now().plusDays(2) + "\",\"etkinlikSaati\":\"10:00\",\"bulusmaNoktasi\":\"Park\",\"kisiSarti\":3}"), ben).andExpect(status().isOk())
                .andExpect(jsonPath("$.baslik").value("Yeni ad")).andExpect(jsonPath("$.kisiSarti").value(6));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 2, 7})
    void listedeOlmayanSayiKabulEdilmez(int sayi) throws Exception {
        Kullanici ben = kullanici();
        istek(post("/api/events").contentType(MediaType.APPLICATION_JSON).content("{\"rotaId\":" + rota(ben).getId() + ",\"kisiSarti\":" + sayi + "}"), ben)
                .andExpect(status().isBadRequest());
    }

    private Kullanici kullanici() {
        String ad = "k" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    private Rota rota(Kullanici sahip) {
        return rotalar.save(Rota.builder().kullanici(sahip).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING).baslangicKonumAdi("Meydan")
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
    }

    private GrupEtkinligi paylas(Kullanici organizator, Integer kisiSarti) {
        return servis.etkinlikOlustur(EtkinlikOlusturmaIstegi.builder().rotaId(rota(organizator).getId()).baslik("Pazar turu")
                .etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON).kisiSarti(kisiSarti).build(), organizator);
    }

    private ResultActions katil(GrupEtkinligi e, Kullanici k) throws Exception {
        return istek(post("/api/events/" + e.getId() + "/join"), k).andExpect(status().isOk());
    }

    private void saatiAyarla(GrupEtkinligi e, LocalDateTime zaman) {
        GrupEtkinligi guncel = oku(e);
        guncel.setEtkinlikTarihi(zaman.toLocalDate());
        guncel.setEtkinlikSaati(zaman.toLocalTime());
        etkinlikler.save(guncel);
    }

    private GrupEtkinligi oku(GrupEtkinligi e) {
        return etkinlikler.findById(e.getId()).orElseThrow();
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
