package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.AcilGecmisiYaniti;
import com.ramazan.keepup.data_transfer.GuvenlikYaniti;
import com.ramazan.keepup.data_transfer.IzlenenKonumYaniti;
import com.ramazan.keepup.data_transfer.KonumGuncellemeIstegi;
import com.ramazan.keepup.data_transfer.KonumIstegi;
import com.ramazan.keepup.exception.CokFazlaIstekException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Canlı takip sırasındaki güvenlik özellikleri: gruba acil durum uyarısı, konumu üye olmayan bir yakına bağlantıyla
 * gösterme ve gruptan uzaklaşma uyarısı. KeepUp yardım çağırmaz; uyarıyı yalnızca grup ve bağlantıyı açanlar görür.
 */
@Service
@RequiredArgsConstructor
public class GuvenlikService {

    /** Kapatılmayan uyarı bu süre sonunda silinir; gizlilik metninde de yazar. */
    public static final int UYARI_SAATI = 24;
    private static final int BILDIRIM_SINIRI = 5; // aynı kişi saatte en çok bu kadar uyarı bildirimi yollar, uyarının kendisi hep açılır
    private static final SecureRandom RASTGELE = new SecureRandom();

    private final AcilDurumRepository acilDurumRepository;
    private final AcilDurumGorenRepository acilDurumGorenRepository;
    private final AcilNoktaRepository acilNoktaRepository;
    private final AcilNoktaGizleyenRepository acilNoktaGizleyenRepository;
    private final KonumPaylasimiRepository konumPaylasimiRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final AktiviteRepository aktiviteRepository;
    private final KullaniciRepository kullaniciRepository;
    private final ChatService chatService;
    private final CanliKonumService canliKonumService;
    private final EngellemeService engellemeService;
    private final BildirimService bildirimService;
    private final UzaklasmaTakibi uzaklasmaTakibi;
    private final DenemeSinirlayici denemeSinirlayici;

    @Transactional(readOnly = true)
    public GuvenlikYaniti getDurum(Long etkinlikId, Kullanici ben) {
        GrupEtkinligi etkinlik = chatService.katilimciGerekli(etkinlikId, ben);
        Set<Long> gizliler = engellemeService.gizliIdler(ben);
        String yol = konumPaylasimiRepository.findByEtkinlikIdAndKullaniciId(etkinlikId, ben.getId())
                .filter(this::paylasimAcikMi).map(GuvenlikService::yol).orElse(null);
        int gorebilecekler = (int) uyeler(etkinlik).stream().filter(id -> !id.equals(ben.getId()) && !gizliler.contains(id)).count();
        return new GuvenlikYaniti(acilDurumlar(etkinlik, ben, gizliler), uzaklasanlar(etkinlik, ben), gorebilecekler, yol);
    }

    // ---------------- Acil durum ----------------

    /** Uyarıyı açar; zaten açıksa yalnızca konumunu yeniler. Konum gelmediyse canlı takipteki son konum kullanılır. */
    @Transactional
    public void acilDurumBildir(Long etkinlikId, Kullanici ben, KonumIstegi konum) {
        GrupEtkinligi etkinlik = kilitliKatilimci(etkinlikId, ben);
        LocalDateTime simdi = LocalDateTime.now();
        AcilDurum acil = acilDurumRepository.findByEtkinlikIdAndKullaniciId(etkinlikId, ben.getId()).orElse(null);
        if (acil != null && acil.getZaman().isBefore(uyariSiniri())) {
            acilDurumRepository.delete(acil);
            acilDurumRepository.flush();
            acilNoktaRepository.kapat(etkinlikId, ben.getId(), simdi);
            acil = null;
        }
        boolean yeni = acil == null;
        if (yeni) {
            if (etkinlik.getDurum() != EtkinlikDurumu.ACTIVE) {
                throw new HataliIstekException("Etkinlik şu an sürmüyor, gruba uyarı gönderilemez. Acil durumda 112'yi ara.");
            }
            acil = AcilDurum.builder().etkinlik(etkinlik).kullanici(kullaniciRepository.getReferenceById(ben.getId())).zaman(simdi).build();
        }
        if (konum != null && konum.lat() != null && konum.lng() != null) {
            acil.setLat(konum.lat());
            acil.setLng(konum.lng());
            acil.setKonumZamani(simdi);
        } else if (acil.getKonumZamani() == null) {
            KonumGuncellemeIstegi son = canliKonumService.getSonKonum(etkinlikId, ben.getId()).orElse(null);
            if (son != null) {
                acil.setLat(son.getLat());
                acil.setLng(son.getLng());
                acil.setKonumZamani(son.getZamanDamgasi());
            }
        }
        if (acil.getIlkLat() == null) {
            acil.setIlkLat(acil.getLat());
            acil.setIlkLng(acil.getLng());
        }
        acilDurumRepository.save(acil);
        basilanYeriKaydet(acil);
        if (yeni) paylasimAc(etkinlik, ben); // yakınlarına yazılacak mesajdaki bağlantı canlı konumu göstersin
        if (yeni && bildirimGonderilsinMi(ben)) bildirimService.acilDurum(etkinlikId, ben.getId());
    }

