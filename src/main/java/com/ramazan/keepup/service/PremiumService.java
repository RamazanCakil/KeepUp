package com.ramazan.keepup.service;

import com.ramazan.keepup.config.SaticiBilgileri;
import com.ramazan.keepup.data_transfer.OdemeBaslatmaIstegi;
import com.ramazan.keepup.data_transfer.PremiumIstatistikYaniti;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Aktivite;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.OdemeDurumu;
import com.ramazan.keepup.model.PremiumOdeme;
import com.ramazan.keepup.model.ProfilBolumu;
import com.ramazan.keepup.model.ProfilTemasi;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.PremiumOdemeRepository;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** KeepUp Premium: satın alma (iyzico), profil teması ve gelişmiş istatistikler. */
@Service
@RequiredArgsConstructor
@Slf4j
public class PremiumService {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter HAFTA_BICIMI = DateTimeFormatter.ofPattern("d MMM", TR);
    private static final int HAFTA_SAYISI = 8;
    /** iyzico ödeme sayfası 30 dakika geçerli; pay bırakıp 2 saat sonra yarım kalan ödemeyi kapatırız. */
    private static final Duration ODEME_SAYFASI_SURESI = Duration.ofHours(2);
    /** Birkaç saniyelik GPS kayıtlarının hız rekoru sayılmaması için alt sınır. */
    private static final double HIZ_REKORU_ALT_KM = 1.0;

    private final KullaniciRepository kullaniciRepository;
    private final PremiumOdemeRepository premiumOdemeRepository;
    private final AktiviteRepository aktiviteRepository;
    private final IyzicoService iyzicoService;
    private final TransactionTemplate islem;
    private final DenemeSinirlayici denemeSinirlayici;
    private final SiparisEpostasi siparisEpostasi;
    private final ProfilGorunurlukService profilGorunurlukService;

    @Getter
    @Value("${keepup.premium.fiyat:1.00}")
    private BigDecimal fiyat;

    @Getter
    @Value("${keepup.premium.sure-gun:30}")
    private int sureGun;

    /**
     * Ödemeyi başlatır ve kullanıcının gideceği iyzico ödeme sayfasının adresini döndürür.
     * Üyelik burada AÇILMAZ; yalnızca iyzico ödemeyi onaylayınca sonucuIsle() içinde açılır.
     */
    public String odemeBaslat(Kullanici kullanici, OdemeBaslatmaIstegi bilgi, String ip, String istekAdresi) {
        if (!iyzicoService.isHazir()) {
            throw new HataliIstekException("Ödeme sistemi şu an kapalı.");
        }
        if (kullanici.isPremiumMu()) {
            throw new HataliIstekException("Zaten Premium üyesiniz.");
        }
        if (kullanici.getEmail() == null || kullanici.getEmail().isBlank()) {
            throw new HataliIstekException("Ödeme için hesabında bir e-posta adresi olmalı.");
        }
        PremiumOdeme odeme = premiumOdemeRepository.save(PremiumOdeme.builder()
                .kullanici(kullanici)
                .siparisNo(UUID.randomUUID().toString())
                .tutar(fiyat)
                .durum(OdemeDurumu.BEKLIYOR)
                .test(iyzicoService.isTestModu())
                .sozlesmeSurumu(SaticiBilgileri.METIN_SURUMU) // onay işareti OdemeBaslatmaIstegi içinde zorunlu
                .olusturulmaZamani(LocalDateTime.now())
                .build());
        try {
            IyzicoService.OdemeSayfasi sayfa = iyzicoService.odemeSayfasiAc(odeme, kullanici, bilgi, ip, istekAdresi);
            odeme.setToken(sayfa.token());
            premiumOdemeRepository.save(odeme);
            return sayfa.url();
        } catch (RuntimeException e) {
            log.error("Ödeme başlatılamadı, sipariş {}: {}", odeme.getSiparisNo(), e.getMessage());
            odeme.setDurum(OdemeDurumu.BASARISIZ);
            premiumOdemeRepository.save(odeme);
            throw new HataliIstekException("Ödeme sayfası açılamadı. Bilgilerini kontrol edip tekrar dene.");
        }
    }

