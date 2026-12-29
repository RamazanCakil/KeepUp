package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.RotaOlusturmaIstegi;
import com.ramazan.keepup.model.Rota;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import com.ramazan.keepup.service.RotaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Kullanıcının kendi kayıtlı rotaları (giriş gerekir) */
@RestController
@RequestMapping("/api/routes")
@RequiredArgsConstructor
public class RotaRestController {

    private final RotaService rotaService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<Rota>> getRotalarim() {
        return ResponseEntity.ok(rotaService.getKullaniciRotalari(authService.kullaniciGerekli()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Rota> getRotaById(@PathVariable Long id) {
        return ResponseEntity.ok(rotaService.getSahipOlunanRota(id, authService.kullaniciGerekli()));
    }

    @PostMapping
    public ResponseEntity<Rota> rotaOlustur(@RequestBody RotaOlusturmaIstegi istek) {
        return ResponseEntity.ok(rotaService.rotaOlustur(istek, authService.kullaniciGerekli()));
    }

    /** Silmeden önce sorulan onayın metni: rota paylaşıldıysa etkinliklere ne olacağını anlatır */
    @GetMapping("/{id}/deletion")
    public ResponseEntity<Map<String, String>> rotaSilmeOzeti(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("aciklama", grupEtkinligiService.rotaSilmeOzeti(id, authService.kullaniciGerekli())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> rotaSil(@PathVariable Long id) {
        grupEtkinligiService.rotaSil(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of("basarili", true, "mesaj", "Rota silindi."));
    }
}
