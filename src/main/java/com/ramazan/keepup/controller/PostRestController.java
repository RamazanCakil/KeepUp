package com.ramazan.keepup.controller;

import jakarta.validation.Valid;
import com.ramazan.keepup.data_transfer.GorunurlukIstegi;
import com.ramazan.keepup.data_transfer.ListeFiltresi;
import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.data_transfer.YorumOlusturmaIstegi;
import com.ramazan.keepup.data_transfer.PostYaniti;
import com.ramazan.keepup.model.Post;
import com.ramazan.keepup.model.Yorum;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Gönderiler aktivitelerden oluşturulur: POST /api/activities/{id}/share
 */
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostRestController {

    private final PostService postService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<PostYaniti>> getPostlar(ListeFiltresi filtre,
                                                       @RequestParam(name = "once", required = false) Long once,
                                                       @RequestParam(name = "adet", required = false) Integer adet) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        // adet verilmezse tüm liste döner (en yakına göre sıralama telefonda yapılır, hepsi gerekir)
        List<Post> postlar = adet == null ? postService.getAkis(filtre, ben) : postService.getAkisParcasi(filtre, ben, once, Math.clamp(adet, 1, 100));
        return ResponseEntity.ok(postService.yanitlaraDonustur(postlar, ben));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostYaniti> getPostById(@PathVariable Long id) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        return ResponseEntity.ok(postService.yanitlaraDonustur(List.of(postService.getPostById(id, ben)), ben).get(0));
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<Map<String, Object>> begeniDegistir(@PathVariable Long id) {
        return ResponseEntity.ok(postService.begeniDegistir(id, authService.kullaniciGerekli()));
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<Yorum> yorumEkle(@PathVariable Long id, @RequestBody YorumOlusturmaIstegi istek) {
        Kullanici ben = authService.kullaniciGerekli();
        return ResponseEntity.ok(postService.yorumEkle(id, istek.getIcerik(), ben));
    }

    /** Gönderiyi kimler görsün: PUBLIC, FOLLOWERS ya da PRIVATE */
    @PutMapping("/{id}/visibility")
    public ResponseEntity<ApiYaniti<Void>> gorunurlukDegistir(@PathVariable Long id, @Valid @RequestBody GorunurlukIstegi istek) {
        postService.gorunurlukDegistir(id, istek.gorunurluk(), authService.kullaniciGerekli());
        return ResponseEntity.ok(ApiYaniti.ok("Gönderinin görünürlüğü değişti: " + istek.gorunurluk().getGorunenAd() + ".", null));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiYaniti<Void>> postSil(@PathVariable Long id) {
        postService.postSil(id, authService.kullaniciGerekli());
        return ResponseEntity.ok(ApiYaniti.ok("Gönderi silindi.", null));
    }
}