    /** Uyarı ilk açıldığında yazılır, sonra yalnızca eksik konumu tamamlanır: kişi hareket etse de basılan yer değişmez. */
    private void basilanYeriKaydet(AcilDurum acil) {
        Long etkinlikId = acil.getEtkinlik().getId(), kullaniciId = acil.getKullanici().getId();
        if (!acilNoktaRepository.existsByEtkinlikIdAndKullaniciIdAndKapanmaZamaniIsNull(etkinlikId, kullaniciId)) {
            acilNoktaRepository.save(AcilNokta.builder().etkinlik(acil.getEtkinlik()).kullanici(acil.getKullanici())
                    .lat(acil.getIlkLat()).lng(acil.getIlkLng()).zaman(acil.getZaman()).build());
        } else if (acil.getIlkLat() != null) {
            acilNoktaRepository.konumuTamamla(etkinlikId, kullaniciId, acil.getIlkLat(), acil.getIlkLng());
        }
    }

    /** Uyarıyı veren "iyiyim" deyince: canlı konumu silinir, gruba haber verilir. Düğmeye bastığı yer kayıtta kalır. */
    @Transactional
    public void acilDurumuKapat(Long etkinlikId, Kullanici ben) {
        chatService.katilimciGerekli(etkinlikId, ben);
        if (acilDurumRepository.kapat(etkinlikId, ben.getId()) == 0) return;
        acilNoktaRepository.kapat(etkinlikId, ben.getId(), LocalDateTime.now());
        // Aktivitesini bitirmişse bağlantıyı açık tutan yalnızca uyarıydı
        if (aktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId(etkinlikId, ben.getId())) konumPaylasimiRepository.durdur(etkinlikId, ben.getId());
        bildirimService.acilDurumBitti(etkinlikId, ben.getId());
    }

    @Transactional
    public void acilDurumuGordum(Long etkinlikId, Long acilId, Kullanici ben) {
        gorduYaz(etkinlikId, acilId, ben, false);
    }

    /** Uyarı açık kalsa da üyenin kendi ekranından kalkar. Uyarıyı veren onu "gördü" olarak görür; uyarı ve basılan yer silinmez. */
    @Transactional
    public void acilDurumuGizle(Long etkinlikId, Long acilId, Kullanici ben) {
        gorduYaz(etkinlikId, acilId, ben, true);
    }

    private void gorduYaz(Long etkinlikId, Long acilId, Kullanici ben, boolean gizle) {
        GrupEtkinligi etkinlik = kilitliKatilimci(etkinlikId, ben); // iki kez basılırsa ikincisi bekler
        AcilDurum acil = acilDurumRepository.findById(acilId)
                .filter(a -> a.getEtkinlik().getId().equals(etkinlikId) && gorunurMu(a, etkinlik, engellemeService.gizliIdler(ben)))
                .orElseThrow(() -> new KaynakBulunamadiException("Bu uyarı kapatılmış."));
        if (acil.getKullanici().getId().equals(ben.getId())) return;
        AcilDurumGoren goren = acilDurumGorenRepository.findByAcilDurumIdAndKullaniciId(acilId, ben.getId())
                .orElseGet(() -> AcilDurumGoren.builder().acilDurum(acil).kullanici(kullaniciRepository.getReferenceById(ben.getId())).build());
        if (gizle && goren.getGizlemeZamani() == null) goren.setGizlemeZamani(LocalDateTime.now());
        acilDurumGorenRepository.save(goren);
    }

