package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.EtkinlikOlusturmaIstegi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.ChatMesajiRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Paylaşılan rotalar (grup etkinlikleri): oluşturma, katılma, ayrılma ve durum yönetimi.
 */
@Service
@RequiredArgsConstructor
public class GrupEtkinligiService {

    /** Başladıktan bu kadar saat sonra etkinlik otomatik olarak tamamlanmış sayılır. */
    public static final int OTOMATIK_TAMAMLAMA_SAATI = 12;

    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final RotaService rotaService;
    private final ChatService chatService;
    private final AktiviteRepository aktiviteRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final EngellemeService engellemeService;
    private final SimpMessagingTemplate mesajSablonu;

    /** Yaklaşan/aktif etkinlikler önce, tamamlananlar en sonda. */
    public List<GrupEtkinligi> getTumEtkinlikler(AktiviteTuru tur, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return grupEtkinligiRepository.findAllByOrderByEtkinlikTarihiAscEtkinlikSaatiAsc().stream()
                .filter(e -> tur == null || e.getAktiviteTuru() == tur)
                .filter(e -> gorunurMu(e, bakan, gizliler))
                .sorted(Comparator.comparing((GrupEtkinligi e) -> e.getDurum() == EtkinlikDurumu.COMPLETED))
                .toList();
    }

    public List<GrupEtkinligi> getKullaniciEtkinlikleri(Kullanici kullanici) {
        if (kullanici == null) return List.of();
        return grupEtkinligiRepository.findByKatilimciKullaniciId(kullanici.getId());
    }

    /** Birinin profilindeki etkinlikler; bakan kişiyle arasında engel olanların düzenledikleri çıkarılır. */
    public List<GrupEtkinligi> getKullaniciEtkinlikleri(Kullanici kullanici, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return getKullaniciEtkinlikleri(kullanici).stream().filter(e -> gorunurMu(e, bakan, gizliler)).toList();
    }

    /** Düzenleyenle arasında engel olan kişi etkinliği göremez; başlamış etkinliğin katılımcısıysa görmeye devam eder. */
    private static boolean gorunurMu(GrupEtkinligi etkinlik, Kullanici bakan, Set<Long> gizliler) {
        return etkinlik.getOrganizator() == null || !gizliler.contains(etkinlik.getOrganizator().getId()) || etkinlik.katilimciMi(bakan);
    }

    public GrupEtkinligi getGorunurEtkinlik(Long id, Kullanici bakan) {
        GrupEtkinligi etkinlik = getEtkinlikById(id);
        if (!gorunurMu(etkinlik, bakan, engellemeService.gizliIdler(bakan))) {
            throw new KaynakBulunamadiException("Paylaşılan rota bulunamadı: " + id);
        }
        return etkinlik;
    }

