package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.AktiviteOzetiYaniti;
import com.ramazan.keepup.data_transfer.PostOlusturmaIstegi;
import com.ramazan.keepup.data_transfer.AktiviteBitirmeIstegi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.AcilDurumRepository;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.KonumPaylasimiRepository;
import com.ramazan.keepup.repository.TakipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Tamamlanan aktiviteler (aktivite geçmişi) ve bunların akışta gönderi olarak paylaşılması.
 */
@Service
@RequiredArgsConstructor
public class AktiviteService {

    private final AktiviteRepository aktiviteRepository;
    private final RotaService rotaService;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final PostService postService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final CanliKonumService canliKonumService;
    private final DosyaDepolamaService dosyaDepolamaService;
    private final KonumPaylasimiRepository konumPaylasimiRepository;
    private final AcilDurumRepository acilDurumRepository;
    private final EngellemeService engellemeService;
    private final TakipRepository takipRepository;
    private final KonumGizliligi konumGizliligi;

    /**
     * Canlı takip bittiğinde (bitiş noktasına ulaşıldığında veya "Bitir"e basıldığında) çağrılır.
     * Aktivite kullanıcının geçmişine kaydedilir. Aynı etkinlik için ikinci kez çağrılırsa mevcut kayıt döner.
     */
    @Transactional
    public AktiviteOzetiYaniti aktiviteyiBitir(Kullanici kullanici, AktiviteBitirmeIstegi istek) {
        GrupEtkinligi etkinlik = null;
        Rota rota = null;

        if (istek.getEtkinlikId() != null) {
            etkinlik = grupEtkinligiService.getEtkinlikById(istek.getEtkinlikId());
            if (!etkinlik.katilimciMi(kullanici)) {
                throw new ErisimEngellendiException("Bu etkinliğin katılımcısı değilsiniz.");
            }
            if (etkinlik.kisiBekleniyorMu()) throw new HataliIstekException("Bu etkinlik henüz başlamadı.");
            var varolan = aktiviteRepository.findFirstByGrupEtkinligiIdAndKullaniciId(etkinlik.getId(), kullanici.getId());
            if (varolan.isPresent()) {
                return ozeteDonustur(varolan.get());
            }
            rota = etkinlik.getRota();
        } else if (istek.getRotaId() != null) {
            rota = rotaService.getSahipOlunanRota(istek.getRotaId(), kullanici); // başkasının özel rotası okunamasın
        }

        AktiviteTuru tur = istek.getAktiviteTuru() != null ? istek.getAktiviteTuru()
                : etkinlik != null ? etkinlik.getAktiviteTuru()
                : rota != null ? rota.getAktiviteTuru() : AktiviteTuru.RUNNING;

        double mesafe = istek.getMesafeKm() != null ? Math.max(0, istek.getMesafeKm()) : 0.0;
        int saniye = istek.getSureSaniye() != null ? Math.max(0, istek.getSureSaniye())
                : (istek.getSureDakika() != null ? istek.getSureDakika() * 60 : 0);
        int dakika = (int) Math.round(saniye / 60.0);

        String tempo = istek.getTempo();
        if ((tempo == null || tempo.isBlank()) && mesafe > 0.01 && saniye > 0) {
            double saniyePerKm = saniye / mesafe;
            tempo = String.format(Locale.US, "%d:%02d /km", (int) (saniyePerKm / 60), (int) (saniyePerKm % 60));
        }

        Integer kalori = istek.getKalori();
        if (kalori == null || kalori <= 0) {
            kalori = kaloriTahminEt(tur, saniye);
        }

        String baslik = (istek.getBaslik() != null && !istek.getBaslik().isBlank()) ? istek.getBaslik().trim()
                : etkinlik != null ? etkinlik.getBaslik()
                : rota != null ? rota.getBaslik() : tur.getGorunenAd() + " aktivitesi";

        String iz = (istek.getRotaKoordinatlariJson() != null && istek.getRotaKoordinatlariJson().length() > 4)
                ? istek.getRotaKoordinatlariJson()
                : (rota != null ? rota.getRotaKoordinatlariJson() : "[]");

        LocalDateTime simdi = LocalDateTime.now();
        Aktivite aktivite = Aktivite.builder()
                .kullanici(kullanici)
                .rota(rota)
                .grupEtkinligi(etkinlik)
                .baslik(baslik)
                .aktiviteTuru(tur)
                .mesafeKm(Math.round(mesafe * 100.0) / 100.0)
                .sureDakika(dakika)
                .sureSaniye(saniye)
                .yukseklikKazanci(istek.getYukseklikKazanci() != null ? istek.getYukseklikKazanci() : 0)
                .tempo(tempo)
                .ortHiz(istek.getOrtHiz() != null ? istek.getOrtHiz() : hiziBicimlendir(saniye > 0 ? mesafe / (saniye / 3600.0) : 0))
                .maksHiz(istek.getMaksHiz() != null ? istek.getMaksHiz() : hiziBicimlendir(0))
                .kalori(kalori)
                .adimSayisi(istek.getAdimSayisi() != null ? istek.getAdimSayisi()
                        : (tur == AktiviteTuru.CYCLING ? 0 : (int) (mesafe * 1300)))
                .rotaKoordinatlariJson(iz)
                .rotaTamamlandi(Boolean.TRUE.equals(istek.getRotaTamamlandi()))
                .baslamaZamani(simdi.minusSeconds(saniye))
                .tamamlanmaZamani(simdi)
                .postOlarakPaylasildi(false)
                .olusturulmaZamani(simdi)
                .build();

        Aktivite kaydedilen = aktiviteRepository.save(aktivite);

        if (etkinlik != null) {
            canliKonumService.kullaniciKonumunuKaldir(etkinlik.getId(), kullanici.getId());
            // Acil durum uyarısı açıksa yakını konumunu görmeye devam eder; bağlantı uyarı kapanınca biter
            if (acilDurumRepository.findByEtkinlikIdAndKullaniciId(etkinlik.getId(), kullanici.getId()).isEmpty()) {
                konumPaylasimiRepository.durdur(etkinlik.getId(), kullanici.getId());
            }
            grupEtkinligiService.durumuGuncelle(etkinlik);
        }
        return ozeteDonustur(kaydedilen);
    }