    /**
     * Sonucu iyzico'ya sorup işler. Dönüş sayfası, webhook ve zamanlayıcı aynı metodu kullanır;
     * aynı ödeme için kaç kez çağrılırsa çağrılsın üyelik süresi bir kez eklenir.
     */
    public OdemeDurumu sonucuIsle(String token) {
        if (!premiumOdemeRepository.existsByToken(token)) {
            throw new KaynakBulunamadiException("Ödeme bulunamadı.");
        }
        IyzicoService.OdemeSonucu sonuc = iyzicoService.sonucuSorgula(token); // ağ çağrısı: kilit almadan önce
        List<Runnable> kayittanSonra = new ArrayList<>();
        OdemeDurumu yeniDurum = islem.execute(durum -> sonucuKaydet(token, sonuc, kayittanSonra));
        kayittanSonra.forEach(Runnable::run); // sipariş e-postası yalnızca kayıt kesinleşince gider
        return yeniDurum;
    }

    private OdemeDurumu sonucuKaydet(String token, IyzicoService.OdemeSonucu sonuc, List<Runnable> kayittanSonra) {
        PremiumOdeme odeme = premiumOdemeRepository.kilitleyerekBul(token)
                .orElseThrow(() -> new KaynakBulunamadiException("Ödeme bulunamadı."));
        if (odeme.getDurum() == OdemeDurumu.BASARILI) return OdemeDurumu.BASARILI;

        boolean odendi = sonuc.durum() == OdemeDurumu.BASARILI || sonuc.durum() == OdemeDurumu.INCELENIYOR;
        if (odendi && !siparisleUyusuyor(odeme, sonuc)) {
            log.error("iyzico sonucu siparişle uyuşmuyor, üyelik açılmadı. Sipariş {}, iyzico ödeme no {}", odeme.getSiparisNo(), sonuc.odemeNo());
            return OdemeDurumu.BEKLIYOR;
        }
        if (sonuc.durum() == OdemeDurumu.BASARISIZ) {
            // Reddedilen kartla aynı ödeme sayfasında yeniden denenebilir: risk incelemesinden dönmediyse
            // kaydı hemen kapatmayız, süresi geçince zamanlayıcı kapatır.
            if (odeme.getDurum() == OdemeDurumu.INCELENIYOR) odeme.setDurum(OdemeDurumu.BASARISIZ);
            return OdemeDurumu.BASARISIZ;
        }
        if (!odendi) return odeme.getDurum();

        odeme.setIyzicoOdemeNo(sonuc.odemeNo());
        odeme.setDurum(sonuc.durum());
        if (sonuc.durum() == OdemeDurumu.BASARILI) {
            Kullanici kullanici = kullaniciRepository.kilitleyerekBul(odeme.getKullanici().getId())
                    .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"));
            LocalDateTime simdi = LocalDateTime.now();
            // İki sekmede iki kez ödendiyse ikinci ödeme de boşa gitmesin: süre üst üste eklenir
            LocalDateTime baslangic = kullanici.isPremiumMu() ? kullanici.getPremiumBitis() : simdi;
            kullanici.setPremiumBitis(baslangic.plusDays(sureGun));
            odeme.setOdemeZamani(simdi);
            odeme.setGecerlilikBitisi(kullanici.getPremiumBitis());
            kayittanSonra.add(siparisEpostasi.hazirla(odeme, kullanici, sureGun));
            log.info("Premium ödemesi alındı, sipariş {}, iyzico ödeme no {}", odeme.getSiparisNo(), sonuc.odemeNo());
        }
        return odeme.getDurum();
    }

    private static boolean siparisleUyusuyor(PremiumOdeme odeme, IyzicoService.OdemeSonucu sonuc) {
        return odeme.getSiparisNo().equals(sonuc.siparisNo())
                && sonuc.tutar() != null && odeme.getTutar().compareTo(sonuc.tutar()) == 0
                && "TRY".equals(sonuc.paraBirimi());
    }

