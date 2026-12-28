package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.KonumGuncellemeIstegi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.AktiviteKatilimcisi;
import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.ChatService;
import com.ramazan.keepup.service.CanliKonumService;
import com.ramazan.keepup.service.GuvenlikService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
    private final GuvenlikService guvenlikService;

    @GetMapping
    public ResponseEntity<ApiYaniti<List<KonumGuncellemeIstegi>>> getEtkinlikKonumlari(@PathVariable Long etkinlikId) {
        Kullanici ben = authService.kullaniciGerekli();
        // Ayrılan kişinin, ayrılırken yolda olan son konumu da gösterilmesin
        Set<Long> uyeler = chatService.katilimciGerekli(etkinlikId, ben).getKatilimcilar().stream()
                .map(AktiviteKatilimcisi::getKullaniciId).collect(Collectors.toSet());
        return ResponseEntity.ok(ApiYaniti.ok(canliKonumService.getEtkinlikAktifKonumlari(etkinlikId, ben).stream()
                .filter(k -> uyeler.contains(k.getKullaniciId())).toList()));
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
        guvenlikService.acilKonumunuTazele(etkinlikId, ben, istek.getLat(), istek.getLng());
        return ResponseEntity.ok(ApiYaniti.ok(canliKonumService.konumGuncelle(etkinlikId, ben, istek)));
    }
}