    public List<AktiviteOzetiYaniti> getKullaniciAktiviteleri(Long kullaniciId) {
        return aktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc(kullaniciId).stream()
                .map(this::ozeteDonustur)
                .toList();
    }

    /** Bakan kişi bu üyenin aktivite geçmişini görebilir mi? Aralarında engel varsa seçim ne olursa olsun göremez. */
    public boolean gecmisiGorebilirMi(Kullanici sahip, Kullanici bakan) {
        if (bakan != null && Objects.equals(sahip.getId(), bakan.getId())) return true;
        if (engellemeService.gizliMi(sahip, bakan)) return false;
        return switch (sahip.getAktiviteGorunurlugu()) {
            case PUBLIC -> true;
            case FOLLOWERS -> bakan != null && takipRepository.existsByTakipciIdAndTakipEdilenId(bakan.getId(), sahip.getId());
            case PRIVATE -> false;
        };
    }

    /** Bir profildeki aktivite geçmişi; bakan kişi göremiyorsa boştur. */
    public List<AktiviteOzetiYaniti> getProfilAktiviteleri(Kullanici sahip, Kullanici bakan) {
        if (!gecmisiGorebilirMi(sahip, bakan)) return List.of();
        List<AktiviteOzetiYaniti> aktiviteler = getKullaniciAktiviteleri(sahip.getId());
        if (!Objects.equals(sahip.getId(), bakan != null ? bakan.getId() : null)) aktiviteler.forEach(this::baskasiIcinSadelestir);
        return aktiviteler;
    }