    /** Uyarısı açık olanın canlı takipten gelen konumu uyarıda da güncel kalsın. */
    @Transactional
    public void acilKonumunuTazele(Long etkinlikId, Kullanici ben, Double lat, Double lng) {
        LocalDateTime simdi = LocalDateTime.now();
        if (acilDurumRepository.konumuTazele(etkinlikId, ben.getId(), lat, lng, simdi, simdi.minusSeconds(10)) > 0) {
            acilNoktaRepository.konumuTamamla(etkinlikId, ben.getId(), lat, lng);
        }
    }

    /** Katıldığı bütün etkinliklerdeki açık uyarılar (kendi ekranından kaldırdıkları hariç): hangi sayfada olursa olsun üstte görünür. */
    @Transactional(readOnly = true)
    public List<GuvenlikYaniti.AcilOzet> getAcikUyarilar(Kullanici ben) {
        List<AcilDurum> uyarilar = acilDurumRepository.gruplarindakiler(ben.getId(), uyariSiniri());
        if (uyarilar.isEmpty()) return List.of();
        Set<Long> gizliler = engellemeService.gizliIdler(ben);
        Set<Long> gizledikleri = acilDurumGorenRepository.gizledikleri(ben.getId(), uyarilar.stream().map(AcilDurum::getId).toList());
        return uyarilar.stream().filter(a -> gorunurMu(a, a.getEtkinlik(), gizliler) && !gizledikleri.contains(a.getId()))
                .map(a -> new GuvenlikYaniti.AcilOzet(a.getId(), a.getEtkinlik().getId(), a.getEtkinlik().getBaslik(), a.getKullanici().getAdSoyad(),
                        a.getKullanici().getId().equals(ben.getId()))).toList();
    }

    private List<GuvenlikYaniti.Acil> acilDurumlar(GrupEtkinligi etkinlik, Kullanici ben, Set<Long> gizliler) {
        List<AcilDurum> acik = acilDurumRepository.etkinliktekiler(etkinlik.getId(), uyariSiniri()).stream()
                .filter(a -> gorunurMu(a, etkinlik, gizliler)).toList();
        if (acik.isEmpty()) return List.of();
        Set<Long> gizledikleri = acilDurumGorenRepository.gizledikleri(ben.getId(), acik.stream().map(AcilDurum::getId).toList());
        Map<Long, List<Kullanici>> gorenler = acilDurumGorenRepository.gorenler(acik.stream().map(AcilDurum::getId).toList()).stream()
                .collect(Collectors.groupingBy(g -> g.getAcilDurum().getId(), Collectors.mapping(AcilDurumGoren::getKullanici, Collectors.toList())));
        return acik.stream().map(a -> {
            List<Kullanici> g = gorenler.getOrDefault(a.getId(), List.of());
            return new GuvenlikYaniti.Acil(a.getId(), a.getKullanici().getId(), a.getKullanici().getAdSoyad(), a.getKullanici().getId().equals(ben.getId()),
                    a.getLat(), a.getLng(), yas(a.getKonumZamani()), yas(a.getZaman()), g.stream().anyMatch(k -> k.getId().equals(ben.getId())),
                    g.stream().filter(k -> !gizliler.contains(k.getId())).map(Kullanici::getAdSoyad).toList(),
                    a.getIlkLat(), a.getIlkLng(), gizledikleri.contains(a.getId()));
        }).toList();
    }

    // ---------------- Düğmeye basılan yerler (bildirimden açılan sayfa) ----------------

