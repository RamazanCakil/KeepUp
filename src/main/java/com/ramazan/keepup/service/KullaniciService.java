package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class KullaniciService {

    private final KullaniciRepository kullaniciRepository;
    private final DosyaDepolamaService dosyaDepolamaService;
    private final EngellemeService engellemeService;

    public Optional<Kullanici> idIleBul(Long id) {
        return kullaniciRepository.findById(id).filter(k -> k.getSilinmeZamani() == null);
    }

    public Kullanici getByKullaniciAdi(String kullaniciAdi) {
        return kullaniciRepository.findByKullaniciAdi(kullaniciAdi)
                .filter(k -> k.getSilinmeZamani() == null)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı: " + kullaniciAdi));
    }

    /** Beni engelleyen ya da askıya alınmış kişinin profili yokmuş gibi davranır; benim engellediğim açılır (engeli kaldırabilmem için). */
    public Kullanici getGorunurProfil(Kullanici kullanici, Kullanici bakan) {
        if (engellemeService.engelledimMi(bakan, kullanici.getId()) || !engellemeService.gizliMi(kullanici, bakan)) return kullanici;
        throw new KaynakBulunamadiException("Kullanıcı bulunamadı: " + kullanici.getKullaniciAdi());
    }

    /** Profil bilgilerini günceller (ad, biyografi, konum, profil fotoğrafı). */
    @Transactional
    public Kullanici profilGuncelle(Long kullaniciId, Map<String, String> govde) {
        Kullanici kullanici = kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"));
        if (govde.containsKey("adSoyad")) {
            String ad = govde.get("adSoyad") == null ? "" : govde.get("adSoyad").trim();
            if (ad.isEmpty()) throw new HataliIstekException("Ad Soyad boş olamaz.");
            kullanici.setAdSoyad(ad);
        }
        if (govde.containsKey("bio")) kullanici.setBio(kirpVeyaNull(govde.get("bio")));
        if (govde.containsKey("konum")) kullanici.setKonum(kirpVeyaNull(govde.get("konum")));
        if (govde.containsKey("avatarUrl")) {
            String avatar = kirpVeyaNull(govde.get("avatarUrl"));
            // Dış adres kabul edilseydi profili görüntüleyen herkesin IP adresi o siteye giderdi
            if (avatar != null && !avatar.equals(kullanici.getAvatarUrl()) && !dosyaDepolamaService.kendiDosyasiMi(avatar, kullaniciId)) {
                throw new HataliIstekException("Profil fotoğrafını yükleyerek seçmelisin.");
            }
            kullanici.setAvatarUrl(avatar);
        }
        return kullaniciRepository.save(kullanici);
    }

    /** Aktivite geçmişini kimlerin göreceğini değiştirir. */
    @Transactional
    public void aktiviteGorunurluguDegistir(Long kullaniciId, Gorunurluk gorunurluk) {
        kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"))
                .setAktiviteGorunurlugu(gorunurluk);
    }

    private static String kirpVeyaNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
