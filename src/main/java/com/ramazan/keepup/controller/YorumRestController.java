package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.ApiYaniti;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.Yorum;
import com.ramazan.keepup.service.AuthService;
import com.ramazan.keepup.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class YorumRestController {

    private final PostService postService;
    private final AuthService authService;

    @GetMapping("/post/{postId}")
    public ResponseEntity<ApiYaniti<List<Yorum>>> getPostYorumlari(@PathVariable Long postId) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        return ResponseEntity.ok(ApiYaniti.ok(postService.getYorumlar(postService.getPostById(postId, ben), ben)));
    }

    @DeleteMapping("/{yorumId}")
    public ResponseEntity<ApiYaniti<Void>> yorumSil(@PathVariable Long yorumId) {
        postService.yorumSil(yorumId, authService.kullaniciGerekli());
        return ResponseEntity.ok(ApiYaniti.ok("Yorum silindi.", null));
    }
}