    @Transactional(readOnly = true)
    public AcilGecmisiYaniti getAcilGecmisi(Long etkinlikId, Kullanici ben) {
        GrupEtkinligi etkinlik = chatService.katilimciGerekli(etkinlikId, ben);
        Set<Long> gizliler = engellemeService.gizliIdler(ben);
        Map<Long, GuvenlikYaniti.Acil> aciklar = acilDurumlar(etkinlik, ben, gizliler).stream()
                .collect(Collectors.toMap(GuvenlikYaniti.Acil::kullaniciId, a -> a));
        return new AcilGecmisiYaniti(etkinlikId, etkinlik.getBaslik(), kayitlarSilinebilirMi(etkinlik, ben),
                gorunenKayitlar(etkinlik, ben, gizliler).stream().map(n -> new AcilGecmisiYaniti.Kayit(n.getId(), n.getKullanici().getAdSoyad(),
                        n.getKullanici().getId().equals(ben.getId()), n.getLat(), n.getLng(), n.getZaman(),
                        n.getKapanmaZamani() == null ? aciklar.get(n.getKullanici().getId()) : null)).toList());
    }

    /** Uyarıyı veren silerse kayıt herkesten, başkası silerse yalnızca kendi listesinden kalkar. Bildirimleri de onunla gider. */
    @Transactional
    public void acilKaydiniSil(Long etkinlikId, Long noktaId, Kullanici ben) {
        GrupEtkinligi etkinlik = kilitliKatilimci(etkinlikId, ben);
        Set<Long> gizliler = engellemeService.gizliIdler(ben);
        AcilNokta nokta = gorunenKayitlar(etkinlik, ben, gizliler).stream().filter(n -> n.getId().equals(noktaId)).findFirst()
                .orElseThrow(() -> new KaynakBulunamadiException("Bu kayıt silinmiş."));
        if (!kayitlarSilinebilirMi(etkinlik, ben)) throw new HataliIstekException("Acil durum kaydı aktivite bitince silinebilir.");
        Long verenId = nokta.getKullanici().getId();
        boolean benim = verenId.equals(ben.getId());
        AcilDurum acik = nokta.getKapanmaZamani() != null ? null : acilDurumRepository.findByEtkinlikIdAndKullaniciId(etkinlikId, verenId)
                .filter(a -> a.getZaman().isAfter(uyariSiniri())).orElse(null);
        if (benim) {
            if (acik != null) throw new HataliIstekException("Uyarın hâlâ açık. Önce uyarını kapat, sonra kaydı silebilirsin.");
            acilNoktaRepository.delete(nokta);
        } else {
            if (acik != null) gorduYaz(etkinlikId, acik.getId(), ben, true);
            acilNoktaGizleyenRepository.save(AcilNoktaGizleyen.builder().nokta(nokta).kullanici(kullaniciRepository.getReferenceById(ben.getId())).build());
        }
        // Aynı kişinin bu etkinlikte başka kaydı duruyorsa bildirimleri de dursun
        if (gorunenKayitlar(etkinlik, ben, gizliler).stream().noneMatch(n -> !n.getId().equals(noktaId) && n.getKullanici().getId().equals(verenId))) {
            bildirimService.acilBildirimleriniSil(etkinlikId, verenId, benim ? null : ben.getId());
        }
    }

    private List<AcilNokta> gorunenKayitlar(GrupEtkinligi etkinlik, Kullanici ben, Set<Long> gizliler) {
        LocalDateTime sinir = kayitSiniri();
        return acilNoktaRepository.gorunenler(etkinlik.getId(), ben.getId()).stream()
                .filter(n -> n.getZaman().isAfter(sinir) && !gizliler.contains(n.getKullanici().getId()) && etkinlik.katilimciMi(n.getKullanici())).toList();
    }

    /** Etkinlik kapandıysa ya da üye kendi aktivitesini bitirdiyse */
    private boolean kayitlarSilinebilirMi(GrupEtkinligi etkinlik, Kullanici ben) {
        return etkinlik.kapandiMi() || aktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId(etkinlik.getId(), ben.getId());
    }

    private static boolean gorunurMu(AcilDurum a, GrupEtkinligi etkinlik, Set<Long> gizliler) {
        return a.getZaman().isAfter(uyariSiniri()) && !gizliler.contains(a.getKullanici().getId()) && etkinlik.katilimciMi(a.getKullanici());
    }

