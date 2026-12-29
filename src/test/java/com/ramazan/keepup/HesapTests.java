package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.EpostaService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import com.ramazan.keepup.service.ChatService;
import com.ramazan.keepup.service.PostService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** "Şifremi unuttum" ve "Hesabımı sil" */
@SpringBootTest
@TestPropertySource(properties = {"keepup.site-url=https://test.keepup/", "keepup.upload-dir=target/test-uploads"})
class HesapTests {

    private static final String SIFRE = "eskiSifre1";

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired PostRepository postlar;
    @Autowired YorumRepository yorumlar;
    @Autowired ChatMesajiRepository mesajlar;
    @Autowired TakipRepository takipler;
    @Autowired PremiumOdemeRepository odemeler;
    @Autowired GrupEtkinligiService etkinlikService;
    @Autowired ChatService chatService;
    @Autowired PostService postService;
    @Autowired TokenService tokenService;
    @Autowired PasswordEncoder sifreKodlayici;
    @MockitoBean EpostaService epostaService;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private Kullanici kullanici() {
        String ad = "h" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Ad " + ad).email(ad + "@t.com")
                .sifre(sifreKodlayici.encode(SIFRE))
                .kosullarSurumu(com.ramazan.keepup.config.SaticiBilgileri.METIN_SURUMU).yasBeyanZamani(LocalDateTime.now()).build());
    }

    private Cookie cerez(Kullanici k) {
        return new Cookie(TokenService.CEREZ_ADI, tokenService.uret(k, false));
    }

    private ResultActions gonder(String adres, String govde, Cookie... cerez) throws Exception {
        var istek = post(adres).contentType(MediaType.APPLICATION_JSON).content(govde);
        return mvc.perform(cerez.length > 0 ? istek.cookie(cerez) : istek);
    }

    private ResultActions hesabiSil(Kullanici k, String sifre) throws Exception {
        return gonder("/api/auth/hesabimi-sil", "{\"sifre\":\"" + sifre + "\"}", cerez(k));
    }

    private String epostadakiAnahtar(Kullanici k) throws Exception {
        clearInvocations(epostaService);
        gonder("/api/auth/sifremi-unuttum", "{\"email\":\"" + k.getEmail().toUpperCase() + "\"}").andExpect(status().isOk());
        ArgumentCaptor<String> metin = ArgumentCaptor.forClass(String.class);
        verify(epostaService).gonder(eq(k.getEmail()), any(), metin.capture());
        Matcher m = Pattern.compile("https://test\\.keepup/sifre-yenile#(\\S+)").matcher(metin.getValue());
        assertTrue(m.find(), metin.getValue());
        return m.group(1);
    }

    private ResultActions yenile(String anahtar, String sifre) throws Exception {
        return gonder("/api/auth/sifre-yenile", "{\"token\":\"" + anahtar + "\",\"yeniSifre\":\"" + sifre + "\"}");
    }

    @Test
    void sifreBirKezYenilenirVeEskiOturumlarKapanir() throws Exception {
        Kullanici k = kullanici();
        Cookie eskiOturum = cerez(k);
        mvc.perform(get("/api/auth/me").cookie(eskiOturum)).andExpect(status().isOk());

        String anahtar = epostadakiAnahtar(k), ikinci = epostadakiAnahtar(k);
        yenile(anahtar, "kisa").andExpect(status().isBadRequest());
        yenile(anahtar, "yeniSifre1").andExpect(status().isOk());
        yenile(anahtar, "baskaSifre1").andExpect(status().isBadRequest());
        yenile(ikinci, "baskaSifre1").andExpect(status().isBadRequest());

        mvc.perform(get("/api/auth/me").cookie(eskiOturum)).andExpect(status().isUnauthorized());
        String giris = "{\"kullaniciAdiVeyaEmail\":\"" + k.getEmail() + "\",\"sifre\":\"%s\"}";
        gonder("/api/auth/login", giris.formatted(SIFRE)).andExpect(status().isUnauthorized());
        gonder("/api/auth/login", giris.formatted("yeniSifre1")).andExpect(status().isOk());
    }

    @Test
    void sahteYaDaBaskasininAnahtariKabulEdilmez() throws Exception {
        Kullanici k = kullanici(), kurban = kullanici();
        String[] p = epostadakiAnahtar(k).split("\\.");
        for (String sahte : List.of("x", "1.2.3", kurban.getId() + "." + p[1] + "." + p[2], p[0] + "." + (Long.parseLong(p[1]) + 9999) + "." + p[2], tokenService.uret(kurban, false))) {
            yenile(sahte, "yeniSifre1").andExpect(status().isBadRequest());
        }
        // sıfırlama anahtarı oturum olarak kullanılamaz
        mvc.perform(get("/api/auth/me").cookie(new Cookie(TokenService.CEREZ_ADI, String.join(".", p)))).andExpect(status().isUnauthorized());
        assertTrue(sifreKodlayici.matches(SIFRE, kullanicilar.findById(kurban.getId()).orElseThrow().getSifre()));
    }

    @Test
    void kayitliOlmayanAdresAyniYanitiAlirVeIstekSinirlanir() throws Exception {
        Kullanici k = kullanici();
        String yok = "{\"email\":\"yok-" + k.getEmail() + "\"}";
        String varYaniti = gonder("/api/auth/sifremi-unuttum", "{\"email\":\"" + k.getEmail() + "\"}").andReturn().getResponse().getContentAsString();
        clearInvocations(epostaService);
        String yokYaniti = gonder("/api/auth/sifremi-unuttum", yok).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(varYaniti.replaceAll("\"zamanDamgasi\":\"[^\"]*\"", ""), yokYaniti.replaceAll("\"zamanDamgasi\":\"[^\"]*\"", ""));
        verifyNoInteractions(epostaService);
        for (int i = 0; i < 4; i++) gonder("/api/auth/sifremi-unuttum", yok).andExpect(status().isOk());
        gonder("/api/auth/sifremi-unuttum", yok).andExpect(status().isTooManyRequests());
    }

    private Rota rota(Kullanici k) {
        return rotalar.save(Rota.builder().kullanici(k).baslik("Ev").aktiviteTuru(AktiviteTuru.RUNNING).mesafeKm(1.0).tahminiDakika(6)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
    }

    private GrupEtkinligi etkinlik(Kullanici duzenleyen, EtkinlikDurumu durum) {
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota(duzenleyen)).organizator(duzenleyen).baslik("E").durum(durum)
                .aktiviteTuru(AktiviteTuru.RUNNING).etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(new ArrayList<>(List.of(AktiviteKatilimcisi.of(duzenleyen)))).build());
    }

    private Aktivite aktivite(Kullanici k, GrupEtkinligi e) {
        return aktiviteler.save(Aktivite.builder().kullanici(k).grupEtkinligi(e).rota(e.getRota()).baslik("A").aktiviteTuru(AktiviteTuru.RUNNING)
                .mesafeKm(1.0).sureDakika(6).sureSaniye(360).build());
    }

    private Post gonderi(Kullanici k, Kullanici... yanindakiler) {
        return postlar.save(Post.builder().kullanici(k).baslik("P").aktiviteTuru(AktiviteTuru.RUNNING)
                .katilimcilar(new ArrayList<>(java.util.Arrays.stream(yanindakiler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private PremiumOdeme odeme(Kullanici k, OdemeDurumu durum) {
        return odemeler.save(PremiumOdeme.builder().kullanici(k).siparisNo(UUID.randomUUID().toString()).tutar(BigDecimal.ONE).durum(durum)
                .olusturulmaZamani(LocalDateTime.now()).build());
    }

    @Test
    void hesapSilinincaYalnizcaOnunVerileriGider() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi benimki = etkinlik(ben, EtkinlikDurumu.PLANNED), dostunki = etkinlik(dost, EtkinlikDurumu.PLANNED);
        etkinlikService.etkinligeKatil(benimki.getId(), dost);
        etkinlikService.etkinligeKatil(dostunki.getId(), ben);
        chatService.mesajGonder(benimki.getId(), "dosttan", dost);
        chatService.mesajGonder(dostunki.getId(), "benden", ben);
        ChatMesaji dostMesaji = chatService.mesajGonder(dostunki.getId(), "dost kendi grubunda", dost);

        Aktivite dostAktivitesi = aktivite(dost, benimki), benimAktivitem = aktivite(ben, dostunki);
        Post dostGonderisi = gonderi(dost, ben), benimGonderim = gonderi(ben, dost);
        benimAktivitem.setPost(benimGonderim);
        aktiviteler.save(benimAktivitem);
        postService.begeniDegistir(dostGonderisi.getId(), ben);
        postService.begeniDegistir(dostGonderisi.getId(), dost);
        postService.begeniDegistir(benimGonderim.getId(), dost);
        postService.yorumEkle(dostGonderisi.getId(), "benim yorumum", ben);
        Yorum dostYorumu = postService.yorumEkle(dostGonderisi.getId(), "dost yorumu", dost);
        postService.yorumEkle(benimGonderim.getId(), "dosttan bana", dost);
        takipler.save(Takip.builder().takipci(ben).takipEdilen(dost).build());
        takipler.save(Takip.builder().takipci(dost).takipEdilen(ben).build());
        odeme(ben, OdemeDurumu.BASARISIZ);
        Path klasor = Files.createDirectories(Path.of("target/test-uploads"));
        Path benimFoto = Files.write(klasor.resolve(ben.getId() + "-x.jpg"), new byte[1]);
        Path baskaFoto = Files.write(klasor.resolve(ben.getId() + "9-x.jpg"), new byte[1]);

        hesabiSil(ben, "yanlisSifre").andExpect(status().isBadRequest());
        assertTrue(kullanicilar.existsById(ben.getId()));
        Cookie oturum = cerez(ben);
        hesabiSil(ben, SIFRE).andExpect(status().isOk()).andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        assertFalse(kullanicilar.existsById(ben.getId()));
        mvc.perform(get("/api/auth/me").cookie(oturum)).andExpect(status().isUnauthorized());
        assertFalse(etkinlikler.existsById(benimki.getId()));
        assertFalse(postlar.existsById(benimGonderim.getId()));
        assertFalse(aktiviteler.existsById(benimAktivitem.getId()));
        assertTrue(rotalar.findByKullaniciIdAndSilinmeZamaniIsNullOrderByOlusturulmaZamaniDesc(ben.getId()).isEmpty());
        assertFalse(Files.exists(benimFoto));

        // dostun verileri durur, içlerinde benden iz kalmaz
        assertTrue(Files.exists(baskaFoto));
        Aktivite da = aktiviteler.findById(dostAktivitesi.getId()).orElseThrow();
        assertNull(da.getGrupEtkinligi());
        assertNull(da.getRota());
        assertEquals(List.of(dost.getId()), etkinlikler.findById(dostunki.getId()).orElseThrow().getKatilimcilar().stream().map(AktiviteKatilimcisi::getKullaniciId).toList());
        assertEquals(List.of(dostMesaji.getId()), mesajlar.findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc(dostunki.getId()).stream().map(ChatMesaji::getId).toList());
        Post dg = postlar.findById(dostGonderisi.getId()).orElseThrow();
        assertEquals(1, dg.getBegeniSayisi());
        assertTrue(dg.getKatilimcilar().isEmpty());
        assertEquals(List.of(dostYorumu.getId()), dg.getYorumlar().stream().map(Yorum::getId).toList());
        assertEquals(0, takipler.countByTakipciId(dost.getId()) + takipler.countByTakipEdilenId(dost.getId()));
        mvc.perform(get("/profile").cookie(cerez(dost))).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    void odenmisSiparisKisiselBilgisizSaklanir() throws Exception {
        Kullanici k = kullanici();
        PremiumOdeme odenen = odeme(k, OdemeDurumu.BASARILI), basarisiz = odeme(k, OdemeDurumu.BASARISIZ);
        Cookie oturum = cerez(k);
        hesabiSil(k, SIFRE).andExpect(status().isOk());

        assertTrue(odemeler.existsById(odenen.getId()));
        assertFalse(odemeler.existsById(basarisiz.getId()));
        Kullanici kalan = kullanicilar.findById(k.getId()).orElseThrow();
        assertEquals("Silinen Kullanıcı", kalan.getAdSoyad());
        assertNull(kalan.getEmail());
        assertNull(kalan.getSifre());
        mvc.perform(get("/api/auth/me").cookie(oturum)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/" + k.getId() + "/profile")).andExpect(status().isNotFound());
        mvc.perform(get("/users/{ad}", kalan.getKullaniciAdi())).andExpect(status().isNotFound());
        // aynı e-posta ve kullanıcı adıyla yeniden üye olunabilir
        gonder("/api/auth/register", "{\"kullaniciAdi\":\"" + k.getKullaniciAdi() + "\",\"adSoyad\":\"A B\",\"email\":\"" + k.getEmail()
                + "\",\"sifre\":\"dogruSifre1\",\"aydinlatmaOkundu\":true,\"kosullarKabul\":true,\"onSekizYasinda\":true}").andExpect(status().isOk());
    }

    @Test
    void surenEtkinliginDuzenleyicisiBeklerTekBasinaysaBeklemez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(ben, EtkinlikDurumu.ACTIVE);
        etkinlikService.etkinligeKatil(e.getId(), dost);
        hesabiSil(ben, SIFRE).andExpect(status().isBadRequest()).andExpect(content().string(containsString("şu an sürüyor")));
        assertTrue(kullanicilar.existsById(ben.getId()));
        etkinlikService.etkinliktenAyril(e.getId(), dost);
        hesabiSil(ben, SIFRE).andExpect(status().isOk());
    }

    @Test
    void sayfalarAcilir() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(containsString("/sifremi-unuttum")));
        mvc.perform(get("/sifremi-unuttum")).andExpect(status().isOk());
        mvc.perform(get("/sifre-yenile")).andExpect(status().isOk());
        mvc.perform(get("/profile").cookie(cerez(kullanici()))).andExpect(content().string(containsString("Hesabımı sil")));
        gonder("/api/auth/hesabimi-sil", "{\"sifre\":\"x\"}").andExpect(status().isUnauthorized());
    }
}
