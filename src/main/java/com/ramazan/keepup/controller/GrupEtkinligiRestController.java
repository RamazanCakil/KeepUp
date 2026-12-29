package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.EtkinlikYaniti;
import com.ramazan.keepup.data_transfer.EtkinlikOlusturmaIstegi;
import com.ramazan.keepup.data_transfer.ListeFiltresi;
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
    public ResponseEntity<List<EtkinlikYaniti>> getEtkinlikler(ListeFiltresi filtre) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        return ResponseEntity.ok(grupEtkinligiService.yanitlaraDonustur(grupEtkinligiService.getTumEtkinlikler(filtre, ben), ben));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EtkinlikYaniti> getEtkinlikById(@PathVariable Long id) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        return ResponseEntity.ok(grupEtkinligiService.yanitaDonustur(grupEtkinligiService.getGorunurEtkinlik(id, ben), ben));
    }

    /** Kayıtlı rotayı başlık/yer/zaman/açıklama ile paylaş */
    @PostMapping
    public ResponseEntity<EtkinlikYaniti> etkinlikOlustur(@RequestBody EtkinlikOlusturmaIstegi istek) {
        Kullanici ben = authService.kullaniciGerekli();
        return ResponseEntity.ok(grupEtkinligiService.yanitaDonustur(grupEtkinligiService.etkinlikOlustur(istek, ben), ben));
    }

    /** Gruba katıl → otomatik olarak grup sohbetine eklenir; kişi sayısı tamamlanmadıysa sohbet yerine etkinlik sayfası açılır */
    @PostMapping("/{id}/join")
    public ResponseEntity<Map<String, Object>> etkinligeKatil(@PathVariable Long id) {
        GrupEtkinligi etkinlik = grupEtkinligiService.etkinligeKatil(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of(
                "basarili", true,
                "etkinlikId", id,
                "katilimciSayisi", etkinlik.getKatilimciSayisi(),
                "kisiBekleniyor", etkinlik.kisiBekleniyorMu(),
                "chatUrl", (etkinlik.kisiBekleniyorMu() ? "/events/" : "/chat/") + id
        ));
    }

    /** Etkinlik başlamadan, sürerken ya da bittikten sonra gruptan ayrıl */
    @PostMapping("/{id}/leave")
    public ResponseEntity<Map<String, Object>> etkinliktenAyril(@PathVariable Long id) {
        boolean silindi = grupEtkinligiService.etkinliktenAyril(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of("basarili", true, "mesaj", "Gruptan ayrıldın.", "etkinlikSilindi", silindi));
    }

    /** Organizatör, başlamamış etkinliğin bilgilerini değiştirir */
    @PutMapping("/{id}")
    public ResponseEntity<EtkinlikYaniti> etkinligiDuzenle(@PathVariable Long id, @RequestBody EtkinlikOlusturmaIstegi istek) {
        Kullanici ben = authService.kullaniciGerekli();
        return ResponseEntity.ok(grupEtkinligiService.yanitaDonustur(grupEtkinligiService.etkinligiDuzenle(id, istek, ben), ben));
    }

    /** Organizatör, başlamamış etkinliği iptal eder; sohbeti açık kalır */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Object>> etkinligiIptalEt(@PathVariable Long id) {
        GrupEtkinligi etkinlik = grupEtkinligiService.etkinligiIptalEt(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(Map.of("basarili", true, "mesaj", "Etkinlik iptal edildi.", "durum", etkinlik.getDurum().name()));
    }

    /** PLANNED / ACTIVE / COMPLETED / CANCELLED */
    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> getEtkinlikDurumu(@PathVariable Long id) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        GrupEtkinligi etkinlik = grupEtkinligiService.durumuGuncelle(grupEtkinligiService.getGorunurEtkinlik(id, ben));
        Map<String, Object> govde = new HashMap<>();
        govde.put("etkinlikId", id);
        govde.put("durum", etkinlik.getDurum().name());
        govde.put("baslangicZamani", etkinlik.getBaslangicZamani() != null ? etkinlik.getBaslangicZamani().toString() : null);
        govde.put("katilimciSayisi", etkinlik.getKatilimciSayisi());
        govde.put("kisiSarti", etkinlik.getKisiSarti());
        govde.put("kisiBekleniyor", etkinlik.kisiBekleniyorMu());
        govde.put("katilimciMi", etkinlik.katilimciMi(ben));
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