    private boolean bildirimGonderilsinMi(Kullanici ben) {
        String anahtar = "acil:" + ben.getId();
        try {
            denemeSinirlayici.kontrolEt(anahtar, BILDIRIM_SINIRI);
        } catch (CokFazlaIstekException e) {
            return false;
        }
        denemeSinirlayici.say(anahtar, Duration.ofHours(1));
        return true;
    }

    // ---------------- Yakınla konum paylaşma ----------------

    /** Bağlantıyı açar ve adresini döndürür; zaten açıksa aynısı döner. */
    @Transactional
    public String paylasimBaslat(Long etkinlikId, Kullanici ben) {
        GrupEtkinligi etkinlik = kilitliKatilimci(etkinlikId, ben);
        boolean uyariAcik = acilDurumRepository.existsByEtkinlikIdAndKullaniciIdAndZamanAfter(etkinlikId, ben.getId(), uyariSiniri());
        if (uyariAcik || konumPaylasimiRepository.findByEtkinlikIdAndKullaniciId(etkinlikId, ben.getId()).filter(this::paylasimAcikMi).isPresent()) {
            return yol(paylasimAc(etkinlik, ben));
        }
        if (etkinlik.getDurum() != EtkinlikDurumu.ACTIVE) throw new HataliIstekException("Konumunu yalnızca etkinlik sürerken paylaşabilirsin.");
        if (aktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId(etkinlikId, ben.getId())) {
            throw new HataliIstekException("Aktiviteni bitirdin, artık paylaşılacak canlı konumun yok.");
        }
        return yol(paylasimAc(etkinlik, ben));
    }

    /** Açık bağlantı varsa onu, yoksa yenisini döndürür. */
    private KonumPaylasimi paylasimAc(GrupEtkinligi etkinlik, Kullanici ben) {
        return konumPaylasimiRepository.findByEtkinlikIdAndKullaniciId(etkinlik.getId(), ben.getId()).orElseGet(() -> {
            byte[] bayt = new byte[32];
            RASTGELE.nextBytes(bayt);
            return konumPaylasimiRepository.save(KonumPaylasimi.builder().etkinlik(etkinlik).kullanici(kullaniciRepository.getReferenceById(ben.getId()))
                    .anahtar(Base64.getUrlEncoder().withoutPadding().encodeToString(bayt)).olusturulmaZamani(LocalDateTime.now()).build());
        });
    }

    @Transactional
    public void paylasimDurdur(Long etkinlikId, Kullanici ben) {
        konumPaylasimiRepository.durdur(etkinlikId, ben.getId());
    }

    /** Bağlantıyı açan herkes için; giriş gerekmez. Paylaşım bittiyse bağlantının bir zamanlar geçerli olduğu da söylenmez. */
    @Transactional(readOnly = true)
    public IzlenenKonumYaniti izle(String anahtar) {
        KonumPaylasimi p = konumPaylasimiRepository.anahtarlaBul(anahtar)
                .filter(x -> x.getKullanici().getAskiyaAlinmaZamani() == null && paylasimAcikMi(x))
                .orElseThrow(() -> new KaynakBulunamadiException("Paylaşım sona ermiş ya da bağlantı hatalı."));
        Long etkinlikId = p.getEtkinlik().getId(), kullaniciId = p.getKullanici().getId();
        AcilDurum acil = acilDurumRepository.findByEtkinlikIdAndKullaniciId(etkinlikId, kullaniciId).filter(a -> a.getZaman().isAfter(uyariSiniri())).orElse(null);
        KonumGuncellemeIstegi son = canliKonumService.getSonKonum(etkinlikId, kullaniciId).orElse(null);
        String ad = p.getKullanici().getAdSoyad().trim().split("\\s+")[0];
        boolean uyaridaki = acil != null && acil.getKonumZamani() != null && (son == null || acil.getKonumZamani().isAfter(son.getZamanDamgasi()));
        Double lat = uyaridaki ? acil.getLat() : son != null ? son.getLat() : null;
        Double lng = uyaridaki ? acil.getLng() : son != null ? son.getLng() : null;
        LocalDateTime zaman = uyaridaki ? acil.getKonumZamani() : son != null ? son.getZamanDamgasi() : null;
        return new IzlenenKonumYaniti(ad, lat, lng, yas(zaman), son != null ? son.getMesafeKm() : null, acil != null, acil != null ? yas(acil.getZaman()) : null);
    }

