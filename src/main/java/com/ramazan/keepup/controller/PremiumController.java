package com.ramazan.keepup.controller;

import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.OdemeDurumu;
import com.ramazan.keepup.model.ProfilTemasi;
import com.ramazan.keepup.model.Rota;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.GpxService;
import com.ramazan.keepup.service.IyzicoService;
import com.ramazan.keepup.service.PremiumService;
import com.ramazan.keepup.service.RotaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URI;

@Controller
@RequiredArgsConstructor
@Slf4j
public class PremiumController {

    private final PremiumService premiumService;
    private final AuthService authService;
    private final RotaService rotaService;
    private final GpxService gpxService;
    private final IyzicoService iyzicoService;

    /** Premium tanıtım, satın alma ve (üyeyse) tema seçme sayfası. Giriş yapmadan da görülebilir. */
    @GetMapping("/premium")
    public String premiumSayfasi(@RequestParam(name = "odeme", required = false) String odeme, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        model.addAttribute("fiyat", premiumService.getFiyat());
        model.addAttribute("sureGun", premiumService.getSureGun());
        model.addAttribute("odemeler", premiumService.getOdemeler(ben));
        model.addAttribute("odemeAcik", iyzicoService.isHazir());
        model.addAttribute("testModu", iyzicoService.isTestModu());
        model.addAttribute("odemeSonucu", odeme);
        model.addAttribute("temalar", ProfilTemasi.values());
        model.addAttribute("aktifMenu", "premium");
        return "premium";
    }

    /**
     * Ödeme bitince iyzico, kullanıcının tarayıcısını token ile buraya POST eder.
     * İstek başka siteden geldiği için oturum çerezi gelmez; ödemeyi token'dan buluruz.
     */
    @PostMapping("/premium/odeme-sonucu")
    public ResponseEntity<Void> odemeSonucu(@RequestParam(name = "token", defaultValue = "") String token) {
        String sonuc;
        try {
            OdemeDurumu durum = premiumService.sonucuIsle(token);
            sonuc = switch (durum) {
                case BASARILI -> "basarili";
                case BASARISIZ -> "basarisiz";
                case BEKLIYOR, INCELENIYOR -> "bekliyor";
            };
        } catch (RuntimeException e) {
            log.warn("Ödeme dönüşü işlenemedi: {}", e.getMessage());
            sonuc = "bekliyor"; // zamanlayıcı yeniden soracak
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create("/premium?odeme=" + sonuc)).build();
    }

    /** Kayıtlı rotayı GPX dosyası olarak indir (rota sahibi + Premium). Premium değilse tanıtım sayfasına gider. */
    @GetMapping("/routes/{id}/gpx")
    public ResponseEntity<byte[]> gpxIndir(@PathVariable Long id) {
        Kullanici ben = authService.kullaniciGerekli();
        Rota rota = rotaService.getSahipOlunanRota(id, ben);
        if (!ben.isPremiumMu()) {
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/premium")).build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/gpx+xml"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("keepup-rota-" + id + ".gpx").build().toString())
                .body(gpxService.rotadanGpx(rota));
    }
}
