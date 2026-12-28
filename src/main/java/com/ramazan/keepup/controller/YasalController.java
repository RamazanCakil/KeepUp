package com.ramazan.keepup.controller;

import com.ramazan.keepup.config.SaticiBilgileri;
import com.ramazan.keepup.service.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Yasal sayfalar: herkes giriş yapmadan okuyabilir. */
@Controller
@RequiredArgsConstructor
public class YasalController {

    private final SaticiBilgileri satici;
    private final PremiumService premiumService;

    @GetMapping("/gizlilik")
    public String gizlilik(Model model) {
        return sayfa("gizlilik", model);
    }

    @GetMapping("/kullanim-kosullari")
    public String kullanimKosullari(Model model) {
        return sayfa("kullanim-kosullari", model);
    }

    @GetMapping("/mesafeli-satis")
    public String mesafeliSatis(Model model) {
        return sayfa("mesafeli-satis", model);
    }

    @GetMapping("/iade")
    public String iade(Model model) {
        return sayfa("iade", model);
    }

    @GetMapping("/hakkimizda")
    public String hakkimizda(Model model) {
        return sayfa("hakkimizda", model);
    }

    private String sayfa(String ad, Model model) {
        model.addAttribute("satici", satici);
        model.addAttribute("fiyat", premiumService.getFiyat());
        model.addAttribute("sureGun", premiumService.getSureGun());
        return "yasal/" + ad;
    }
}
