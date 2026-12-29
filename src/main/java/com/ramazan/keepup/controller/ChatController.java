package com.ramazan.keepup.controller;

import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.ChatService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Comparator;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final AuthService authService;

    /** Menüdeki "Sohbet": katıldığın gruplar. Hiç yoksa boş durum gösterilir. */
    @GetMapping("/chat")
    public String chatAnasayfa(Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        List<GrupEtkinligi> etkinliklerim = grupEtkinligiService.getKullaniciEtkinlikleri(ben);
        if (!etkinliklerim.isEmpty()) {
            GrupEtkinligi ilk = etkinliklerim.stream()
                    .filter(e -> !e.kapandiMi())
                    .min(Comparator.comparing(GrupEtkinligi::kisiBekleniyorMu)) // sohbeti açılmış olanlar önce
                    .orElse(etkinliklerim.get(0));
            return "redirect:/chat/" + ilk.getId();
        }
        model.addAttribute("etkinliklerim", etkinliklerim);
        model.addAttribute("aktifMenu", "chat");
        return "chat";
    }

    /** Belirli bir paylaşılan rotanın grup sohbeti (yalnızca katılımcılar) */
    @GetMapping("/chat/{etkinlikId}")
    public String etkinlikChatSayfasi(@PathVariable Long etkinlikId, Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        GrupEtkinligi etkinlik = grupEtkinligiService.getEtkinlikById(etkinlikId);
        if (!etkinlik.katilimciMi(ben)) {
            return "redirect:/events/" + etkinlikId;
        }
        etkinlik = grupEtkinligiService.durumuGuncelle(etkinlik);
        model.addAttribute("etkinlik", etkinlik);
        model.addAttribute("organizatorMu", etkinlik.organizatorMu(ben));
        model.addAttribute("mesajlar", etkinlik.kisiBekleniyorMu() ? List.of() : chatService.getMesajlar(etkinlikId, ben));
        model.addAttribute("etkinliklerim", grupEtkinligiService.getKullaniciEtkinlikleri(ben));
        model.addAttribute("aktifMenu", "chat");
        return "chat";
    }
}
