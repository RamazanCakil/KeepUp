package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.Takip;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.TakipRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Üst menüdeki kişi araması ile takipçi / takip edilen listeleri */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class KisiAramaVeTakipTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired TakipRepository takipler;
    @Autowired TokenService tokenler;
    MockMvc mvc;
    /** Her testin kişileri yalnızca kendi aramasında çıksın */
    final String ek = "q" + UUID.randomUUID().toString().replaceAll("[^a-z]", "") + "z";

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void turkceHarfVeBuyukKucukHarfFarkEtmez() throws Exception {
        Kullanici ben = kisi("Arayan"), isik = kisi("Çağrı IŞIK " + ek), ince = kisi("İnci Güneş " + ek);
        ara("cagri isik " + ek, ben).andExpect(jsonPath("$.veri[*].id", contains(isik.getId().intValue())));
        ara("ÇAĞRI ışık " + ek.toUpperCase(java.util.Locale.ROOT), ben).andExpect(jsonPath("$.veri[*].id", contains(isik.getId().intValue())));
        ara("inci " + ek, ben).andExpect(jsonPath("$.veri[*].id", contains(ince.getId().intValue())));
        ara("INCI GUNES " + ek, ben).andExpect(jsonPath("$.veri[*].id", contains(ince.getId().intValue())));
        ara(ek + " çağrı", ben).andExpect(jsonPath("$.veri", hasSize(1))); // sıra önemsiz
        ara("@" + isik.getKullaniciAdi(), ben).andExpect(jsonPath("$.veri[0].kullaniciAdi").value(isik.getKullaniciAdi()));
    }

    @Test
    void adiArananlaBaslayanUstteVeTakipDurumuDogru() throws Exception {
        Kullanici ben = kisi("Arayan"), icinde = kisi("Aaa x" + ek), basta = kisi(ek + " Zeki");
        takip(ben, icinde);
        ara(ek, ben).andExpect(jsonPath("$.veri[*].id", contains(basta.getId().intValue(), icinde.getId().intValue())))
                .andExpect(jsonPath("$.veri[0].takipEdiliyorMu").value(false))
                .andExpect(jsonPath("$.veri[1].takipEdiliyorMu").value(true));
    }

    @Test
    void epostadaAranmazVeEpostaGorunmez() throws Exception {
        Kullanici ben = kisi("Arayan"), k = kisi("Biri " + ek);
        ara(k.getEmail(), ben).andExpect(jsonPath("$.veri", hasSize(0)));
        ara(k.getEmail().substring(0, 12), ben).andExpect(jsonPath("$.veri", hasSize(0)));
        ara(ek, ben).andExpect(jsonPath("$.veri", hasSize(1))).andExpect(content().string(not(containsString(k.getEmail()))));
    }

    @Test
    void engelliAskidaSilinmisOnaysizVeKendimCikmaz() throws Exception {
        Kullanici ben = kisi("Ben " + ek), engelledigim = kisi("A " + ek), engelleyen = kisi("B " + ek);
        Kullanici askida = kisi("C " + ek), silinmis = kisi("D " + ek), onaysiz = kisi("E " + ek), normal = kisi("F " + ek);
        askida.setAskiyaAlinmaZamani(LocalDateTime.now());
        silinmis.setSilinmeZamani(LocalDateTime.now());
        onaysiz.setEpostaDogrulanmadi(true);
        kullanicilar.save(askida); kullanicilar.save(silinmis); kullanicilar.save(onaysiz);
        istek(post("/api/users/" + engelledigim.getId() + "/block"), ben).andExpect(status().isOk());
        istek(post("/api/users/" + ben.getId() + "/block"), engelleyen).andExpect(status().isOk());
        ara(ek, ben).andExpect(jsonPath("$.veri[*].id", contains(normal.getId().intValue())));
    }

    @Test
    void kisaYaDaJokerliAramaHerkesiDokmez() throws Exception {
        Kullanici ben = kisi("Arayan");
        for (String q : new String[]{"", " ", "a", "@", "@a", "%%", "__"}) ara(q, ben).andExpect(status().isOk()).andExpect(jsonPath("$.veri", hasSize(0)));
        istek(get("/api/users/search"), ben).andExpect(status().isOk()).andExpect(jsonPath("$.veri", hasSize(0)));
        for (int i = 0; i < 32; i++) kisi("Kalabalık " + ek);
        ara(ek, ben).andExpect(jsonPath("$.veri", hasSize(30)));
    }

    @Test
    void takipListeleriVeSayilarAyniKisileriGosterir() throws Exception {
        Kullanici ben = kisi("Ben"), a = kisi("A"), b = kisi("B"), askida = kisi("Askıda");
        takip(a, ben); takip(b, ben); takip(askida, ben); takip(ben, b); takip(ben, askida);
        askida.setAskiyaAlinmaZamani(LocalDateTime.now());
        kullanicilar.save(askida);

        istek(get("/api/users/me/followers"), ben)
                .andExpect(jsonPath("$.veri[*].id", contains(b.getId().intValue(), a.getId().intValue())))
                .andExpect(jsonPath("$.veri[*].takipEdiliyorMu", contains(true, false)))
                .andExpect(content().string(not(containsString("@example.com"))));
        istek(get("/api/users/me/following"), ben).andExpect(jsonPath("$.veri[*].id", contains(b.getId().intValue())));
        istek(get("/api/users/" + ben.getId() + "/profile"), ben)
                .andExpect(jsonPath("$.veri.takipciSayisi").value(2)).andExpect(jsonPath("$.veri.takipEdilenSayisi").value(1));

        istek(post("/api/users/" + b.getId() + "/block"), ben).andExpect(status().isOk());
        istek(get("/api/users/me/followers"), ben).andExpect(jsonPath("$.veri[*].id", contains(a.getId().intValue())));
        istek(get("/api/users/me/following"), ben).andExpect(jsonPath("$.veri", hasSize(0)));
    }

    @Test
    void listeleriYalnizcaSahibiAcar() throws Exception {
        Kullanici ben = kisi("Ben"), baskasi = kisi("Başkası");
        istek(get("/profile"), ben).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("/profile/followers"), containsString("/profile/following"))));
        istek(get("/users/" + ben.getKullaniciAdi()), baskasi).andExpect(status().isOk()).andExpect(content().string(not(containsString("/profile/followers"))));
        for (String s : new String[]{"followers", "following"}) istek(get("/api/users/" + ben.getId() + "/" + s), baskasi).andExpect(status().is4xxClientError());
        for (String s : new String[]{"/search", "/profile/followers", "/profile/following"}) {
            istek(get(s), ben).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"kisiler\"")));
            mvc.perform(get(s)).andExpect(status().is3xxRedirection());
        }
        for (String s : new String[]{"search?q=abc", "me/followers", "me/following"}) mvc.perform(get("/api/users/" + s)).andExpect(status().isUnauthorized());
    }

    @Test
    void ustMenudeArtiYerineBuyutecVar() throws Exception {
        istek(get("/bildirimler"), kisi("Ben")).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("aria-label=\"Kişi ara\""), not(containsString("Haritadan yeni rota çiz")))));
    }

    private ResultActions ara(String q, Kullanici k) throws Exception {
        return istek(get("/api/users/search").param("q", q), k).andExpect(status().isOk());
    }

    private void takip(Kullanici eden, Kullanici edilen) {
        takipler.save(Takip.builder().takipci(eden).takipEdilen(edilen).build());
    }

    private Kullanici kisi(String ad) {
        String no = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        return kullanicilar.save(Kullanici.builder().adSoyad(ad).kullaniciAdi("u" + no).email("posta" + no + "@example.com").sifre("x").build());
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
