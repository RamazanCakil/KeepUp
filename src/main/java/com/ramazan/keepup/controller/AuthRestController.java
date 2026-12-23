package com.ramazan.keepup.controller;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.AuthYaniti;
import com.ramazan.keepup.data_transfer.GirisIstegi;
import com.ramazan.keepup.data_transfer.HesapSilmeIstegi;
import com.ramazan.keepup.data_transfer.SifreYenilemeIstegi;
import com.ramazan.keepup.data_transfer.SifremiUnuttumIstegi;
import com.ramazan.keepup.data_transfer.KayitIstegi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.HesapSilmeService;
import com.ramazan.keepup.service.SifreSifirlamaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthRestController {

    /** Eksi süre: çerezin son kullanma tarihi olmaz, tarayıcı kapanınca silinir */
    private static final Duration TARAYICI_KAPANANA_KADAR = Duration.ofSeconds(-1);

    private final AuthService authService;
    private final SifreSifirlamaService sifreSifirlamaService;
    private final HesapSilmeService hesapSilmeService;

    @Value("${keepup.site-url:http://localhost:8080}")
    private String siteUrl;

    @PostMapping("/register")
    public ResponseEntity<ApiYaniti<AuthYaniti>> kayitOl(@Valid @RequestBody KayitIstegi istek, HttpServletRequest http) {
        AuthYaniti yanit = authService.kayitOl(istek, http.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, oturumCerezi(yanit.getToken(), TARAYICI_KAPANANA_KADAR).toString())
                .body(ApiYaniti.ok("Kayıt işlemi başarıyla tamamlandı.", yanit));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiYaniti<AuthYaniti>> login(@Valid @RequestBody GirisIstegi istek, HttpServletRequest http) {
        AuthYaniti yanit = authService.login(istek, http.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, oturumCerezi(yanit.getToken(), Boolean.TRUE.equals(istek.getBeniHatirla()) ? TokenService.GECERLILIK_SURESI : TARAYICI_KAPANANA_KADAR).toString())
                .body(ApiYaniti.ok("Giriş başarılı.", yanit));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiYaniti<Void>> logout() {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, oturumCerezi("", Duration.ZERO).toString())
                .body(ApiYaniti.ok("Çıkış yapıldı.", null));
    }

    /** Adres kayıtlı olsa da olmasa da aynı yanıtı verir. */
    @PostMapping("/sifremi-unuttum")
    public ResponseEntity<ApiYaniti<Void>> sifremiUnuttum(@Valid @RequestBody SifremiUnuttumIstegi istek, HttpServletRequest http) {
        sifreSifirlamaService.baglantiGonder(istek.getEmail(), http.getRemoteAddr());
        return ResponseEntity.ok(ApiYaniti.ok("Bu adresle kayıtlı bir hesap varsa şifre yenileme bağlantısını gönderdik. Gelen kutunu ve spam klasörünü kontrol et.", null));
    }

    @PostMapping("/sifre-yenile")
    public ResponseEntity<ApiYaniti<Void>> sifreYenile(@Valid @RequestBody SifreYenilemeIstegi istek, HttpServletRequest http) {
        sifreSifirlamaService.yeniSifreBelirle(istek.getToken(), istek.getYeniSifre(), http.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, oturumCerezi("", Duration.ZERO).toString())
                .body(ApiYaniti.ok("Şifren değişti. Yeni şifrenle giriş yapabilirsin.", null));
    }

    /** Oturumdaki kullanıcının hesabını kalıcı olarak siler; şifresini yeniden ister. */
    @PostMapping("/hesabimi-sil")
    public ResponseEntity<ApiYaniti<Void>> hesabimiSil(@Valid @RequestBody HesapSilmeIstegi istek) {
        hesapSilmeService.sil(authService.kullaniciGerekli().getId(), istek.getSifre());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, oturumCerezi("", Duration.ZERO).toString())
                .body(ApiYaniti.ok("Hesabın silindi.", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiYaniti<Kullanici>> getMevcutKullanici() {
        return ResponseEntity.ok(ApiYaniti.ok(authService.kullaniciGerekli()));
    }

    private ResponseCookie oturumCerezi(String deger, Duration maksSure) {
        return ResponseCookie.from(TokenService.CEREZ_ADI, deger)
                .httpOnly(true)
                .secure(siteUrl.trim().startsWith("https://")) // yayında çerez yalnızca HTTPS ile gönderilir
                .sameSite("Lax")
                .path("/")
                .maxAge(maksSure)
                .build();
    }
}
