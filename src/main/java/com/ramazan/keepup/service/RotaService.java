package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.ProfilRotasiYaniti;
import com.ramazan.keepup.data_transfer.RotaOlusturmaIstegi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.model.ProfilBolumu;
import com.ramazan.keepup.model.Rota;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.RotaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Kullanıcının kendi oluşturup kaydettiği rotalar.
 * Kayıtlı rotaları sahibi, bir de profilinden açtığı kişiler görür; paylaşılınca GrupEtkinligi olarak herkese açılır.
 */
@Service
@RequiredArgsConstructor
public class RotaService {

    private final RotaRepository rotaRepository;
    private final ProfilGorunurlukService profilGorunurlukService;
    private final KonumGizliligi konumGizliligi;

    public List<Rota> getKullaniciRotalari(Kullanici kullanici) {
        if (kullanici == null) return List.of();
        return rotaRepository.findByKullaniciIdAndSilinmeZamaniIsNullOrderByOlusturulmaZamaniDesc(kullanici.getId());
    }

    /** Bir profildeki kayıtlı rotalar; bakan kişi göremiyorsa boştur. Başkasına rotanın iki ucu gitmez, orası çoğu zaman evdir. */
    public List<ProfilRotasiYaniti> getProfilRotalari(Kullanici sahip, Kullanici bakan) {
        if (!profilGorunurlukService.gorebilirMi(ProfilBolumu.ROUTES, sahip, bakan)) return List.of();
        boolean kendisi = ProfilGorunurlukService.kendisiMi(sahip, bakan);
        return getKullaniciRotalari(sahip).stream()
                .map(r -> ProfilRotasiYaniti.of(r, kendisi ? r.getRotaKoordinatlariJson() : konumGizliligi.kirp(r.getRotaKoordinatlariJson()), !kendisi))
                .toList();
    }

    public Rota getRotaById(Long id) {
        return rotaRepository.findById(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Rota bulunamadı: " + id));
    }

    /** Rotayı yalnızca sahibi görebilir/paylaşabilir. */
    public Rota getSahipOlunanRota(Long id, Kullanici kullanici) {
        Rota rota = getRotaById(id);
        if (kullanici == null || rota.getKullanici() == null || !Objects.equals(rota.getKullanici().getId(), kullanici.getId())) {
            throw new ErisimEngellendiException("Bu rota size ait değil.");
        }
        if (rota.getSilinmeZamani() != null) throw new KaynakBulunamadiException("Bu rotayı sildin.");
        return rota;
    }

    @Transactional
    public Rota rotaOlustur(RotaOlusturmaIstegi istek, Kullanici sahip) {
        if (istek.getBaslik() == null || istek.getBaslik().isBlank()) {
            throw new HataliIstekException("Rota başlığı boş olamaz.");
        }
        if (istek.getRotaKoordinatlariJson() == null || istek.getRotaKoordinatlariJson().length() < 10
                || istek.getBaslangicLat() == null || istek.getBitisLat() == null) {
            throw new HataliIstekException("Harita üzerinde en az 2 nokta seçerek rotayı çizin.");
        }
        double mesafe = istek.getMesafeKm() != null ? istek.getMesafeKm() : 0.0;
        AktiviteTuru tur = istek.getAktiviteTuru() != null ? istek.getAktiviteTuru() : AktiviteTuru.RUNNING;

        Rota rota = Rota.builder()
                .kullanici(sahip)
                .baslik(istek.getBaslik().trim())
                .aciklama(istek.getAciklama())
                .aktiviteTuru(tur)
                .mesafeKm(Math.round(mesafe * 100.0) / 100.0)
                .tahminiDakika(istek.getTahminiDakika() != null ? istek.getTahminiDakika() : dakikaTahminEt(mesafe, tur))
                .yukseklikKazanci(istek.getYukseklikKazanci() != null ? istek.getYukseklikKazanci() : 0)
                .baslangicKonumAdi(bossaVarsayilan(istek.getBaslangicKonumAdi(), "Başlangıç Noktası"))
                .bitisKonumAdi(bossaVarsayilan(istek.getBitisKonumAdi(), "Bitiş Noktası"))
                .baslangicLat(istek.getBaslangicLat())
                .baslangicLng(istek.getBaslangicLng())
                .bitisLat(istek.getBitisLat())
                .bitisLng(istek.getBitisLng())
                .rotaKoordinatlariJson(istek.getRotaKoordinatlariJson())
                .zorluk(bossaVarsayilan(istek.getZorluk(), "Orta"))
                .olusturulmaZamani(LocalDateTime.now())
                .build();

        return rotaRepository.save(rota);
    }

    /** Aktivite türüne göre ortalama hızla tahmini süre (dakika). */
    public static int dakikaTahminEt(double km, AktiviteTuru tur) {
        double kmh = switch (tur) {
            case RUNNING -> 10.0;
            case CYCLING -> 20.0;
            case HIKING -> 4.0;
            case WALKING -> 5.0;
        };
        return (int) Math.max(1, Math.round(km / kmh * 60));
    }

    private static String bossaVarsayilan(String v, String varsayilan) {
        return (v == null || v.isBlank()) ? varsayilan : v.trim();
    }
}
