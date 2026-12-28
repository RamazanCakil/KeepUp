package com.ramazan.keepup.config;

import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Tüm Thymeleaf sayfalarına oturumdaki kullanıcıyı "currentUser" olarak ekler.
 * Giriş yapılmamışsa null'dır; şablonlar buna göre "Giriş Yap" ya da profil avatarını gösterir.
 */
@ControllerAdvice(annotations = Controller.class)
@RequiredArgsConstructor
public class AktifKullaniciAdvice {

    private final AuthService authService;

    @ModelAttribute("mevcutKullanici")
    public Kullanici mevcutKullanici() {
        return authService.mevcutKullaniciVeyaNull();
    }

    /** Oturum iki adımlı girişle açılmış bir yönetici oturumu mu? */
    @ModelAttribute("yoneticiMi")
    public boolean yoneticiMi() {
        return authService.yoneticiOturumuMu();
    }
}
