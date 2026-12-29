package com.ramazan.keepup.controller;

import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.DenemeSinirlayici;
import com.ramazan.keepup.service.DosyaDepolamaService;
import com.ramazan.keepup.service.GorselKucultucu;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

/** Fotoğraf yükleme (giriş gerekir — GuvenlikConfig /api/** kuralı) */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class DosyaYuklemeController {

    private final DosyaDepolamaService dosyaDepolamaService;
    private final AuthService authService;
    private final DenemeSinirlayici denemeSinirlayici;

    @PostMapping
    public ResponseEntity<Map<String, Object>> dosyaYukle(@RequestParam("dosya") MultipartFile dosya,
                                                          @RequestParam(name = "avatar", defaultValue = "false") boolean avatar) {
        Kullanici ben = authService.kullaniciGerekli();
        String anahtar = "yukleme:" + ben.getId();
        denemeSinirlayici.kontrolEt(anahtar, 60);
        denemeSinirlayici.say(anahtar, Duration.ofHours(1));
        String url = dosyaDepolamaService.gorselKaydet(dosya, ben.getId(), avatar ? GorselKucultucu.AVATAR : GorselKucultucu.FOTOGRAF);
        return ResponseEntity.ok(Map.of("basarili", true, "url", url));
    }
}
