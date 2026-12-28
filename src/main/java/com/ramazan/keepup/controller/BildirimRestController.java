package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.BildirimYaniti;
import com.ramazan.keepup.data_transfer.TelefonCihaziIstegi;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.BildirimService;
import com.ramazan.keepup.service.GuvenlikService;
import com.ramazan.keepup.service.TelefonBildirimService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class BildirimRestController {

    private final BildirimService bildirimService;
    private final TelefonBildirimService telefonBildirimService;
    private final AuthService authService;
    private final GuvenlikService guvenlikService;

    @GetMapping
    public ResponseEntity<List<BildirimYaniti>> getBildirimler() {
        return ResponseEntity.ok(bildirimService.getBildirimler(authService.kullaniciGerekli()));
    }

    /** Zil simgesindeki sayı ve gruplarındaki açık acil durum uyarıları: ikisi de her sayfada görünür */
    @GetMapping("/count")
    public ResponseEntity<Map<String, Object>> getSayi() {
        Kullanici ben = authService.kullaniciGerekli();
        return ResponseEntity.ok(Map.of("okunmamis", bildirimService.getOkunmamisSayisi(ben),
                "telefonBildirimiAcik", telefonBildirimService.isAcik(),
                "acilDurumlar", guvenlikService.getAcikUyarilar(ben)));
    }

    /** Bildirim listesi açılınca çağrılır. sonId: listedeki en büyük bildirim no */
    @PostMapping("/read")
    public ResponseEntity<ApiYaniti<Void>> okundu(@RequestParam("sonId") Long sonId) {
        bildirimService.okundu(authService.kullaniciGerekli(), sonId);
        return ResponseEntity.ok(ApiYaniti.ok("Bildirimler okundu.", null));
    }

    /** Mobil uygulama: bu telefona bildirim gönderilmesini aç / kapat */
    @PostMapping("/devices")
    public ResponseEntity<ApiYaniti<Void>> cihazEkle(@Valid @RequestBody TelefonCihaziIstegi istek) {
        telefonBildirimService.cihazEkle(authService.kullaniciGerekli(), istek.token());
        return ResponseEntity.ok(ApiYaniti.ok("Telefon bildirimleri açıldı.", null));
    }

    @DeleteMapping("/devices")
    public ResponseEntity<ApiYaniti<Void>> cihazCikar(@Valid @RequestBody TelefonCihaziIstegi istek) {
        telefonBildirimService.cihazCikar(authService.kullaniciGerekli(), istek.token());
        return ResponseEntity.ok(ApiYaniti.ok("Telefon bildirimleri kapandı.", null));
    }
}
