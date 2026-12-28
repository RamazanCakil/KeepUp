package com.ramazan.keepup;

import com.ramazan.keepup.config.EskiVeriDuzeltici;
import com.ramazan.keepup.data_transfer.OdemeBaslatmaIstegi;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.PremiumOdemeRepository;
import com.ramazan.keepup.service.EpostaService;
import com.ramazan.keepup.service.GpxService;
import com.ramazan.keepup.service.IyzicoService;
import com.ramazan.keepup.service.PremiumService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest
class PremiumServiceTests {

    @Autowired PremiumService premiumService;
    @Autowired GpxService gpxService;
    @Autowired KullaniciRepository kullaniciRepository;
    @Autowired PremiumOdemeRepository odemeRepository;
    @Autowired EskiVeriDuzeltici eskiVeriDuzeltici;
    @Autowired PasswordEncoder sifreKodlayici;
    @MockitoBean IyzicoService iyzico;
    @MockitoBean EpostaService eposta;

    @BeforeEach
    void iyzicoAcik() {
        when(iyzico.isHazir()).thenReturn(true);
        when(iyzico.odemeSayfasiAc(any(), any(), any(), any(), any()))
                .thenAnswer(c -> new IyzicoService.OdemeSayfasi(UUID.randomUUID().toString(), "https://iyzico/odeme"));
    }

    private Kullanici kullanici(LocalDateTime premiumBitis) {
        String ad = "t" + UUID.randomUUID().toString().substring(0, 12);
        return kullaniciRepository.save(Kullanici.builder()
                .kullaniciAdi(ad).adSoyad("Test").email(ad + "@test.com").premiumBitis(premiumBitis).build());
    }

    private PremiumOdeme odemeBaslat(Kullanici k) {
        long onceki = odemeRepository.count();
        assertEquals("https://iyzico/odeme", premiumService.odemeBaslat(k, new OdemeBaslatmaIstegi(), "1.2.3.4", null));
        assertEquals(onceki + 1, odemeRepository.count());
        return odemeRepository.findAll().getLast();
    }

    private void iyzicoYaniti(PremiumOdeme o, OdemeDurumu durum, String siparisNo, String tutar) {
        when(iyzico.sonucuSorgula(o.getToken()))
                .thenReturn(new IyzicoService.OdemeSonucu(durum, "987", siparisNo, new BigDecimal(tutar), "TRY"));
    }

    private Kullanici tazele(Kullanici k) {
        return kullaniciRepository.findById(k.getId()).orElseThrow();
    }

    @Test
    void odemeBaslatmakUyelikAcmazOnayAcar() {
        Kullanici k = kullanici(null);
        PremiumOdeme o = odemeBaslat(k);
        assertFalse(tazele(k).isPremiumMu());

        iyzicoYaniti(o, OdemeDurumu.BASARILI, o.getSiparisNo(), "1.0");
        assertEquals(OdemeDurumu.BASARILI, premiumService.sonucuIsle(o.getToken()));
        LocalDateTime bitis = tazele(k).getPremiumBitis();
        assertTrue(bitis.isAfter(LocalDateTime.now().plusDays(29)) && bitis.isBefore(LocalDateTime.now().plusDays(31)));
        assertEquals("987", premiumService.getOdemeler(k).getFirst().getIyzicoOdemeNo());
        assertThrows(HataliIstekException.class, () -> premiumService.odemeBaslat(tazele(k), new OdemeBaslatmaIstegi(), null, null));
    }

    @Test
    void ayniOdemeAyniAndaIkiKezBildirilseBileSureBirKezEklenir() {
        Kullanici k = kullanici(null);
        PremiumOdeme o = odemeBaslat(k);
        iyzicoYaniti(o, OdemeDurumu.BASARILI, o.getSiparisNo(), "1");
        CompletableFuture<?>[] isler = new CompletableFuture<?>[8];
        for (int i = 0; i < isler.length; i++) isler[i] = CompletableFuture.runAsync(() -> premiumService.sonucuIsle(o.getToken()));
        CompletableFuture.allOf(isler).join();
        assertTrue(tazele(k).getPremiumBitis().isBefore(LocalDateTime.now().plusDays(31)));
        // sipariş onayı da bir kez gider ve sözleşmenin kopyasını taşır
        verify(eposta, times(1)).gonder(eq(k.getEmail()), any(),
                argThat(m -> m.contains(o.getSiparisNo()) && m.contains("1,00 TL") && m.contains("14 gün") && !m.contains("null")));
    }

    @Test
    void ikiAyriOdemeninSuresiUstUsteEklenir() {
        Kullanici k = kullanici(null);
        PremiumOdeme o1 = odemeBaslat(k), o2 = odemeBaslat(k);
        for (PremiumOdeme o : new PremiumOdeme[]{o1, o2}) {
            iyzicoYaniti(o, OdemeDurumu.BASARILI, o.getSiparisNo(), "1");
            premiumService.sonucuIsle(o.getToken());
        }
        assertTrue(tazele(k).getPremiumBitis().isAfter(LocalDateTime.now().plusDays(59)));
    }

