package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.EtkinlikOlusturmaIstegi;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class GrupEtkinligiRestController {

    private final GrupEtkinligiService grupEtkinligiService;
    private final AuthService authService;

    /** Rota üzerinde sahte konumla deneme; yayında kapalıdır */
    @Value("${keepup.simulasyon:true}")
    private boolean simulasyonAcik;

    @GetMapping
    public ResponseEntity<List<GrupEtkinligi>> getEtkinlikler() {
        return ResponseEntity.ok(grupEtkinligiService.getTumEtkinlikler(null, authService.mevcutKullaniciVeyaNull()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GrupEtkinligi> getEtkinlikById(@PathVariable Long id) {
        return ResponseEntity.ok(grupEtkinligiService.getGorunurEtkinlik(id, authService.mevcutKullaniciVeyaNull()));
    }

    /** Kayıtlı rotayı başlık/yer/zaman/açıklama ile paylaş */
    @PostMapping
    public ResponseEntity<GrupEtkinligi> etkinlikOlustur(@RequestBody EtkinlikOlusturmaIstegi istek) {
        return ResponseEntity.ok(grupEtkinligiService.etkinlikOlustur(istek, authService.kullaniciGerekli()));
    }

    /** Gruba katıl → otomatik olarak grup sohbetine eklenir */
    @PostMapping("/{id}/join")
    public ResponseEntity<Map<String, Object>> etkinligeKatil(@PathVariable Long id) {
        GrupEtkinligi etkinlik = grupEtkinligiService.etkinligeKatil(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of(
                "basarili", true,
                "etkinlikId", id,
                "katilimciSayisi", etkinlik.getKatilimciSayisi(),
                "chatUrl", "/chat/" + id
        ));
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<Map<String, Object>> etkinliktenAyril(@PathVariable Long id) {
        grupEtkinligiService.etkinliktenAyril(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of("basarili", true, "mesaj", "Gruptan ayrıldınız."));
    }

    /** PLANNED / ACTIVE / COMPLETED */
    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> getEtkinlikDurumu(@PathVariable Long id) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        GrupEtkinligi etkinlik = grupEtkinligiService.durumuGuncelle(grupEtkinligiService.getGorunurEtkinlik(id, ben));
        Map<String, Object> govde = new HashMap<>();
        govde.put("etkinlikId", id);
        govde.put("durum", etkinlik.getDurum().name());
        govde.put("baslangicZamani", etkinlik.getBaslangicZamani() != null ? etkinlik.getBaslangicZamani().toString() : null);
        govde.put("katilimciSayisi", etkinlik.getKatilimciSayisi());
        govde.put("bitirdiMi", grupEtkinligiService.bitirdiMi(etkinlik, ben));
        govde.put("simulasyonAcik", simulasyonAcik);
        return ResponseEntity.ok(govde);
    }

    /** Organizatör etkinliği hemen başlatabilir */
    @PostMapping("/{id}/start")
    public ResponseEntity<Map<String, Object>> etkinligiBaslat(@PathVariable Long id) {
        GrupEtkinligi etkinlik = grupEtkinligiService.etkinligiBaslat(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of("basarili", true, "durum", etkinlik.getDurum().name()));
    }
}
