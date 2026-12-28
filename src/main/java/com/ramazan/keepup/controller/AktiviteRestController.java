package com.ramazan.keepup.controller;

import java.util.Arrays;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.data_transfer.AktiviteOzetiYaniti;
import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.AktiviteBitirmeIstegi;
import com.ramazan.keepup.service.AktiviteService;
import com.ramazan.keepup.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class AktiviteRestController {

    private final AktiviteService aktiviteService;
    private final AuthService authService;

    /** Aktiviteyi tamamla ve aktivite geçmişine kaydet */
    @PostMapping("/finish")
    public ResponseEntity<ApiYaniti<AktiviteOzetiYaniti>> aktiviteyiBitir(@Valid @RequestBody AktiviteBitirmeIstegi istek) {
        AktiviteOzetiYaniti yanit = aktiviteService.aktiviteyiBitir(authService.kullaniciGerekli(), istek);
        return ResponseEntity.ok(ApiYaniti.ok("Aktivite tamamlandı ve geçmişinize kaydedildi! 🏆", yanit));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiYaniti<List<AktiviteOzetiYaniti>>> getAktivitelerim() {
        return ResponseEntity.ok(ApiYaniti.ok(aktiviteService.getKullaniciAktiviteleri(authService.kullaniciGerekli().getId())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiYaniti<AktiviteOzetiYaniti>> getAktiviteById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiYaniti.ok(aktiviteService.ozeteDonustur(
                aktiviteService.getSahipOlunanAktivite(id, authService.kullaniciGerekli()))));
    }

    /** Geçmişteki aktiviteyi fotoğraf(lar) ve rota ile akışta paylaş */
    @PostMapping("/{id}/share")
    public ResponseEntity<ApiYaniti<AktiviteOzetiYaniti>> postOlarakPaylas(@PathVariable Long id,
                                                                         @RequestBody Map<String, Object> govde) {
        String baslik = govde.get("baslik") instanceof String s ? s : null;
        String hikaye = govde.get("hikaye") instanceof String s ? s : null;
        List<String> gorseller = govde.get("gorseller") instanceof List<?> l
                ? l.stream().filter(String.class::isInstance).map(String.class::cast).toList()
                : List.of();
        Gorunurluk gorunurluk = null;
        if (govde.get("gorunurluk") instanceof String s) {
            // Anlaşılmayan bir seçim sessizce "herkese açık" sayılmasın
            gorunurluk = Arrays.stream(Gorunurluk.values()).filter(g -> g.name().equals(s)).findFirst()
                    .orElseThrow(() -> new HataliIstekException("Gönderiyi kimlerin göreceğini seç."));
        }
        AktiviteOzetiYaniti paylasilan = aktiviteService.aktiviteyiPostOlarakPaylas(id, authService.kullaniciGerekli(), baslik, hikaye, gorseller, gorunurluk);
        return ResponseEntity.ok(ApiYaniti.ok("Aktivite akışta paylaşıldı!", paylasilan));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiYaniti<Void>> sil(@PathVariable Long id) {
        aktiviteService.aktiviteSil(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(ApiYaniti.ok("Aktivite silindi.", null));
    }
}