    /** Etkinlik sürerken açıktır. Acil durum uyarısı verilmişse etkinlik kapansa bile uyarı kapanana kadar açık kalır. */
    private boolean paylasimAcikMi(KonumPaylasimi p) {
        GrupEtkinligi e = p.getEtkinlik();
        return e.katilimciMi(p.getKullanici()) && (e.getDurum() == EtkinlikDurumu.ACTIVE
                || acilDurumRepository.existsByEtkinlikIdAndKullaniciIdAndZamanAfter(e.getId(), p.getKullanici().getId(), uyariSiniri()));
    }

    // # işaretinden sonrası sunucuya istek olarak gitmez, trafik kayıtlarına da düşmez
    private static String yol(KonumPaylasimi p) {
        return "/konum#" + p.getAnahtar();
    }

    // ---------------- Gruptan uzaklaşma ----------------

    /** Yalnızca konumu güncel olanlara bakılır; sinyali kesilen kişi için uyarı verilemez. */
    private List<GuvenlikYaniti.Uzaklasan> uzaklasanlar(GrupEtkinligi etkinlik, Kullanici ben) {
        if (etkinlik.getDurum() != EtkinlikDurumu.ACTIVE) return List.of();
        Set<Long> uyeler = uyeler(etkinlik);
        Map<Long, KonumGuncellemeIstegi> konumlar = canliKonumService.getEtkinlikAktifKonumlari(etkinlik.getId(), ben).stream()
                .filter(k -> uyeler.contains(k.getKullaniciId())).collect(Collectors.toMap(KonumGuncellemeIstegi::getKullaniciId, k -> k));
        Map<Long, Integer> uzaklar = uzaklasmaTakibi.uzaklasanlar(etkinlik.getId(), ben.getId(), etkinlik.getAktiviteTuru(),
                etkinlik.getOrganizator() != null ? etkinlik.getOrganizator().getId() : null,
                konumlar.values().stream().map(k -> new UzaklasmaTakibi.Kisi(k.getKullaniciId(), k.getLat(), k.getLng())).toList());
        return uzaklar.entrySet().stream()
                .map(u -> new GuvenlikYaniti.Uzaklasan(u.getKey(), konumlar.get(u.getKey()).getAdSoyad(), u.getKey().equals(ben.getId()), u.getValue()))
                .sorted(Comparator.comparing((GuvenlikYaniti.Uzaklasan u) -> !u.benMi()).thenComparing(u -> -u.mesafeM())).toList();
    }

    // ---------------- Ortak ----------------

    @Transactional
    public int bitenleriSil() {
        acilNoktaRepository.eskileriKapat(uyariSiniri(), LocalDateTime.now());
        acilNoktaRepository.eskileriSil(kayitSiniri());
        return acilDurumRepository.eskileriSil(uyariSiniri()) + konumPaylasimiRepository.bitenleriSil(EtkinlikDurumu.ACTIVE);
    }

    private GrupEtkinligi kilitliKatilimci(Long etkinlikId, Kullanici ben) {
        grupEtkinligiRepository.kilitleyerekBul(etkinlikId);
        return chatService.katilimciGerekli(etkinlikId, ben);
    }

    private static Set<Long> uyeler(GrupEtkinligi etkinlik) {
        return etkinlik.getKatilimcilar().stream().map(AktiviteKatilimcisi::getKullaniciId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** Basılan yerin kaydı bildirimiyle aynı süre durur. */
    private static LocalDateTime kayitSiniri() {
        return LocalDateTime.now().minusDays(BildirimService.SAKLAMA_GUNU);
    }

    private static LocalDateTime uyariSiniri() {
        return LocalDateTime.now().minusHours(UYARI_SAATI);
    }

    private static Long yas(LocalDateTime zaman) {
        return zaman == null ? null : Math.max(0, Duration.between(zaman, LocalDateTime.now()).toSeconds());
    }
}
