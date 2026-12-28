package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.*;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.GuvenlikService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Canlı takipteki acil durum uyarısı, yakınla konum paylaşma ve gruptan uzaklaşma bilgisi */
@RestController
@RequiredArgsConstructor
public class GuvenlikRestController {

    private final GuvenlikService guvenlikService;
    private final AuthService authService;

    @GetMapping("/api/events/{etkinlikId}/safety")
    public ResponseEntity<GuvenlikYaniti> getDurum(@PathVariable Long etkinlikId) {
        return ResponseEntity.ok(guvenlikService.getDurum(etkinlikId, authService.kullaniciGerekli()));
    }

    /** Gruba acil durum uyarısı ver; açık uyarının konumunu yenilemek için de çağrılır */
    @PostMapping("/api/events/{etkinlikId}/emergency")
    public ResponseEntity<GuvenlikYaniti> acilDurumBildir(@PathVariable Long etkinlikId, @Valid @RequestBody(required = false) KonumIstegi konum) {
        Kullanici ben = authService.kullaniciGerekli();
        guvenlikService.acilDurumBildir(etkinlikId, ben, konum);
        return ResponseEntity.ok(guvenlikService.getDurum(etkinlikId, ben));
    }

    @DeleteMapping("/api/events/{etkinlikId}/emergency")
    public ResponseEntity<GuvenlikYaniti> acilDurumuKapat(@PathVariable Long etkinlikId) {
        Kullanici ben = authService.kullaniciGerekli();
        guvenlikService.acilDurumuKapat(etkinlikId, ben);
        return ResponseEntity.ok(guvenlikService.getDurum(etkinlikId, ben));
    }

    @PostMapping("/api/events/{etkinlikId}/emergency/{acilId}/seen")
    public ResponseEntity<GuvenlikYaniti> acilDurumuGordum(@PathVariable Long etkinlikId, @PathVariable Long acilId) {
        Kullanici ben = authService.kullaniciGerekli();
        guvenlikService.acilDurumuGordum(etkinlikId, acilId, ben);
        return ResponseEntity.ok(guvenlikService.getDurum(etkinlikId, ben));
    }

    /** Canlı konumu gösteren bağlantıyı aç. paylasimYolu sitenin adresinin sonuna eklenir */
    @PostMapping("/api/events/{etkinlikId}/location-share")
    public ResponseEntity<Map<String, String>> paylasimBaslat(@PathVariable Long etkinlikId) {
        return ResponseEntity.ok(Map.of("paylasimYolu", guvenlikService.paylasimBaslat(etkinlikId, authService.kullaniciGerekli())));
    }

    @DeleteMapping("/api/events/{etkinlikId}/location-share")
    public ResponseEntity<ApiYaniti<Void>> paylasimDurdur(@PathVariable Long etkinlikId) {
        guvenlikService.paylasimDurdur(etkinlikId, authService.kullaniciGerekli());
        return ResponseEntity.ok(ApiYaniti.ok("Paylaşım durdu, bağlantı artık çalışmıyor.", null));
    }

    /** Bağlantıyı açan yakın; giriş gerekmez. Anahtar adreste değil gövdede gelir ki sunucu kayıtlarına düşmesin */
    @PostMapping("/api/shared-location")
    public ResponseEntity<IzlenenKonumYaniti> izle(@Valid @RequestBody KonumIzlemeIstegi istek) {
        return ResponseEntity.ok(guvenlikService.izle(istek.anahtar()));
    }
}