    /** Kullanıcı ödedikten sonra tarayıcıyı kapattıysa sonucu biz sorarız (OdemeZamanlayici çağırır). */
    public void bekleyenleriKontrolEt() {
        if (!iyzicoService.isHazir()) return;
        LocalDateTime simdi = LocalDateTime.now();
        for (PremiumOdeme odeme : premiumOdemeRepository.findByDurumInAndTokenIsNotNullAndOlusturulmaZamaniBefore(
                List.of(OdemeDurumu.BEKLIYOR, OdemeDurumu.INCELENIYOR), simdi.minusMinutes(3))) {
            try {
                OdemeDurumu sonuc = sonucuIsle(odeme.getToken());
                boolean sayfaKapandi = odeme.getOlusturulmaZamani().isBefore(simdi.minus(ODEME_SAYFASI_SURESI));
                if (sayfaKapandi && (sonuc == OdemeDurumu.BEKLIYOR || sonuc == OdemeDurumu.BASARISIZ)) {
                    islem.executeWithoutResult(d -> premiumOdemeRepository.kilitleyerekBul(odeme.getToken())
                            .filter(o -> o.getDurum() == OdemeDurumu.BEKLIYOR)
                            .ifPresent(o -> o.setDurum(OdemeDurumu.BASARISIZ)));
                }
            } catch (RuntimeException e) {
                log.warn("Ödeme sonucu sorgulanamadı, sipariş {}: {}", odeme.getSiparisNo(), e.getMessage());
            }
        }
    }

    /**
     * Uygulamadaki ödeme penceresi kapanınca çağrılır: son açılan ödemenin sonucunu iyzico'ya sorar.
     * Pencere, dönüş sayfası yüklenmeden kapatılsa bile ödenen üyelik hemen açılır.
     */
    public OdemeDurumu sonOdemeyiKontrolEt(Kullanici kullanici) {
        String anahtar = "odeme-kontrol:" + kullanici.getId();
        denemeSinirlayici.kontrolEt(anahtar, 30);
        denemeSinirlayici.say(anahtar, Duration.ofMinutes(10));
        PremiumOdeme odeme = premiumOdemeRepository.findFirstByKullaniciIdAndTokenIsNotNullOrderByIdDesc(kullanici.getId())
                .orElseThrow(() -> new KaynakBulunamadiException("Ödeme bulunamadı."));
        if (odeme.getDurum() == OdemeDurumu.BASARILI || odeme.getDurum() == OdemeDurumu.BASARISIZ) return odeme.getDurum();
        try {
            return sonucuIsle(odeme.getToken());
        } catch (RuntimeException e) {
            log.warn("Ödeme sonucu sorgulanamadı, sipariş {}: {}", odeme.getSiparisNo(), e.getMessage());
            return odeme.getDurum(); // zamanlayıcı yeniden soracak
        }
    }

    /** Kullanıcının tamamlanan ve incelemedeki ödemeleri. */
    public List<PremiumOdeme> getOdemeler(Kullanici kullanici) {
        if (kullanici == null) return List.of();
        return premiumOdemeRepository.findByKullaniciIdAndDurumInOrderByOlusturulmaZamaniDesc(
                kullanici.getId(), List.of(OdemeDurumu.BASARILI, OdemeDurumu.INCELENIYOR));
    }

    @Transactional
    public void temaSec(Kullanici kullanici, ProfilTemasi tema) {
        premiumGerekli(kullanici);
        Kullanici kayitli = kullaniciRepository.findById(kullanici.getId())
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"));
        kayitli.setProfilTemasi(tema);
        kullaniciRepository.save(kayitli);
    }

    public void premiumGerekli(Kullanici kullanici) {
        if (!kullanici.isPremiumMu()) {
            throw new ErisimEngellendiException("Bu özellik KeepUp Premium üyelerine özel.");
        }
    }

    /** Bir profildeki istatistikler; sahibi Premium değilse ya da bakan kişiye açmadıysa null. Bakanın Premium olması gerekmez. */
    public PremiumIstatistikYaniti getProfilIstatistikleri(Kullanici sahip, Kullanici bakan) {
        return sahip.isPremiumMu() && profilGorunurlukService.gorebilirMi(ProfilBolumu.STATISTICS, sahip, bakan) ? getIstatistikler(sahip) : null;
    }

