package com.ramazan.keepup.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Kullanici {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String kullaniciAdi;

    @Column(name = "full_name", nullable = false, length = 150)
    private String adSoyad;

    @JsonIgnore
    @Column(unique = true, length = 150)
    private String email;

    @Column(name = "password") @JsonIgnore
    private String sifre;

    @Column(length = 500)
    private String avatarUrl;

    @Column(length = 1000)
    private String bio;

    @Column(name = "location") private String konum;

    @Column(name = "role") @Builder.Default
    private String rol = "USER";

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    /** KVKK aydınlatma metnini okuduğunu işaretlediği an */
    @JsonIgnore
    @Column(name = "privacy_notice_at") private LocalDateTime aydinlatmaZamani;
    /**
     * Hesap silindiyse zamanı. Yalnızca saklanması zorunlu siparişi olan hesapların satırı kalır:
     * kişisel bilgileri boşaltılmıştır, giriş yapılamaz ve profili açılmaz.
     */
    @JsonIgnore
    @Column(name = "deleted_at") private LocalDateTime silinmeZamani;

    /** Yönetici hesabı askıya aldıysa zamanı: giriş yapılamaz, içerikleri görünmez */
    @JsonIgnore
    @Column(name = "suspended_at") private LocalDateTime askiyaAlinmaZamani;

    // Premium üyeliğin bittiği an; hiç alınmadıysa null
    @JsonIgnore
    @Column(name = "premium_until") private LocalDateTime premiumBitis;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "profile_theme", length = 30) private ProfilTemasi profilTemasi;

    public boolean isPremiumMu() {
        return premiumBitis != null && premiumBitis.isAfter(LocalDateTime.now());
    }

    /** Üyelik bitince seçilen tema saklanır ama varsayılan gösterilir. */
    @JsonIgnore
    public ProfilTemasi getAktifTema() {
        return isPremiumMu() && profilTemasi != null ? profilTemasi : ProfilTemasi.ZUMRUT;
    }

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
        if (rol == null) {
            rol = "USER";
        }
    }
}
