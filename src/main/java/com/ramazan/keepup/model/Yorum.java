package com.ramazan.keepup.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "comments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Yorum {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    @JsonIgnore
    private Kullanici kullanici;

    @Column(name = "user_full_name") private String kullaniciAdSoyad;
    @Column(name = "user_avatar_url") private String kullaniciAvatarUrl;

    @Column(name = "content", length = 1000, nullable = false)
    private String icerik;

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    @JsonBackReference
    private Post post;

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
        if (kullanici != null) {
            if (kullaniciAdSoyad == null) kullaniciAdSoyad = kullanici.getAdSoyad();
            if (kullaniciAvatarUrl == null) kullaniciAvatarUrl = kullanici.getAvatarUrl();
        }
    }

    public String getKullaniciAdSoyad() {
        return (kullanici != null && kullanici.getAdSoyad() != null) ? kullanici.getAdSoyad() : kullaniciAdSoyad;
    }

    public String getKullaniciAvatarUrl() {
        return (kullanici != null && kullanici.getAvatarUrl() != null) ? kullanici.getAvatarUrl() : kullaniciAvatarUrl;
    }

    public Long getKullaniciId() {
        return kullanici != null ? kullanici.getId() : null;
    }

    public boolean isKullaniciPremiumMu() {
        return kullanici != null && kullanici.isPremiumMu();
    }

    public String getKullaniciAdi() {
        return kullanici != null ? kullanici.getKullaniciAdi() : null;
    }
}