    @Test
    void reddedilenUyusmayanVeIncelenenOdemeUyelikAcmaz() {
        Kullanici k = kullanici(null);
        PremiumOdeme o = odemeBaslat(k);
        iyzicoYaniti(o, OdemeDurumu.BASARILI, "baska-siparis", "1");
        assertEquals(OdemeDurumu.BEKLIYOR, premiumService.sonucuIsle(o.getToken()));
        iyzicoYaniti(o, OdemeDurumu.BASARILI, o.getSiparisNo(), "0.5");
        assertEquals(OdemeDurumu.BEKLIYOR, premiumService.sonucuIsle(o.getToken()));
        iyzicoYaniti(o, OdemeDurumu.BASARISIZ, o.getSiparisNo(), "1");
        assertEquals(OdemeDurumu.BASARISIZ, premiumService.sonucuIsle(o.getToken()));
        iyzicoYaniti(o, OdemeDurumu.INCELENIYOR, o.getSiparisNo(), "1");
        assertEquals(OdemeDurumu.INCELENIYOR, premiumService.sonucuIsle(o.getToken()));
        assertFalse(tazele(k).isPremiumMu());
        assertThrows(KaynakBulunamadiException.class, () -> premiumService.sonucuIsle("uydurma-token"));

        // aynı sayfada ikinci denemede ödendi / inceleme olumlu bitti
        iyzicoYaniti(o, OdemeDurumu.BASARILI, o.getSiparisNo(), "1");
        premiumService.sonucuIsle(o.getToken());
        assertTrue(tazele(k).isPremiumMu());
    }

    @Test
    void zamanlayiciKapananTarayiciyiTamamlarVeYarimKalaniKapatir() {
        Kullanici odeyen = kullanici(null), vazgecen = kullanici(null);
        PremiumOdeme o1 = odemeBaslat(odeyen), o2 = odemeBaslat(vazgecen);
        o1.setOlusturulmaZamani(LocalDateTime.now().minusMinutes(10));
        o2.setOlusturulmaZamani(LocalDateTime.now().minusHours(3));
        odemeRepository.save(o1);
        odemeRepository.save(o2);
        iyzicoYaniti(o1, OdemeDurumu.BASARILI, o1.getSiparisNo(), "1");
        iyzicoYaniti(o2, OdemeDurumu.BEKLIYOR, null, "0");
        premiumService.bekleyenleriKontrolEt();
        assertTrue(tazele(odeyen).isPremiumMu());
        assertEquals(OdemeDurumu.BASARISIZ, odemeRepository.findById(o2.getId()).orElseThrow().getDurum());
    }

    @Test
    void suresiBitenUyeTemaSecemez() {
        Kullanici k = kullanici(LocalDateTime.now().minusMinutes(1));
        k.setProfilTemasi(ProfilTemasi.GECE);
        assertEquals(ProfilTemasi.ZUMRUT, k.getAktifTema());
        assertThrows(ErisimEngellendiException.class, () -> premiumService.temaSec(k, ProfilTemasi.ALTIN));
    }

    @Test
    void eskiOrnekSifreKapatilir() {
        kullaniciRepository.save(Kullanici.builder().kullaniciAdi("ramazan").adSoyad("Örnek")
                .sifre(sifreKodlayici.encode("keepup123")).build());
        eskiVeriDuzeltici.run(null);
        assertFalse(sifreKodlayici.matches("keepup123", kullaniciRepository.findByKullaniciAdi("ramazan").orElseThrow().getSifre()));
    }

    @Test
    void gpxBasligiKacislarVeTumNoktalariYazar() {
        String gpx = new String(gpxService.rotadanGpx(Rota.builder().baslik("Sahil & <Orman>")
                .rotaKoordinatlariJson("[[41.1850,28.9850],[-41.2, 29]]").build()), StandardCharsets.UTF_8);
        assertTrue(gpx.contains("Sahil &amp; &lt;Orman"));
        assertTrue(gpx.contains("lat=\"41.1850\" lon=\"28.9850\""));
        assertTrue(gpx.contains("lat=\"-41.2\" lon=\"29\""));
    }

    /** Uygulamadaki ödeme penceresi dönüş sayfası açılmadan kapansa bile üyelik açılır. */
    @Test
    void uygulamaSonOdemeyiSorarVeUyelikAcilir() {
        Kullanici k = kullanici(null), baskasi = kullanici(null);
        assertThrows(KaynakBulunamadiException.class, () -> premiumService.sonOdemeyiKontrolEt(k));
        PremiumOdeme o = odemeBaslat(k);
        iyzicoYaniti(o, OdemeDurumu.BEKLIYOR, o.getSiparisNo(), "1");
        assertEquals(OdemeDurumu.BEKLIYOR, premiumService.sonOdemeyiKontrolEt(k));
        assertFalse(tazele(k).isPremiumMu());
        when(iyzico.sonucuSorgula(o.getToken())).thenThrow(new IllegalStateException("ağ hatası"));
        assertEquals(OdemeDurumu.BEKLIYOR, premiumService.sonOdemeyiKontrolEt(k));

        org.mockito.Mockito.doReturn(new IyzicoService.OdemeSonucu(OdemeDurumu.BASARILI, "987", o.getSiparisNo(), BigDecimal.ONE, "TRY"))
                .when(iyzico).sonucuSorgula(o.getToken());
        assertEquals(OdemeDurumu.BASARILI, premiumService.sonOdemeyiKontrolEt(k));
        LocalDateTime bitis = tazele(k).getPremiumBitis();
        assertEquals(OdemeDurumu.BASARILI, premiumService.sonOdemeyiKontrolEt(k)); // ikinci soruş süre eklemez
        assertEquals(bitis, tazele(k).getPremiumBitis());
        assertThrows(KaynakBulunamadiException.class, () -> premiumService.sonOdemeyiKontrolEt(baskasi));
    }
}