    public GrupEtkinligi getEtkinlikById(Long id) {
        return grupEtkinligiRepository.findById(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Paylaşılan rota bulunamadı: " + id));
    }

    @Transactional
    public GrupEtkinligi etkinlikOlustur(EtkinlikOlusturmaIstegi istek, Kullanici organizator) {
        if (istek.getRotaId() == null) {
            throw new HataliIstekException("Paylaşmak için kayıtlı bir rota seçmelisiniz.");
        }
        Rota rota = rotaService.getSahipOlunanRota(istek.getRotaId(), organizator);

        LocalDate tarih = istek.getEtkinlikTarihi() != null ? istek.getEtkinlikTarihi() : LocalDate.now().plusDays(1);
        LocalTime zaman = istek.getEtkinlikSaati() != null ? istek.getEtkinlikSaati() : LocalTime.of(9, 0);
        if (LocalDateTime.of(tarih, zaman).isBefore(LocalDateTime.now().minusMinutes(5))) {
            throw new HataliIstekException("Etkinlik tarihi/saati geçmişte olamaz.");
        }

        List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();
        katilimcilar.add(AktiviteKatilimcisi.of(organizator)); // Organizatör ilk katılımcıdır

        GrupEtkinligi etkinlik = GrupEtkinligi.builder()
                .rota(rota)
                .organizator(organizator)
                .baslik(bosDegil(istek.getBaslik()) ? istek.getBaslik().trim() : rota.getBaslik())
                .etkinlikTarihi(tarih)
                .etkinlikSaati(zaman)
                .bulusmaNoktasi(bosDegil(istek.getBulusmaNoktasi()) ? istek.getBulusmaNoktasi().trim() : rota.getBaslangicKonumAdi())
                .uzunAciklama(bosDegil(istek.getUzunAciklama()) ? istek.getUzunAciklama().trim() : rota.getAciklama())
                .aktiviteTuru(istek.getAktiviteTuru() != null ? istek.getAktiviteTuru() : rota.getAktiviteTuru())
                .zorluk(bosDegil(istek.getZorluk()) ? istek.getZorluk() : rota.getZorluk())
                .durum(EtkinlikDurumu.PLANNED)
                .katilimcilar(katilimcilar)
                .olusturulmaZamani(LocalDateTime.now())
                .build();

        GrupEtkinligi kaydedilen = grupEtkinligiRepository.save(etkinlik);
        chatService.sistemMesajiGonder(kaydedilen, "🗺️ " + organizator.getAdSoyad() + " bu rotayı paylaştı. Katılanlar bu grupta mesajlaşabilir.");
        return kaydedilen;
    }

    @Transactional
    public GrupEtkinligi etkinligeKatil(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = getGorunurEtkinlik(etkinlikId, kullanici);
        if (etkinlik.getDurum() == EtkinlikDurumu.COMPLETED) {
            throw new HataliIstekException("Bu etkinlik tamamlandı, artık katılım alınmıyor.");
        }
        if (!etkinlik.katilimciMi(kullanici)) {
            etkinlik.getKatilimcilar().add(AktiviteKatilimcisi.of(kullanici));
            grupEtkinligiRepository.save(etkinlik);
            chatService.sistemMesajiGonder(etkinlik, katildiMetni(kullanici.getAdSoyad()));
        }
        return etkinlik;
    }

    @Transactional
    public GrupEtkinligi etkinliktenAyril(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = getEtkinlikById(etkinlikId);
        if (etkinlik.organizatorMu(kullanici)) {
            throw new HataliIstekException("Organizatör kendi etkinliğinden ayrılamaz.");
        }
        if (etkinlik.katilimciCikar(kullanici)) {
            grupEtkinligiRepository.save(etkinlik);
            chatService.sistemMesajiGonder(etkinlik, ayrildiMetni(kullanici.getAdSoyad()));
        }
        return etkinlik;
    }

    /** Yönetici, şikayet edilen etkinliği sohbetiyle birlikte siler. */
    @Transactional
    public void etkinlikKaldir(GrupEtkinligi etkinlik) {
        // Süren bir etkinlik silinseydi katılımcılar aktivitelerini kaydedemezdi
        if (etkinlik.getDurum() == EtkinlikDurumu.ACTIVE) {
            throw new HataliIstekException("Bu etkinlik şu an sürüyor, bitince kaldırabilirsin. Acilse düzenleyenin hesabını askıya al.");
        }
        List<Long> id = List.of(etkinlik.getId());
        chatMesajiRepository.etkinliklerleSil(id);
        aktiviteRepository.etkinlikBaginiKopar(id);
        grupEtkinligiRepository.deleteAllById(id);
    }

    /** Organizatör etkinliği zamanından önce elle başlatabilir. */
    @Transactional
    public GrupEtkinligi etkinligiBaslat(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = getEtkinlikById(etkinlikId);
        if (!etkinlik.organizatorMu(kullanici)) {
            throw new ErisimEngellendiException("Etkinliği yalnızca organizatör başlatabilir.");
        }
        if (etkinlik.getDurum() == EtkinlikDurumu.COMPLETED) {
            throw new HataliIstekException("Bu etkinlik zaten tamamlandı.");
        }
        return aktiflestir(etkinlik);
    }

    @Transactional
    public GrupEtkinligi aktiflestir(GrupEtkinligi etkinlik) {
        if (etkinlik.getDurum() == EtkinlikDurumu.PLANNED) {
            etkinlik.setDurum(EtkinlikDurumu.ACTIVE);
            etkinlik.setBaslamaZamani(LocalDateTime.now());
            grupEtkinligiRepository.save(etkinlik);
            chatService.sistemMesajiGonder(etkinlik, "🚀 Aktivite başladı! Canlı takip ekranına geçebilirsiniz.");
            durumuBildir(etkinlik);
        }
        return etkinlik;
    }

    @Transactional
    public GrupEtkinligi tamamla(GrupEtkinligi etkinlik) {
        if (etkinlik.getDurum() != EtkinlikDurumu.COMPLETED) {
            etkinlik.setDurum(EtkinlikDurumu.COMPLETED);
            etkinlik.setTamamlanmaZamani(LocalDateTime.now());
            grupEtkinligiRepository.save(etkinlik);
            chatService.sistemMesajiGonder(etkinlik, "🏁 Aktivite tamamlandı! Herkesin aktivitesi geçmişine kaydedildi.");
            durumuBildir(etkinlik);
        }
        return etkinlik;
    }

    /**
     * Zamana göre durumu günceller: başlangıç saati geldiyse ACTIVE,
     * tüm katılımcılar bitirdiyse veya süre dolduysa COMPLETED.
     */
    @Transactional
    public GrupEtkinligi durumuGuncelle(GrupEtkinligi etkinlik) {
        LocalDateTime baslangic = etkinlik.getBaslangicZamani();
        LocalDateTime simdi = LocalDateTime.now();
        if (baslangic == null) return etkinlik;

        if (etkinlik.getDurum() == EtkinlikDurumu.PLANNED && !baslangic.isAfter(simdi)) {
            if (baslangic.plusHours(OTOMATIK_TAMAMLAMA_SAATI).isBefore(simdi)) {
                return tamamla(etkinlik);
            }
            aktiflestir(etkinlik);
        }
        if (etkinlik.getDurum() == EtkinlikDurumu.ACTIVE) {
            LocalDateTime taban = etkinlik.getBaslamaZamani() != null ? etkinlik.getBaslamaZamani() : baslangic;
            boolean sureDoldu = taban.plusHours(OTOMATIK_TAMAMLAMA_SAATI).isBefore(simdi);
            if (sureDoldu || tumKatilimcilarBitirdiMi(etkinlik)) {
                tamamla(etkinlik);
            }
        }
        return etkinlik;
    }

    public boolean tumKatilimcilarBitirdiMi(GrupEtkinligi etkinlik) {
        long bitirenSayisi = aktiviteRepository.countDistinctKullanicilarByEtkinlikId(etkinlik.getId());
        return etkinlik.getKatilimciSayisi() > 0 && bitirenSayisi >= etkinlik.getKatilimciSayisi();
    }

    public boolean bitirdiMi(GrupEtkinligi etkinlik, Kullanici kullanici) {
        return kullanici != null && aktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId(etkinlik.getId(), kullanici.getId());
    }

    private void durumuBildir(GrupEtkinligi etkinlik) {
        try {
            mesajSablonu.convertAndSend("/topic/event." + etkinlik.getId() + ".system",
                    (Object) Map.of("tur", etkinlik.getDurum().name(), "etkinlikId", etkinlik.getId()));
        } catch (Exception ignored) {
        }
    }

    // Hesap silinince bu bildirimler de aynı metinle bulunup silinir (HesapSilmeService)
    static String katildiMetni(String adSoyad) {
        return "👋 " + adSoyad + " gruba katıldı!";
    }

    static String ayrildiMetni(String adSoyad) {
        return adSoyad + " gruptan ayrıldı.";
    }

    private static boolean bosDegil(String s) {
        return s != null && !s.isBlank();
    }
}
