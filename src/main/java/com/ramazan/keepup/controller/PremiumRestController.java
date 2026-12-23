package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.OdemeBaslatmaIstegi;
import com.ramazan.keepup.data_transfer.PremiumDurumYaniti;
import com.ramazan.keepup.data_transfer.PremiumIstatistikYaniti;
import com.ramazan.keepup.data_transfer.TemaSecmeIstegi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.OdemeDurumu;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.IyzicoService;
import com.ramazan.keepup.service.PremiumService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Map;

@RestController
@RequestMapping("/api/premium")
@RequiredArgsConstructor
public class PremiumRestController {

    private final PremiumService premiumService;
    private final AuthService authService;
    private final IyzicoService iyzicoService;

    /** Premium ekranının verisi (mobil uygulama). Giriş yapmadan da görülebilir. */
    @GetMapping
    public ResponseEntity<ApiYaniti<PremiumDurumYaniti>> durum() {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        return ResponseEntity.ok(ApiYaniti.ok(PremiumDurumYaniti.builder()
                .fiyat(premiumService.getFiyat())
                .sureGun(premiumService.getSureGun())
                .odemeAcik(iyzicoService.isHazir())
                .testModu(iyzicoService.isTestModu())
                .premiumMu(ben != null && ben.isPremiumMu())
                .bitis(ben != null ? ben.getPremiumBitis() : null)
                .aktifTema(ben != null ? ben.getAktifTema() : null)
                .odemeler(premiumService.getOdemeler(ben).stream()
                        .map(o -> new PremiumDurumYaniti.Odeme(
                                o.getOdemeZamani() != null ? o.getOdemeZamani() : o.getOlusturulmaZamani(),
                                o.getTutar(), o.isTest(), o.getDurum() == OdemeDurumu.INCELENIYOR))
                        .toList())
                .build()));
    }

    /** Profildeki "İstatistikler" sekmesi (Premium, mobil uygulama) */
    @GetMapping("/statistics")
    public ResponseEntity<ApiYaniti<PremiumIstatistikYaniti>> istatistikler() {
        Kullanici ben = authService.kullaniciGerekli();
        premiumService.premiumGerekli(ben);
        return ResponseEntity.ok(ApiYaniti.ok(premiumService.getIstatistikler(ben)));
    }

    /** Ödemeyi başlat; tarayıcı dönen adresteki iyzico ödeme sayfasına gider */
    @PostMapping("/buy")
    public ResponseEntity<ApiYaniti<Map<String, String>>> odemeBaslat(@Valid @RequestBody OdemeBaslatmaIstegi bilgi, HttpServletRequest istek) {
        String adres = premiumService.odemeBaslat(authService.kullaniciGerekli(), bilgi, istek.getRemoteAddr(),
                ServletUriComponentsBuilder.fromContextPath(istek).toUriString());
        return ResponseEntity.ok(ApiYaniti.ok(Map.of("odemeSayfasi", adres)));
    }

    /** Son ödemenin durumu: BASARILI, BASARISIZ, BEKLIYOR ya da INCELENIYOR (mobil uygulama) */
    @PostMapping("/check")
    public ResponseEntity<ApiYaniti<OdemeDurumu>> sonOdemeyiKontrolEt() {
        return ResponseEntity.ok(ApiYaniti.ok(premiumService.sonOdemeyiKontrolEt(authService.kullaniciGerekli())));
    }

    /**
     * iyzico'nun sunucudan sunucuya bildirimi (giriş gerektirmez).
     * İçindeki duruma güvenmeyiz: token bizdeyse gerçek sonucu iyzico'ya kendimiz sorarız,
     * bu yüzden sahte bir bildirim üyelik açamaz.
     */
    @PostMapping("/iyzico-webhook")
    public ResponseEntity<Void> iyzicoBildirimi(@RequestBody Map<String, Object> bildirim) {
        if (bildirim.get("token") instanceof String token) premiumService.sonucuIsle(token);
        return ResponseEntity.ok().build();
    }

    /** Profil kapağı temasını değiştir (Premium) */
    @PutMapping("/theme")
    public ResponseEntity<ApiYaniti<Void>> temaSec(@Valid @RequestBody TemaSecmeIstegi istek) {
        premiumService.temaSec(authService.kullaniciGerekli(), istek.getTema());
        return ResponseEntity.ok(ApiYaniti.ok("Profil teman güncellendi.", null));
    }
}