    /** Gönderilerdeki gibi rotanın iki ucu çıkarılır. Saat, kayıtlı rotanın adı ve gizli olabilecek gönderinin numarası da gitmez. */
    private void baskasiIcinSadelestir(AktiviteOzetiYaniti a) {
        a.setRotaKoordinatlariJson(konumGizliligi.kirp(a.getRotaKoordinatlariJson()));
        a.setUclariGizli(true);
        a.setBaslamaZamani(null);
        if (a.getTamamlanmaZamani() != null) a.setTamamlanmaZamani(a.getTamamlanmaZamani().toLocalDate().atStartOfDay());
        a.setRotaId(null);
        a.setRotaBasligi(null);
        a.setEtkinlikId(null);
        a.setEtkinlikBasligi(null);
        a.setPostOlarakPaylasildi(null);
        a.setPostId(null);
    }

    public AktiviteOzetiYaniti getAktiviteById(Long id) {
        return ozeteDonustur(aktiviteBul(id));
    }

    public Aktivite getSahipOlunanAktivite(Long id, Kullanici kullanici) {
        Aktivite a = aktiviteBul(id);
        if (!Objects.equals(a.getKullanici().getId(), kullanici.getId())) {
            throw new ErisimEngellendiException("Bu aktivite size ait değil.");
        }
        return a;
    }

    /**
     * Geçmişteki bir aktiviteyi fotoğraf(lar) ve rota haritasıyla akışta gönderi olarak paylaşır.
     */
    @Transactional
    public AktiviteOzetiYaniti aktiviteyiPostOlarakPaylas(Long aktiviteId, Kullanici kullanici, String baslik, String hikaye,
                                                      List<String> gorseller, Gorunurluk gorunurluk) {
        Aktivite aktivite = getSahipOlunanAktivite(aktiviteId, kullanici);
        if (Boolean.TRUE.equals(aktivite.getPostOlarakPaylasildi()) && aktivite.getPost() != null) {
            throw new HataliIstekException("Bu aktivite zaten paylaşıldı.");
        }
        List<String> fotograflar = gorseller == null ? new ArrayList<>()
                : new ArrayList<>(gorseller.stream().filter(s -> s != null && !s.isBlank()).toList());
        if (fotograflar.isEmpty()) {
            throw new HataliIstekException("Paylaşmak için en az bir fotoğraf ekleyin.");
        }
        if (!fotograflar.stream().allMatch(f -> dosyaDepolamaService.kendiDosyasiMi(f, kullanici.getId()))) {
            throw new HataliIstekException("Yalnızca kendi yüklediğin fotoğrafları paylaşabilirsin.");
        }

        List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();
        if (aktivite.getGrupEtkinligi() != null) {
            aktivite.getGrupEtkinligi().getKatilimcilar().stream()
                    .filter(p -> !Objects.equals(p.getKullaniciId(), kullanici.getId()))
                    .forEach(p -> katilimcilar.add(new AktiviteKatilimcisi(p.getKullaniciId(), p.getAdSoyad(), p.getKullaniciAdi(), p.getAvatarUrl())));
        }

        PostOlusturmaIstegi postIstegi = PostOlusturmaIstegi.builder()
                .aktiviteTuru(aktivite.getAktiviteTuru())
                .baslik(baslik != null && !baslik.isBlank() ? baslik.trim() : aktivite.getBaslik())
                .gorunurluk(gorunurluk)
                .aciklama(String.format(Locale.US, "%.2f km • %s", aktivite.getMesafeKm() != null ? aktivite.getMesafeKm() : 0.0,
                        ozeteDonustur(aktivite).getSureMetni()))
                .hikaye(hikaye)
                .gorselUrl(fotograflar.get(0))
                .galeriGorselleri(fotograflar)
                .katilimcilar(katilimcilar)
                .rotaKoordinatlariJson(aktivite.getRotaKoordinatlariJson())
                .mesafeKm(aktivite.getMesafeKm())
                .sureDakika(aktivite.getSureDakika())
                .yukseklikKazanci(aktivite.getYukseklikKazanci())
                .tempo(aktivite.getTempo())
                .adimSayisi(aktivite.getAdimSayisi())
                .ortHiz(aktivite.getOrtHiz())
                .maksHiz(aktivite.getMaksHiz())
                .kalori(aktivite.getKalori())
                .aktiviteId(aktivite.getId())
                .build();

        Post post = postService.postOlustur(postIstegi, kullanici);
        aktivite.setPost(post);
        aktivite.setPostOlarakPaylasildi(true);
        return ozeteDonustur(aktiviteRepository.save(aktivite));
    }

