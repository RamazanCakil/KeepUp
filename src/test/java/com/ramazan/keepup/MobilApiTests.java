package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Mobil uygulamanın kullandığı uç noktalar. Uygulama çerez yerine Authorization: Bearer gönderir. */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class MobilApiTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired PostRepository postlar;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private Kullanici kullanici(LocalDateTime premiumBitis) {
        String ad = "m" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Mobil Test").email(ad + "@gizli.com")
                .sifre("x").premiumBitis(premiumBitis).build());
    }

    private String yetki(Kullanici k) {
        return "Bearer " + tokenler.uret(k, false);
    }

    @Test
    void profilGonderiVeEtkinlikleriGirissizGorunurAmaGizliBilgiSizmaz() throws Exception {
        Kullanici k = kullanici(LocalDateTime.now().plusDays(5));
        Rota rota = rotalar.save(Rota.builder().kullanici(k).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
        etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(k).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(new ArrayList<>(List.of(AktiviteKatilimcisi.of(k)))).build());
        postlar.save(Post.builder().kullanici(k).baslik("Bitti").aktiviteTuru(AktiviteTuru.CYCLING).build());

        mvc.perform(get("/api/users/" + k.getId() + "/posts")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].baslik").value("Bitti"))
                .andExpect(jsonPath("$[0].kullaniciPremiumMu").value(true))
                .andExpect(content().string(not(containsString("gizli.com"))));
        // Kimin nereye katılacağını yalnızca üyeler görür
        mvc.perform(get("/api/users/" + k.getId() + "/events")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/users/" + k.getId() + "/events").header("Authorization", yetki(kullanici(null)))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].baslik").value("Pazar turu"))
                .andExpect(content().string(not(containsString("gizli.com"))));
        mvc.perform(get("/api/users/" + k.getId() + "/profile")).andExpect(status().isOk())
                .andExpect(jsonPath("$.veri.premiumMu").value(true))
                .andExpect(jsonPath("$.veri.tema").value("ZUMRUT"));
    }

    @Test
    void silinmisHesabinListeleriAcilmaz() throws Exception {
        Kullanici k = kullanici(null);
        k.setSilinmeZamani(LocalDateTime.now());
        kullanicilar.save(k);
        mvc.perform(get("/api/users/" + k.getId() + "/posts")).andExpect(status().isNotFound());
        mvc.perform(get("/api/users/" + k.getId() + "/events")).andExpect(status().isNotFound());
    }

    @Test
    void premiumDurumuGirissizYalnizcaFiyatiGosterir() throws Exception {
        mvc.perform(get("/api/premium")).andExpect(status().isOk())
                .andExpect(jsonPath("$.veri.fiyat").value(1.0))
                .andExpect(jsonPath("$.veri.premiumMu").value(false))
                .andExpect(jsonPath("$.veri.bitis").value(nullValue()))
                .andExpect(jsonPath("$.veri.odemeler", hasSize(0)));
    }

    @Test
    void premiumBilgileriBearerTokenIleGelir() throws Exception {
        Kullanici uye = kullanici(LocalDateTime.now().plusDays(5)), normal = kullanici(null);
        mvc.perform(get("/api/premium").header("Authorization", yetki(uye)))
                .andExpect(jsonPath("$.veri.premiumMu").value(true)).andExpect(jsonPath("$.veri.bitis").isNotEmpty());
        mvc.perform(get("/api/premium/statistics").header("Authorization", yetki(uye)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.veri.haftalar", hasSize(8)));
        mvc.perform(get("/api/premium/statistics").header("Authorization", yetki(normal))).andExpect(status().isForbidden());
        mvc.perform(get("/api/premium/statistics")).andExpect(status().isUnauthorized());
    }

    @Test
    void takipciListesiHalaGirisIster() throws Exception {
        mvc.perform(get("/api/users/" + kullanici(null).getId() + "/followers")).andExpect(status().isUnauthorized());
    }
}
