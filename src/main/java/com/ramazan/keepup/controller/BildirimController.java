package com.ramazan.keepup.controller;

import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.BildirimService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class BildirimController {

    private final BildirimService bildirimService;
    private final AuthService authService;

    /** Üst menüdeki zil */
    @GetMapping("/bildirimler")
    public String bildirimlerSayfasi(Model model) {
        model.addAttribute("bildirimler", bildirimService.getBildirimler(authService.kullaniciGerekli()));
        model.addAttribute("aktifMenu", "bildirimler");
        return "bildirimler";
    }
}
