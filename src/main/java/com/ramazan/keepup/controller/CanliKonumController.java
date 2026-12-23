package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.KonumGuncellemeIstegi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.ChatService;
import com.ramazan.keepup.service.CanliKonumService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Canlı konum: katılımcı konumunu POST eder, herkes diğerlerinin son konumunu çeker
 * (ayrıca /topic/event.{id}.location WebSocket kanalından anlık yayınlanır).
 */
@RestController
@RequestMapping("/api/events/{etkinlikId}/live-locations")
@RequiredArgsConstructor
public class CanliKonumController {

    private final CanliKonumService canliKonumService;
    private final ChatService chatService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<ApiYaniti<List<KonumGuncellemeIstegi>>> getEtkinlikKonumlari(@PathVariable Long etkinlikId) {
        Kullanici ben = authService.kullaniciGerekli();
        chatService.katilimciGerekli(etkinlikId, ben);
        return ResponseEntity.ok(ApiYaniti.ok(canliKonumService.getEtkinlikAktifKonumlari(etkinlikId, ben)));
    }

    @PostMapping
    public ResponseEntity<ApiYaniti<KonumGuncellemeIstegi>> konumGuncelle(@PathVariable Long etkinlikId,
                                                                          @RequestBody KonumGuncellemeIstegi istek) {
        Kullanici ben = authService.kullaniciGerekli();
        GrupEtkinligi etkinlik = chatService.katilimciGerekli(etkinlikId, ben);
        if (etkinlik.getDurum() != EtkinlikDurumu.ACTIVE) {
            throw new HataliIstekException("Etkinlik şu an aktif değil.");
        }
        if (istek.getLat() == null || istek.getLng() == null) {
            throw new HataliIstekException("Konum bilgisi eksik.");
        }
        return ResponseEntity.ok(ApiYaniti.ok(canliKonumService.konumGuncelle(etkinlikId, ben, istek)));
    }
}
