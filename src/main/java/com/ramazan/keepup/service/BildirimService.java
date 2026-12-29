package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.BildirimYaniti;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.BildirimRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Üyelere bildirim yazar ve gösterir. Bildirimler, onlara yol açan işlem veritabanına kaydedildikten sonra tek bir
 * arka plan iş parçacığında sırayla yazılır: bildirimde çıkan bir hata mesajı ya da katılmayı bozmaz, kimse beklemez.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BildirimService {

    /** Bundan eski bildirimler silinir; gizlilik metninde de yazar. */
    public static final int SAKLAMA_GUNU = 90;
    private static final int LISTE_SINIRI = 50;
    private static final DateTimeFormatter TARIH = DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("tr"));

    private final BildirimRepository bildirimRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final KullaniciRepository kullaniciRepository;
    private final EngellemeService engellemeService;
    private final TelefonBildirimService telefonBildirimService;
    private final TransactionTemplate islem;
    private final ExecutorService kuyruk = Executors.newSingleThreadExecutor(is -> Thread.ofPlatform().daemon().name("bildirim").unstarted(is));

    // ---------------- Bildirim yazma ----------------

    /** Gruptaki diğerlerine. Okunmamış mesaj bildirimi varsa yenisi eklenmez, sayısı artar; telefona da yalnızca ilki düşer. */
    public void mesajGeldi(Long etkinlikId, Long gonderenId) {
        etkinlikIcin(etkinlikId, e -> {
            Kullanici gonderen = kullaniciRepository.findById(gonderenId).orElseThrow();
            Set<Long> alicilar = alicilar(e, gonderen);
            if (alicilar.isEmpty()) return;
            Set<Long> okumayanlar = bildirimRepository.okumayanlar(etkinlikId, BildirimTuru.MESAJ.name(), alicilar);
            if (!okumayanlar.isEmpty()) {
                bildirimRepository.okunmamisaEkle(etkinlikId, BildirimTuru.MESAJ.name(), okumayanlar, gonderen, LocalDateTime.now());
                alicilar.removeAll(okumayanlar);
            }
            yaz(alicilar, BildirimTuru.MESAJ, e, gonderen, null);
        });
    }

    /** Yalnızca organizatöre; diğerleri bunu sohbette görür. Çıkıp yeniden katılan için okunmamış olan tekrarlanmaz. */
    public void katildi(Long etkinlikId, Long katilanId) {
        etkinlikIcin(etkinlikId, e -> {
            Kullanici katilan = kullaniciRepository.findById(katilanId).orElseThrow();
            if (e.getOrganizator() == null) return;
            Long organizatorId = e.getOrganizator().getId();
            if (!alicilar(e, katilan).contains(organizatorId) || bildirimRepository
                    .existsByAliciIdAndYapanIdAndEtkinlikIdAndTurAndOkunmaZamaniIsNull(organizatorId, katilanId, etkinlikId, BildirimTuru.KATILIM.name())) return;
            yaz(Set.of(organizatorId), BildirimTuru.KATILIM, e, katilan, null);
        });
    }

    /** Kişi sayısı tamamlanmadan katılan için: organizatöre kimin katıldığı değil, grubun kaç kişi olduğu yazılır. */
    public void adsizKatildi(Long etkinlikId, Long katilanId, int kisi, int gereken) {
        etkinlikIcin(etkinlikId, e -> {
            Kullanici katilan = kullaniciRepository.findById(katilanId).orElseThrow();
            if (e.getOrganizator() == null) return;
            Long organizatorId = e.getOrganizator().getId();
            String detay = "Gruba yeni biri katıldı: " + kisi + "/" + gereken + " kişi.";
            if (!alicilar(e, katilan).contains(organizatorId) || bildirimRepository
                    .existsByAliciIdAndEtkinlikIdAndTurAndDetayAndOkunmaZamaniIsNull(organizatorId, etkinlikId, BildirimTuru.KATILIM.name(), detay)) return;
            yaz(Set.of(organizatorId), BildirimTuru.KATILIM, e, null, detay);
        });
    }

    /** Kişi sayısını tamamlayan dışındaki herkese: sohbet açıldı */
    public void grupTamamlandi(Long etkinlikId, Long sonKatilanId) {
        gruba(etkinlikId, sonKatilanId, BildirimTuru.GRUP_TAMAM, null);
    }

    /** Yeterli kişi toplanmadığı için etkinliği sistem iptal etti */
    public void kisiToplanamadi(Long etkinlikId, String neden) {
        gruba(etkinlikId, null, BildirimTuru.IPTAL, neden);
    }

    /** baslatanId: elle başlatan organizatör (ona bildirim gitmez); saati gelince başladıysa null */
    public void basladi(Long etkinlikId, Long baslatanId) {
        gruba(etkinlikId, baslatanId, BildirimTuru.BASLADI, null);
    }

    public void degisti(Long etkinlikId, Long degistirenId, String neDegisti) {
        gruba(etkinlikId, degistirenId, BildirimTuru.DEGISIKLIK, neDegisti);
    }

    public void iptalEdildi(Long etkinlikId, Long iptalEdenId) {
        gruba(etkinlikId, iptalEdenId, BildirimTuru.IPTAL, null);
    }

    public void organizatorOldu(Long etkinlikId, Long yeniOrganizatorId) {
        etkinlikIcin(etkinlikId, e -> yaz(Set.of(yeniOrganizatorId), BildirimTuru.ORGANIZATOR, e, null, null));
    }

    /** Gruptakilere; uyarıyı verenle arasında engel olanlar konumunu görmemesi gerektiği için haber almaz. */
    public void acilDurum(Long etkinlikId, Long uyariVerenId) {
        uyariyiVerenden(etkinlikId, uyariVerenId, BildirimTuru.ACIL);
    }

    public void acilDurumBitti(Long etkinlikId, Long uyariVerenId) {
        uyariyiVerenden(etkinlikId, uyariVerenId, BildirimTuru.ACIL_BITTI);
    }

    /** Acil durum kaydı silinince bildirimleri de silinir. aliciId: yalnızca onunkiler; null ise herkesinki */
    public void acilBildirimleriniSil(Long etkinlikId, Long uyariVerenId, Long aliciId) {
        kaydedilince(() -> bildirimRepository.yapaninkileriSil(etkinlikId, uyariVerenId, List.of(BildirimTuru.ACIL.name(), BildirimTuru.ACIL_BITTI.name()), aliciId));
    }

    private void uyariyiVerenden(Long etkinlikId, Long uyariVerenId, BildirimTuru tur) {
        etkinlikIcin(etkinlikId, e -> {
            Kullanici veren = kullaniciRepository.findById(uyariVerenId).orElseThrow();
            yaz(alicilar(e, veren), tur, e, veren, null);
        });
    }

    /**
     * Başlamamış bir etkinlik tamamen silinmeden önce çağrılır (yönetici kaldırdı ya da organizatör hesabını sildi).
     * Silinen kişinin yazdığı başlık bildirimde saklanmaz, yalnızca zamanı yazılır.
     */
    public void kaldirilacak(GrupEtkinligi etkinlik, Long haricId) {
        if (etkinlik.getDurum() != EtkinlikDurumu.PLANNED || etkinlik.getBaslangicZamani() == null) return;
        Set<Long> alicilar = alicilar(etkinlik, null);
        alicilar.remove(haricId);
        String detay = "Katılacağın " + etkinlik.getBaslangicZamani().format(TARIH) + " etkinliği kaldırıldı.";
        kaydedilince(() -> yaz(alicilar, BildirimTuru.IPTAL, null, null, detay));
    }

    private void gruba(Long etkinlikId, Long haricId, BildirimTuru tur, String detay) {
        etkinlikIcin(etkinlikId, e -> {
            Set<Long> alicilar = alicilar(e, null);
            alicilar.remove(haricId);
            yaz(alicilar, tur, e, null, detay);
        });
    }

    /** Katılımcılar; yapanın kendisi, onunla arasında engel olanlar ve askıdaki hesaplar hariç. */
    private Set<Long> alicilar(GrupEtkinligi etkinlik, Kullanici yapan) {
        Set<Long> idler = new LinkedHashSet<>();
        etkinlik.getKatilimcilar().stream().map(AktiviteKatilimcisi::getKullaniciId).filter(Objects::nonNull).forEach(idler::add);
        idler.removeAll(engellemeService.gizliIdler(yapan));
        if (yapan != null) idler.remove(yapan.getId());
        return idler;
    }

    private void yaz(Set<Long> alicilar, BildirimTuru tur, GrupEtkinligi etkinlik, Kullanici yapan, String detay) {
        if (alicilar.isEmpty()) return;
        LocalDateTime simdi = LocalDateTime.now();
        List<Bildirim> yeniler = alicilar.stream().map(id -> Bildirim.builder().alici(kullaniciRepository.getReferenceById(id))
                .yapan(yapan).etkinlik(etkinlik).tur(tur.name()).detay(detay).zaman(simdi).build()).toList();
        bildirimRepository.saveAll(yeniler);

        // Telefona giden metin yurt dışındaki sunuculardan geçer: kişi adı ve mesaj metni yazılmaz
        String metin = switch (tur) {
            case MESAJ -> "Grup sohbetinde yeni mesaj var.";
            case KATILIM -> "Grubuna yeni biri katıldı.";
            case DEGISIKLIK -> "Etkinlik bilgileri değişti. Zamanı ve buluşma yerini kontrol et.";
            case ACIL -> "Gruptan biri acil durum uyarısı verdi! Konumunu görmek için aç.";
            case ACIL_BITTI -> "Acil durum uyarısı kapatıldı.";
            default -> metin(yeniler.getFirst(), tur);
        };
        telefonBildirimService.gonder(alicilar, new TelefonBildirimService.Mesaj(
                etkinlik != null ? etkinlik.getBaslik() : "KeepUp", metin, etkinlik != null ? link(tur, etkinlik) : "/bildirimler", tur != BildirimTuru.KATILIM));
    }

    private void etkinlikIcin(Long etkinlikId, Consumer<GrupEtkinligi> is) {
        // Bildirim yazılana kadar etkinlik silinmiş olabilir
        kaydedilince(() -> grupEtkinligiRepository.findById(etkinlikId).ifPresent(is));
    }

    /** İşi, süren veritabanı işlemi başarıyla kaydedilince sıraya koyar. İşlem geri alınırsa bildirim de olmaz. */
    private void kaydedilince(Runnable is) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            sirayaKoy(is);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sirayaKoy(is);
            }
        });
    }

    private void sirayaKoy(Runnable is) {
        try {
            kuyruk.execute(() -> {
                try {
                    islem.executeWithoutResult(durum -> is.run());
                } catch (Exception e) {
                    log.warn("Bildirim yazılamadı: {}", e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Sunucu kapanıyor, bildirim yazılmadı");
        }
    }

    /** Sıradaki bildirimler yazılana kadar bekler. */
    @PreDestroy
    void kapat() throws InterruptedException {
        kuyruk.shutdown();
        if (!kuyruk.awaitTermination(5, TimeUnit.SECONDS)) log.warn("Sunucu kapanırken bazı bildirimler yazılamadı");
    }

    /** Testler için: o ana kadar sıraya konanların bitmesini bekler. */
    public void kuyruguBekle() throws Exception {
        kuyruk.submit(() -> {}).get(10, TimeUnit.SECONDS);
    }

    // ---------------- Bildirimleri gösterme ----------------

    @Transactional(readOnly = true)
    public List<BildirimYaniti> getBildirimler(Kullanici ben) {
        return bildirimRepository.gorunenler(ben.getId(), gizliler(ben), Limit.of(LISTE_SINIRI)).stream().map(this::yanitaDonustur).toList();
    }

    public long getOkunmamisSayisi(Kullanici ben) {
        return bildirimRepository.okunmamisSayisi(ben.getId(), gizliler(ben));
    }

    /** Listeyi gören üyenin bildirimleri okunmuş sayılır. sonId: ekrandaki en yeni bildirim; o sırada gelen bir yenisi okunmamış kalır. */
    @Transactional
    public void okundu(Kullanici ben, Long sonId) {
        bildirimRepository.okundu(ben.getId(), sonId, LocalDateTime.now());
    }

    /** Sohbeti açan üyenin o gruba ait mesaj bildirimi okunmuş sayılır. Yazılmayı bekleyen bildirim varsa ondan sonra işlenir. */
    public void sohbetOkundu(Kullanici ben, Long etkinlikId) {
        sirayaKoy(() -> bildirimRepository.etkinliktekiOkundu(ben.getId(), etkinlikId, BildirimTuru.MESAJ.name(), LocalDateTime.now()));
    }

    @Transactional
    public int eskileriSil() {
        return bildirimRepository.eskileriSil(LocalDateTime.now().minusDays(SAKLAMA_GUNU));
    }

    private Set<Long> gizliler(Kullanici ben) {
        return engellemeService.gizliIdler(ben);
    }

    private BildirimYaniti yanitaDonustur(Bildirim b) {
        BildirimTuru tur = BildirimTuru.valueOf(b.getTur());
        GrupEtkinligi e = b.getEtkinlik();
        return new BildirimYaniti(b.getId(), tur.name(), tur.getIkon(), e != null ? e.getBaslik() : "Etkinlik kaldırıldı", metin(b, tur),
                e != null ? link(tur, e) : null, b.getZaman(), b.getOkunmaZamani() != null);
    }

    private static String metin(Bildirim b, BildirimTuru tur) {
        if (b.getDetay() != null) return b.getDetay();
        String ad = b.getYapan() != null ? b.getYapan().getAdSoyad() : "Bir üye";
        return switch (tur) {
            case MESAJ -> b.getAdet() == 1 ? ad + " mesaj yazdı." : b.getAdet() + " yeni mesaj. Son yazan: " + ad;
            case KATILIM -> ad + " gruba katıldı.";
            case GRUP_TAMAM -> "Kişi sayısı tamamlandı! Grup sohbeti açıldı, katılanları görebilirsin.";
            case BASLADI -> "Aktivite başladı. Canlı takibe katılabilirsin.";
            case DEGISIKLIK -> "Etkinlik bilgileri değişti.";
            case IPTAL -> "Etkinlik iptal edildi.";
            case ACIL -> ad + " acil durum uyarısı verdi! Nerede bastığını ve konumunu gör, ona ulaşmaya çalış. Hayati tehlike varsa 112'yi ara.";
            case ACIL_BITTI -> ad + " acil durum uyarısını kapattı. Düğmeye bastığı yeri buradan görebilirsin.";
            case ORGANIZATOR -> "Önceki organizatör ayrıldı, etkinliğin yeni organizatörü sensin.";
        };
    }

    private static String link(BildirimTuru tur, GrupEtkinligi e) {
        return switch (tur) {
            case MESAJ, GRUP_TAMAM -> "/chat/";
            case BASLADI -> "/live/";
            default -> "/events/";
        } + e.getId() + (tur == BildirimTuru.ACIL || tur == BildirimTuru.ACIL_BITTI ? "/emergencies" : "");
    }
}
