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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Akış ve Rotalar filtreleri: il, arkadaşlarım, kişi sayısı, sıralama */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class ListeFiltresiTests {

    private static final String BURSA = "[[40.20,29.05],[40.22,29.10]]", ANKARADAN_ESKISEHIRE = "[[39.93,32.85],[39.77,30.52]]";

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired PostRepository postlar;
    @Autowired TakipRepository takipler;
    @Autowired TokenService tokenler;
    MockMvc mvc;
    Kullanici ben, arkadas, yabanci;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        ben = kullanici();
        arkadas = kullanici();
        yabanci = kullanici();
        takipler.save(Takip.builder().takipci(ben).takipEdilen(arkadas).olusturulmaZamani(LocalDateTime.now()).build());
    }

    @Test
    void akisIlVeArkadasaGoreSuzulur() throws Exception {
        int bursa = post(arkadas, BURSA, Gorunurluk.FOLLOWERS), yol = post(yabanci, ANKARADAN_ESKISEHIRE, Gorunurluk.PUBLIC);
        int gizli = post(arkadas, BURSA, Gorunurluk.PRIVATE), konumsuz = post(yabanci, null, Gorunurluk.PUBLIC);

        idler("/api/posts?il=16", ben, hasItem(bursa), not(hasItem(yol)), not(hasItem(gizli)), not(hasItem(konumsuz)));
        idler("/api/posts?il=6", ben, hasItem(yol), not(hasItem(bursa)));   // başlangıcı Ankara'da
        idler("/api/posts?il=26", ben, hasItem(yol));                       // bitişi Eskişehir'de
        idler("/api/posts?arkadaslar=true", ben, contains(bursa));
        idler("/api/posts?arkadaslar=true&il=6", ben, empty());
        idler("/api/posts?arkadaslar=true", null, empty());
        idler("/api/posts?il=16", yabanci, not(hasItem(bursa)));            // filtre, görünürlük seçimini aşmaz
        idler("/api/posts?tur=&il=&arkadaslar=", ben, hasItems(bursa, yol, konumsuz));
        idler("/api/posts?il=999&sirala=bozuk", ben, hasItems(bursa, yol));
    }

    @Test
    void akisParcaParcaGelir() throws Exception {
        int[] n = new int[6];
        for (int i = 0; i < 6; i++) n[i] = post(arkadas, i == 2 ? ANKARADAN_ESKISEHIRE : BURSA, i == 1 ? Gorunurluk.PRIVATE : Gorunurluk.FOLLOWERS);
        idler("/api/posts?arkadaslar=true&adet=2", ben, contains(n[5], n[4]));
        idler("/api/posts?arkadaslar=true&adet=2&once=" + n[4], ben, contains(n[3], n[2]));
        idler("/api/posts?arkadaslar=true&adet=2&once=" + n[2], ben, contains(n[0]));   // gizli olan atlanır, liste biter
        idler("/api/posts?arkadaslar=true&il=16&adet=3&once=" + n[5], ben, contains(n[4], n[3], n[0]));
        idler("/api/posts?arkadaslar=true&adet=3&once=" + n[5], null, empty());
        postlar.deleteById((long) n[4]);                                                 // kaldığım gönderi silinse de devam eder
        idler("/api/posts?arkadaslar=true&adet=2&once=" + n[4], ben, contains(n[3], n[2]));
    }

    @Test
    void akisSayfasiOnGonderiVeDevamBaglantisiVerir() throws Exception {
        for (int i = 0; i < 12; i++) post(yabanci, BURSA, Gorunurluk.PUBLIC);
        String ilk = sayfa("/feed?tur=CYCLING");
        org.junit.jupiter.api.Assertions.assertEquals(10, ilk.split("<article", -1).length - 1);
        var m = java.util.regex.Pattern.compile("id=\"dahaFazla\" href=\"([^\"]+)\"").matcher(ilk);
        org.junit.jupiter.api.Assertions.assertTrue(m.find());
        String adres = m.group(1).replace("&amp;", "&");
        org.junit.jupiter.api.Assertions.assertTrue(adres.startsWith("/feed?tur=CYCLING&once="), adres);
        org.junit.jupiter.api.Assertions.assertTrue(sayfa(adres).split("<article", -1).length - 1 >= 2);
        // En yakına göre sıralamada hepsi gelir
        String yakin = sayfa("/feed?sirala=baslangic");
        org.junit.jupiter.api.Assertions.assertFalse(yakin.contains("id=\"dahaFazla\""));
        org.junit.jupiter.api.Assertions.assertTrue(yakin.split("<article", -1).length - 1 >= 12);
    }

    private String sayfa(String adres) throws Exception {
        return mvc.perform(get(adres)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void rotalarKisiSayisiIlVeArkadasaGoreSuzulur() throws Exception {
        int uc = etkinlik(arkadas, BURSA, 3, 5), alti = etkinlik(yabanci, ANKARADAN_ESKISEHIRE, 6, 1), sartsiz = etkinlik(yabanci, BURSA, null, 3);

        idler("/api/events?kisi=3", ben, hasItem(uc), not(hasItem(alti)), not(hasItem(sartsiz)));
        idler("/api/events?kisi=6", ben, hasItem(alti), not(hasItem(uc)), not(hasItem(sartsiz)));
        idler("/api/events?kisi=yok", ben, hasItem(sartsiz), not(hasItem(uc)), not(hasItem(alti)));
        idler("/api/events?il=16", ben, hasItems(uc, sartsiz), not(hasItem(alti)));
        idler("/api/events?il=16&kisi=yok", ben, hasItem(sartsiz), not(hasItem(uc)));
        idler("/api/events?arkadaslar=true", ben, contains(uc));
        idler("/api/events?arkadaslar=true", null, empty());
        // Varsayılan sıra tarihe göre, "yeni" paylaşılma zamanına göre
        idler("/api/events", ben, containsInRelativeOrder(alti, sartsiz, uc));
        idler("/api/events?sirala=yeni", ben, containsInRelativeOrder(sartsiz, alti, uc));
    }

    @Test
    void rotalardaYalnizcaVaktiGelmemisEtkinliklerVar() throws Exception {
        int yaklasan = etkinlik(ben, BURSA, null, 1), saatiGecen = etkinlik(ben, BURSA, 4, -1);
        int suren = etkinlik(ben, BURSA, null, 1), biten = etkinlik(ben, BURSA, null, 1);
        durum(suren, EtkinlikDurumu.ACTIVE); // organizatör erken başlattı
        durum(biten, EtkinlikDurumu.COMPLETED);
        for (Kullanici k : new Kullanici[]{ben, yabanci, null}) {
            for (String adres : new String[]{"/api/events", "/api/events?sirala=yeni"}) {
                idler(adres, k, hasItem(yaklasan), not(hasItem(saatiGecen)), not(hasItem(suren)), not(hasItem(biten)));
            }
            istek("/routes", k).andExpect(content().string(allOf(containsString("/events/" + yaklasan + "\""), not(containsString("/events/" + suren + "\"")),
                    not(containsString("/events/" + biten + "\"")), not(containsString("/events/" + saatiGecen + "\"")))));
        }
        // Katılan kişi hepsine profilinden ve sohbetinden ulaşır (uygulamadaki sohbet listesi de bu adresi okur)
        idler("/api/users/" + ben.getId() + "/events", ben, hasItems(yaklasan, saatiGecen, suren, biten));
        istek("/profile?sekme=events", ben).andExpect(content().string(allOf(containsString("/events/" + suren + "\""), containsString("/events/" + biten + "\""))));
        istek("/chat/" + suren, ben).andExpect(status().isOk()).andExpect(content().string(allOf(containsString("/chat/" + biten), containsString("/chat/" + saatiGecen))));
    }

    private void durum(int id, EtkinlikDurumu durum) {
        GrupEtkinligi e = etkinlikler.findById((long) id).orElseThrow();
        e.setDurum(durum);
        etkinlikler.save(e);
    }

    @Test
    void sayfalarSeciliFiltreyiGosterirVeTurDegisinceKorur() throws Exception {
        etkinlik(yabanci, BURSA, 4, 2);
        istek("/routes?il=16&kisi=4&sirala=bitis", ben).andExpect(status().isOk())
                .andExpect(content().string(containsString("/routes?tur=CYCLING&amp;il=16&amp;kisi=4&amp;sirala=bitis")))
                .andExpect(content().string(matchesPattern("(?s).*<option value=\"16\" selected=\"selected\">Bursa</option>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<option value=\"4\" selected=\"selected\">4 kişi</option>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<option value=\"bitis\" selected=\"selected\">.*")))
                .andExpect(content().string(containsString("Filtreleri temizle")))
                .andExpect(content().string(matchesPattern("(?s).*filter-summary\">.*Bursa</span>.*4 kişi</span>.*Bitişi en yakın.*</summary>.*")));
        istek("/feed?arkadaslar=true", ben).andExpect(status().isOk()).andExpect(content().string(containsString("Bu filtrelere uyan sonuç yok")))
                .andExpect(content().string(not(containsString("name=\"kisi\""))));
        istek("/feed?kisi=%22%3E%3Cscript%3E", null).andExpect(status().isOk()).andExpect(content().string(not(containsString("\"><script>"))));
        istek("/routes", null).andExpect(status().isOk()).andExpect(content().string(not(containsString("Filtreleri temizle"))));
    }

    private Kullanici kullanici() {
        String ad = "f" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    private int post(Kullanici sahip, String koordinatlar, Gorunurluk gorunurluk) {
        return postlar.save(Post.builder().kullanici(sahip).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING).gorunurluk(gorunurluk)
                .rotaKoordinatlariJson(koordinatlar).build()).getId().intValue();
    }

    private int etkinlik(Kullanici organizator, String koordinatlar, Integer kisiSarti, int gunSonra) {
        Rota rota = rotalar.save(Rota.builder().kullanici(organizator).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING).mesafeKm(3.0)
                .tahminiDakika(10).rotaKoordinatlariJson(koordinatlar).build());
        GrupEtkinligi e = GrupEtkinligi.builder().rota(rota).organizator(organizator).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(gunSonra)).etkinlikSaati(LocalTime.NOON).bulusmaNoktasi("Meydan").kisiSarti(kisiSarti)
                .olusturulmaZamani(LocalDateTime.now()).build();
        e.getKatilimcilar().add(AktiviteKatilimcisi.of(organizator));
        return etkinlikler.save(e).getId().intValue();
    }

    @SafeVarargs
    private void idler(String adres, Kullanici k, org.hamcrest.Matcher<? super java.util.List<Integer>>... beklenenler) throws Exception {
        ResultActions sonuc = istek(adres, k).andExpect(status().isOk());
        for (var beklenen : beklenenler) sonuc.andExpect(jsonPath("$[*].id", beklenen));
    }

    private ResultActions istek(String adres, Kullanici k) throws Exception {
        var istek = get(java.net.URI.create(adres));
        return mvc.perform(k == null ? istek : istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