    public PremiumIstatistikYaniti getIstatistikler(Kullanici kullanici) {
        List<Aktivite> aktiviteler = aktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc(kullanici.getId());
        LocalDate bugun = LocalDate.now();
        LocalDate buPazartesi = bugun.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        double[] haftalikKm = new double[HAFTA_SAYISI];
        for (int i = 0; i < HAFTA_SAYISI; i++) {
            LocalDate baslangic = buPazartesi.minusWeeks(HAFTA_SAYISI - 1L - i);
            haftalikKm[i] = toplamKm(aktiviteler, baslangic, baslangic.plusWeeks(1));
        }
        int enYuksek = 0;
        for (int i = 1; i < HAFTA_SAYISI; i++) {
            if (haftalikKm[i] > haftalikKm[enYuksek]) enYuksek = i;
        }
        List<PremiumIstatistikYaniti.Hafta> haftalar = new ArrayList<>();
        for (int i = 0; i < HAFTA_SAYISI; i++) {
            haftalar.add(PremiumIstatistikYaniti.Hafta.builder()
                    .etiket(buPazartesi.minusWeeks(HAFTA_SAYISI - 1L - i).format(HAFTA_BICIMI))
                    .km(yuvarla(haftalikKm[i]))
                    .yuzde(haftalikKm[enYuksek] > 0 ? (int) Math.round(haftalikKm[i] / haftalikKm[enYuksek] * 100) : 0)
                    .etiketGoster(haftalikKm[i] > 0 && (i == enYuksek || i == HAFTA_SAYISI - 1))
                    .build());
        }

        LocalDate ayBasi = YearMonth.from(bugun).atDay(1);
        double enUzunKm = aktiviteler.stream().mapToDouble(PremiumService::km).max().orElse(0);
        int enUzunSaniye = aktiviteler.stream().mapToInt(PremiumService::saniye).max().orElse(0);
        double enHizli = aktiviteler.stream()
                .filter(a -> km(a) >= HIZ_REKORU_ALT_KM && saniye(a) > 0)
                .mapToDouble(a -> km(a) / (saniye(a) / 3600.0))
                .max().orElse(0);

        return PremiumIstatistikYaniti.builder()
                .haftalar(haftalar)
                .buAyKm(yuvarla(toplamKm(aktiviteler, ayBasi, ayBasi.plusMonths(1))))
                .gecenAyKm(yuvarla(toplamKm(aktiviteler, ayBasi.minusMonths(1), ayBasi)))
                .enUzunMesafeKm(yuvarla(enUzunKm))
                .enUzunSure(enUzunSaniye > 0 ? sureMetni(enUzunSaniye) : "-")
                .enYuksekOrtHiz(enHizli > 0 ? String.format(TR, "%.1f km/sa", enHizli) : "-")
                .build();
    }

    /** baslangic dahil, bitis hariç tamamlanan aktivitelerin toplam mesafesi. */
    private static double toplamKm(List<Aktivite> aktiviteler, LocalDate baslangic, LocalDate bitis) {
        return aktiviteler.stream()
                .filter(a -> a.getTamamlanmaZamani() != null)
                .filter(a -> {
                    LocalDate gun = a.getTamamlanmaZamani().toLocalDate();
                    return !gun.isBefore(baslangic) && gun.isBefore(bitis);
                })
                .mapToDouble(PremiumService::km).sum();
    }

    private static double km(Aktivite a) {
        return a.getMesafeKm() != null ? a.getMesafeKm() : 0;
    }

    private static int saniye(Aktivite a) {
        if (a.getSureSaniye() != null) return a.getSureSaniye();
        return a.getSureDakika() != null ? a.getSureDakika() * 60 : 0;
    }

    private static String sureMetni(int saniye) {
        int saat = saniye / 3600, dakika = (saniye % 3600) / 60;
        if (saat > 0) return saat + " sa " + dakika + " dk";
        return dakika > 0 ? dakika + " dk" : saniye + " sn";
    }

    private static double yuvarla(double deger) {
        return Math.round(deger * 10) / 10.0;
    }
}