    /** Aktiviteyi geçmişten siler. Paylaşılmışsa gönderisi akışta kalır; istatistik toplamlarından düşer. */
    @Transactional
    public void aktiviteSil(Long id, Kullanici kullanici) {
        Aktivite a = getSahipOlunanAktivite(id, kullanici);
        GrupEtkinligi etkinlik = a.getGrupEtkinligi();
        // Kayıt silinseydi grup onu hâlâ yolda sanır, etkinlik kapanmazdı
        if (etkinlik != null && etkinlik.katilimciMi(kullanici)
                && grupEtkinligiService.durumuGuncelle(etkinlik).getDurum() == EtkinlikDurumu.ACTIVE) {
            throw new HataliIstekException("Grubun etkinliği hâlâ sürüyor. Bu aktiviteyi etkinlik bitince silebilirsin.");
        }
        aktiviteRepository.delete(a);
    }

    private Aktivite aktiviteBul(Long id) {
        return aktiviteRepository.findById(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Aktivite bulunamadı: " + id));
    }

    public static String hiziBicimlendir(double kmh) {
        return String.format(Locale.US, "%.1f km/sa", kmh);
    }

    /** Kaba MET tabanlı kalori tahmini (70 kg varsayımıyla). */
    private static int kaloriTahminEt(AktiviteTuru tur, int saniye) {
        double met = switch (tur) {
            case RUNNING -> 9.8;
            case CYCLING -> 7.5;
            case HIKING -> 6.0;
            case WALKING -> 3.8;
        };
        return (int) Math.round(met * 70 * (saniye / 3600.0));
    }

    public AktiviteOzetiYaniti ozeteDonustur(Aktivite a) {
        return AktiviteOzetiYaniti.builder()
                .id(a.getId())
                .kullaniciId(a.getKullanici() != null ? a.getKullanici().getId() : null)
                .kullaniciAdSoyad(a.getKullanici() != null ? a.getKullanici().getAdSoyad() : "Bilinmeyen")
                .kullaniciEtiket(a.getKullanici() != null ? "@" + a.getKullanici().getKullaniciAdi() : "")
                .kullaniciAvatarUrl(a.getKullanici() != null ? a.getKullanici().getAvatarUrl() : null)
                .baslik(a.getBaslik())
                .aktiviteTuru(a.getAktiviteTuru())
                .mesafeKm(a.getMesafeKm())
                .sureDakika(a.getSureDakika())
                .sureSaniye(a.getSureSaniye())
                .tempo(a.getTempo())
                .ortHiz(a.getOrtHiz())
                .maksHiz(a.getMaksHiz())
                .kalori(a.getKalori())
                .adimSayisi(a.getAdimSayisi())
                .yukseklikKazanci(a.getYukseklikKazanci())
                .rotaId(a.getRota() != null ? a.getRota().getId() : null)
                .rotaBasligi(a.getRota() != null ? a.getRota().getBaslik() : null)
                .rotaKoordinatlariJson(a.getRotaKoordinatlariJson())
                .baslamaZamani(a.getBaslamaZamani())
                .tamamlanmaZamani(a.getTamamlanmaZamani())
                .postOlarakPaylasildi(a.getPostOlarakPaylasildi())
                .postId(a.getPost() != null ? a.getPost().getId() : null)
                .etkinlikId(a.getGrupEtkinligi() != null ? a.getGrupEtkinligi().getId() : null)
                .etkinlikBasligi(a.getGrupEtkinligi() != null ? a.getGrupEtkinligi().getBaslik() : null)
                .rotaTamamlandi(a.getRotaTamamlandi())
                .build();
    }
}
