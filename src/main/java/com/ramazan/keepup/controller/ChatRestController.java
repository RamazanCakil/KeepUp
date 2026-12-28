package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ChatMesajiGondermeIstegi;
import com.ramazan.keepup.model.ChatMesaji;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.BildirimService;
import com.ramazan.keepup.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/events/{etkinlikId}/messages")
@RequiredArgsConstructor
public class ChatRestController {

    private final ChatService chatService;
    private final BildirimService bildirimService;
    private final AuthService authService;

    /** Grup mesajları (yalnızca katılımcılar). ?after=ID ile yalnızca yeni mesajlar. */
    @GetMapping
    public ResponseEntity<List<ChatMesaji>> getMesajlar(@PathVariable Long etkinlikId,
                                                         @RequestParam(name = "sonra", required = false) Long sonra) {
        return ResponseEntity.ok(chatService.getSonrakiMesajlar(etkinlikId, sonra, authService.kullaniciGerekli()));
    }

    /** Sohbet ekranı açıkken: bu grubun "yeni mesaj" bildirimi okunmuş sayılır */
    @PostMapping("/read")
    public ResponseEntity<Void> okundu(@PathVariable Long etkinlikId) {
        bildirimService.sohbetOkundu(authService.kullaniciGerekli(), etkinlikId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public ResponseEntity<ChatMesaji> mesajGonder(@PathVariable Long etkinlikId,
                                                   @RequestBody ChatMesajiGondermeIstegi istek) {
        return ResponseEntity.ok(chatService.mesajGonder(etkinlikId, istek.getIcerik(), authService.kullaniciGerekli()));
    }
}
