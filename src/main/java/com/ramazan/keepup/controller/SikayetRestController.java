package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.SikayetIstegi;
import com.ramazan.keepup.data_transfer.SikayetYaniti;
import com.ramazan.keepup.model.SikayetDurumu;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.SikayetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Şikayet gönderme (her üye) ve inceleme (/api/admin, yalnızca ADMIN) */
@RestController
@RequiredArgsConstructor
public class SikayetRestController {

    private final SikayetService sikayetService;
    private final AuthService authService;

    @PostMapping("/api/reports")
    public ApiYaniti<Void> sikayetEt(@Valid @RequestBody SikayetIstegi istek) {
        sikayetService.sikayetEt(istek, authService.kullaniciGerekli());
        return ApiYaniti.ok("Şikayetin alındı. İnceleyip gerekirse içeriği kaldıracağız.", null);
    }

    @GetMapping("/api/admin/reports")
    public ApiYaniti<List<SikayetYaniti>> getSikayetler(@RequestParam(name = "durum", defaultValue = "ACIK") SikayetDurumu durum) {
        return ApiYaniti.ok(sikayetService.getSikayetler(durum));
    }

    @PostMapping("/api/admin/reports/{id}/remove")
    public ApiYaniti<Void> icerigiKaldir(@PathVariable Long id) {
        sikayetService.icerigiKaldir(id);
        return ApiYaniti.ok("İçerik kaldırıldı.", null);
    }

    @PostMapping("/api/admin/reports/{id}/close")
    public ApiYaniti<Void> kapat(@PathVariable Long id) {
        sikayetService.kapat(id);
        return ApiYaniti.ok("Şikayet kapatıldı.", null);
    }

    @PostMapping("/api/admin/users/{id}/suspend")
    public ApiYaniti<Void> askiyaAl(@PathVariable Long id) {
        sikayetService.askiyaAl(id);
        return ApiYaniti.ok("Hesap askıya alındı.", null);
    }

    @DeleteMapping("/api/admin/users/{id}/suspend")
    public ApiYaniti<Void> askiyiKaldir(@PathVariable Long id) {
        sikayetService.askiyiKaldir(id);
        return ApiYaniti.ok("Hesap yeniden açıldı.", null);
    }
}
