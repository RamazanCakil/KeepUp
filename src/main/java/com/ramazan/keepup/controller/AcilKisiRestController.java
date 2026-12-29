package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.AcilKisiBilgisi;
import com.ramazan.keepup.service.AcilKisiService;
import com.ramazan.keepup.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Acil durumda mesaj gönderilecek yakınlar; yalnızca üyenin kendisi okur ve değiştirir */
@RestController
@RequestMapping("/api/users/me/emergency-contacts")
@RequiredArgsConstructor
public class AcilKisiRestController {

    private final AcilKisiService acilKisiService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<AcilKisiBilgisi>> getKisiler() {
        return ResponseEntity.ok(acilKisiService.getKisiler(authService.kullaniciGerekli()));
    }

    @PutMapping
    public ResponseEntity<List<AcilKisiBilgisi>> kaydet(@RequestBody List<AcilKisiBilgisi> kisiler) {
        return ResponseEntity.ok(acilKisiService.kaydet(authService.kullaniciGerekli(), kisiler));
    }
}
