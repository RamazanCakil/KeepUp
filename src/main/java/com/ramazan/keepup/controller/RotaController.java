package com.ramazan.keepup.controller;

import com.ramazan.keepup.model.*;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.GrupEtkinligiService;
import com.ramazan.keepup.service.RotaService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class RotaController {

    private final RotaService rotaService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final AuthService authService;

    /** Rota üzerinde sahte konumla deneme; yayında kapalıdır */
    @Value("${keepup.simulasyon:true}")
    private boolean simulasyonAcik;

    /** Paylaşılan rotalar: herkes görebilir, giriş yapan katılabilir */
    @GetMapping("/routes")
    public String rotalarSayfasi(@RequestParam(name = "tur", required = false) AktiviteTuru tur, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        model.addAttribute("paylasilanRotalar", grupEtkinligiService.getTumEtkinlikler(tur, ben));
        model.addAttribute("kayitliRotalarim", rotaService.getKullaniciRotalari(ben));
        model.addAttribute("aktiviteTurleri", AktiviteTuru.values());
        model.addAttribute("seciliTur", tur);
        model.addAttribute("aktifMenu", "routes");
        return "rotalar";
    }

    /** Haritadan yeni rota çizme */
    @GetMapping("/routes/create")
    public String rotaOlusturSayfasi(Model model) {
        model.addAttribute("aktiviteTurleri", AktiviteTuru.values());
        model.addAttribute("aktifMenu", "routes");
        return "rota-olustur";
    }

    /** Kayıtlı rotaya başlık, yer, zaman ve açıklama ekleyip paylaşma (yalnızca rota sahibi) */
    @GetMapping("/routes/{id}/share")
    public String rotaPaylasSayfasi(@PathVariable Long id, Model model) {
        Rota rota = rotaService.getSahipOlunanRota(id, authService.kullaniciGerekli());
        model.addAttribute("rota", rota);
        model.addAttribute("aktiviteTurleri", AktiviteTuru.values());
        model.addAttribute("aktifMenu", "routes");
        return "rota-paylas";
    }

    /** Paylaşılan rota detayı & gruba katıl */
    @GetMapping("/events/{id}")
    public String etkinlikDetaySayfasi(@PathVariable Long id, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        GrupEtkinligi etkinlik = grupEtkinligiService.durumuGuncelle(grupEtkinligiService.getGorunurEtkinlik(id, ben));
        model.addAttribute("etkinlik", etkinlik);
        model.addAttribute("rota", etkinlik.getRota());
        model.addAttribute("katilimciMi", etkinlik.katilimciMi(ben));
        model.addAttribute("organizatorMu", etkinlik.organizatorMu(ben));
        model.addAttribute("bitirdiMi", grupEtkinligiService.bitirdiMi(etkinlik, ben));
        model.addAttribute("aktifMenu", "routes");
        return "etkinlik-detay";
    }

    /** Canlı takip ekranı (yalnızca katılımcılar) */
    @GetMapping({"/live/{etkinlikId}"})
    public String canliAktivite(@PathVariable Long etkinlikId, Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        GrupEtkinligi etkinlik = grupEtkinligiService.durumuGuncelle(grupEtkinligiService.getEtkinlikById(etkinlikId));
        if (!etkinlik.katilimciMi(ben)) {
            return "redirect:/events/" + etkinlikId;
        }
        model.addAttribute("simulasyonAcik", simulasyonAcik);
        model.addAttribute("etkinlik", etkinlik);
        model.addAttribute("rota", etkinlik.getRota());
        model.addAttribute("bitirdiMi", grupEtkinligiService.bitirdiMi(etkinlik, ben));
        model.addAttribute("organizatorMu", etkinlik.organizatorMu(ben));
        model.addAttribute("aktifMenu", "routes");
        return "canli-aktivite";
    }

    @GetMapping("/live")
    public String canliAnasayfa() {
        return "redirect:/chat";
    }
}
