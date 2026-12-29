package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.AktiviteOzetiYaniti;
import com.ramazan.keepup.data_transfer.EtkinlikYaniti;
import com.ramazan.keepup.data_transfer.ProfilGorunurlukIstegi;
import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.KisiYaniti;
import com.ramazan.keepup.data_transfer.PostYaniti;
import com.ramazan.keepup.data_transfer.PremiumIstatistikYaniti;
import com.ramazan.keepup.data_transfer.ProfilRotasiYaniti;
import com.ramazan.keepup.data_transfer.KullaniciProfiliYaniti;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.ProfilBolumu;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.RotaRepository;
import com.ramazan.keepup.service.AktiviteService;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.EngellemeService;
import com.ramazan.keepup.service.TakipService;
import com.ramazan.keepup.service.PostService;
import com.ramazan.keepup.service.PremiumService;
import com.ramazan.keepup.service.ProfilGorunurlukService;
import com.ramazan.keepup.service.RotaService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import com.ramazan.keepup.service.KullaniciService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class KullaniciRestController {

    private final KullaniciService kullaniciService;
    private final TakipService takipService;
    private final AuthService authService;
    private final AktiviteRepository aktiviteRepository;
    private final RotaRepository rotaRepository;
    private final PostService postService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final EngellemeService engellemeService;
    private final AktiviteService aktiviteService;
    private final RotaService rotaService;
    private final PremiumService premiumService;
    private final ProfilGorunurlukService profilGorunurlukService;

    /**
     * Kullanıcı profilini ve Strava tarzı özet istatistiklerini getirir.
     */
    @GetMapping("/{id}/profile")
    public ResponseEntity<ApiYaniti<KullaniciProfiliYaniti>> getKullaniciProfili(@PathVariable Long id) {
        Kullanici kullanici = profiliAcikKullanici(id);

        Kullanici mevcut = authService.mevcutKullaniciVeyaNull();
        boolean benMi = mevcut != null && mevcut.getId().equals(kullanici.getId());
        boolean takipEdiliyorMu = (mevcut != null && !mevcut.getId().equals(kullanici.getId()))
                && takipService.takipEdiyorMu(mevcut.getId(), kullanici.getId());

        Double toplamMesafe = aktiviteRepository.sumMesafeByKullaniciId(kullanici.getId());
        Long toplamSure = aktiviteRepository.sumSureDakikaByKullaniciId(kullanici.getId());
        Long toplamKalori = aktiviteRepository.sumKaloriByKullaniciId(kullanici.getId());
        Long toplamAdim = aktiviteRepository.sumAdimSayisiByKullaniciId(kullanici.getId());
        long aktiviteSayisi = aktiviteRepository.countByKullaniciId(kullanici.getId());
        long rotaSayisi = rotaRepository.findByKullaniciIdAndSilinmeZamaniIsNullOrderByOlusturulmaZamaniDesc(kullanici.getId()).size();

        Set<ProfilBolumu> acikBolumler = profilGorunurlukService.acikBolumler(kullanici, mevcut);

        KullaniciProfiliYaniti yanit = KullaniciProfiliYaniti.builder()
                .id(kullanici.getId())
                .kullaniciAdi(kullanici.getKullaniciAdi())
                .adSoyad(kullanici.getAdSoyad())
                .avatarUrl(kullanici.getAvatarUrl())
                .premiumMu(kullanici.isPremiumMu())
                .tema(kullanici.getAktifTema())
                .bio(kullanici.getBio())
                .konum(kullanici.getKonum())
                .olusturulmaZamani(kullanici.getOlusturulmaZamani())
                .takipciSayisi(takipService.getTakipciSayisi(kullanici.getId()))
                .takipEdilenSayisi(takipService.getTakipEdilenSayisi(kullanici.getId()))
                .takipEdiliyorMu(takipEdiliyorMu)
                .engelledimMi(engellemeService.engelledimMi(mevcut, kullanici.getId()))
                .acikBolumler(acikBolumler)
                .gorunurlukler(benMi ? profilGorunurlukService.secimler(kullanici) : null)
                .toplamAktivite(aktiviteSayisi)
                .toplamMesafeKm(toplamMesafe != null ? Math.round(toplamMesafe * 10.0) / 10.0 : 0.0)
                .toplamSureDakika(toplamSure != null ? toplamSure : 0L)
                .toplamKalori(toplamKalori != null ? toplamKalori : 0L)
                .toplamAdim(toplamAdim != null ? toplamAdim : 0L)
                .kayitliRotaSayisi(acikBolumler.contains(ProfilBolumu.ROUTES) ? rotaSayisi : null)
                .build();

        return ResponseEntity.ok(ApiYaniti.ok(yanit));
    }

    /** Profildeki "Gönderiler" sekmesi (mobil uygulama) */
    @GetMapping("/{id}/posts")
    public ResponseEntity<List<PostYaniti>> getKullaniciPostlari(@PathVariable Long id) {
        profiliAcikKullanici(id);
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        if (engellemeService.engelledimMi(ben, id)) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(postService.yanitlaraDonustur(postService.getKullaniciPostlari(id, ben), ben));
    }

    /** Profildeki "Etkinlikler" sekmesi ve uygulamadaki sohbet listesi (mobil uygulama) */
    @GetMapping("/{id}/events")
    public ResponseEntity<List<EtkinlikYaniti>> getKullaniciEtkinlikleri(@PathVariable Long id) {
        Kullanici kullanici = profiliAcikKullanici(id), ben = authService.mevcutKullaniciVeyaNull();
        if (engellemeService.engelledimMi(ben, id)) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(grupEtkinligiService.yanitlaraDonustur(grupEtkinligiService.getKullaniciEtkinlikleri(kullanici, ben), ben));
    }

    /** Profildeki "Aktivite Geçmişi" sekmesi; sahibi bakan kişiye açmadıysa boş döner (mobil uygulama) */
    @GetMapping("/{id}/activities")
    public ResponseEntity<List<AktiviteOzetiYaniti>> getKullaniciAktiviteleri(@PathVariable Long id) {
        return ResponseEntity.ok(aktiviteService.getProfilAktiviteleri(profiliAcikKullanici(id), authService.mevcutKullaniciVeyaNull()));
    }

    /** Profildeki "Rotalar" sekmesi; sahibi bakan kişiye açmadıysa boş döner (mobil uygulama) */
    @GetMapping("/{id}/routes")
    public ResponseEntity<List<ProfilRotasiYaniti>> getKullaniciRotalari(@PathVariable Long id) {
        return ResponseEntity.ok(rotaService.getProfilRotalari(profiliAcikKullanici(id), authService.mevcutKullaniciVeyaNull()));
    }

    /** Profildeki "İstatistikler" sekmesi; sahibi Premium değilse ya da bakan kişiye açmadıysa veri null'dır (mobil uygulama) */
    @GetMapping("/{id}/statistics")
    public ResponseEntity<ApiYaniti<PremiumIstatistikYaniti>> getKullaniciIstatistikleri(@PathVariable Long id) {
        return ResponseEntity.ok(ApiYaniti.ok(premiumService.getProfilIstatistikleri(profiliAcikKullanici(id), authService.mevcutKullaniciVeyaNull())));
    }

    /** Profilimin bir bölümünü (geçmiş, etkinlikler, rotalar, istatistikler) kimler görebilir? */
    @PutMapping("/me/profile-visibility")
    public ResponseEntity<ApiYaniti<Void>> gorunurlukDegistir(@Valid @RequestBody ProfilGorunurlukIstegi istek) {
        profilGorunurlukService.degistir(authService.kullaniciGerekli().getId(), istek.bolum(), istek.gorunurluk());
        return ResponseEntity.ok(ApiYaniti.ok(istek.bolum().getNeyi() + " görebilecekler: " + istek.gorunurluk().getGorunenAd(), null));
    }

    /** Silinmiş, askıya alınmış ya da beni engellemiş hesapların profili açılmaz. */
    private Kullanici profiliAcikKullanici(Long id) {
        Kullanici kullanici = kullaniciService.idIleBul(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı: " + id));
        return kullaniciService.getGorunurProfil(kullanici, authService.mevcutKullaniciVeyaNull());
    }

    /** Engellediğim kişiler */
    @GetMapping("/me/blocked")
    public ResponseEntity<ApiYaniti<List<Kullanici>>> getEngellediklerim() {
        return ResponseEntity.ok(ApiYaniti.ok(engellemeService.getEngellediklerim(authService.kullaniciGerekli())));
    }

    @PostMapping("/{id}/block")
    public ResponseEntity<ApiYaniti<Void>> engelle(@PathVariable Long id) {
        engellemeService.engelle(authService.kullaniciGerekli(), id);
        return ResponseEntity.ok(ApiYaniti.ok("Kullanıcı engellendi.", null));
    }

    @DeleteMapping("/{id}/block")
    public ResponseEntity<ApiYaniti<Void>> engeliKaldir(@PathVariable Long id) {
        engellemeService.engeliKaldir(authService.kullaniciGerekli(), id);
        return ResponseEntity.ok(ApiYaniti.ok("Engel kaldırıldı.", null));
    }

    /** Kendi profil bilgilerini güncelle (ad, biyografi, konum, profil fotoğrafı) */
    @PutMapping("/me")
    public ResponseEntity<ApiYaniti<Kullanici>> beniGuncelle(@RequestBody Map<String, String> govde) {
        Kullanici ben = authService.kullaniciGerekli();
        return ResponseEntity.ok(ApiYaniti.ok("Profil güncellendi.", kullaniciService.profilGuncelle(ben.getId(), govde)));
    }

    /**
     * Bir sporcuyu takip et.
     */
    @PostMapping("/{id}/follow")
    public ResponseEntity<ApiYaniti<Map<String, Object>>> kullaniciTakipEt(@PathVariable Long id) {
        Kullanici mevcut = authService.kullaniciGerekli();
        boolean takipEdildi = takipService.kullaniciTakipEt(mevcut.getId(), id);

        long yeniTakipciSayisi = takipService.getTakipciSayisi(id);
        return ResponseEntity.ok(ApiYaniti.ok(
                takipEdildi ? "Kullanıcı başarıyla takip edildi." : "Zaten takip ediyorsunuz.",
                Map.of("takipEdiliyorMu", true, "takipciSayisi", yeniTakipciSayisi)
        ));
    }

    /**
     * Bir sporcuyu takipten çık.
     */
    @DeleteMapping("/{id}/follow")
    public ResponseEntity<ApiYaniti<Map<String, Object>>> kullaniciTakiptenCik(@PathVariable Long id) {
        Kullanici mevcut = authService.kullaniciGerekli();
        boolean takiptenCikildi = takipService.kullaniciTakiptenCik(mevcut.getId(), id);

        long yeniTakipciSayisi = takipService.getTakipciSayisi(id);
        return ResponseEntity.ok(ApiYaniti.ok(
                takiptenCikildi ? "Takipten çıkıldı." : "Zaten takip etmiyordunuz.",
                Map.of("takipEdiliyorMu", false, "takipciSayisi", yeniTakipciSayisi)
        ));
    }

    /** Üst menüdeki büyüteç: ada ya da kullanıcı adına göre kişi arama */
    @GetMapping("/search")
    public ResponseEntity<ApiYaniti<List<KisiYaniti>>> kisiAra(@RequestParam(name = "q", defaultValue = "") String q) {
        return ResponseEntity.ok(ApiYaniti.ok(takipService.kisiAra(q, authService.kullaniciGerekli())));
    }

    /** Takipçilerim; liste yalnızca sahibine açılır. */
    @GetMapping("/me/followers")
    public ResponseEntity<ApiYaniti<List<KisiYaniti>>> getTakipcilerim() {
        return ResponseEntity.ok(ApiYaniti.ok(takipService.getTakipcilerim(authService.kullaniciGerekli())));
    }

    /** Takip ettiklerim; liste yalnızca sahibine açılır. */
    @GetMapping("/me/following")
    public ResponseEntity<ApiYaniti<List<KisiYaniti>>> getTakipEttiklerim() {
        return ResponseEntity.ok(ApiYaniti.ok(takipService.getTakipEttiklerim(authService.kullaniciGerekli())));
    }

    /**
     * Yalnızca takip edilen sporcuların gönderileri (Following Feed).
     */
    @GetMapping("/feed/following")
    public ResponseEntity<ApiYaniti<List<PostYaniti>>> getTakipAkisi() {
        Kullanici mevcut = authService.kullaniciGerekli();
        return ResponseEntity.ok(ApiYaniti.ok(postService.yanitlaraDonustur(takipService.getTakipAkisi(mevcut), mevcut)));
    }
}
