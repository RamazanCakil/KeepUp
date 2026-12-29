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

    @JsonIgnore // yönetici hesabının hangisi olduğu dışarıdan görülmesin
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

    /** Yeni üyede e-postadaki bağlantı onaylanana kadar true. Bu özellikten önceki üyelerde null'dır, doğrulanmış sayılırlar. */
    @JsonIgnore
    @Column(name = "email_unverified") private Boolean epostaDogrulanmadi;

    /** Kullanım koşullarını kabul ettiği an ve kabul ettiği metnin sürümü */
    @JsonIgnore
    @Column(name = "terms_accepted_at") private LocalDateTime kosullarKabulZamani;
    @JsonIgnore
    @Column(name = "terms_version", length = 20) private String kosullarSurumu;
    /** 18 yaşını doldurduğunu beyan ettiği an */
    @JsonIgnore
    @Column(name = "adult_declared_at") private LocalDateTime yasBeyanZamani;

    /** İki adımlı girişin gizli anahtarı (Base32); kurulmadıysa null */
    @JsonIgnore @ToString.Exclude
    @Column(name = "totp_secret", length = 64) private String totpAnahtari;
    /** Kabul edilen son kodun zaman adımı: aynı kod ikinci kez kullanılamaz */
    @JsonIgnore
    @Column(name = "totp_last_step") private Long totpSonAdim;

    // Premium üyeliğin bittiği an; hiç alınmadıysa null
    @JsonIgnore
    @Column(name = "premium_until") private LocalDateTime premiumBitis;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "profile_theme", length = 30) private ProfilTemasi profilTemasi;

    // Profilin bölümlerini kimlerin göreceği; seçim yapılmadıysa null'dır, ProfilBolumu'ndaki varsayılan geçerlidir
    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "activity_visibility", length = 30) private Gorunurluk aktiviteGorunurlugu;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "planned_events_visibility", length = 30) private Gorunurluk planlananGorunurlugu;
    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "completed_events_visibility", length = 30) private Gorunurluk tamamlananGorunurlugu;
    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "routes_visibility", length = 30) private Gorunurluk rotaGorunurlugu;
    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @Column(name = "statistics_visibility", length = 30) private Gorunurluk istatistikGorunurlugu;

    public Gorunurluk gorunurluk(ProfilBolumu bolum) {
        Gorunurluk secilen = switch (bolum) {
            case ACTIVITIES -> aktiviteGorunurlugu;
            case PLANNED_EVENTS -> planlananGorunurlugu;
            case COMPLETED_EVENTS -> tamamlananGorunurlugu;
            case ROUTES -> rotaGorunurlugu;
            case STATISTICS -> istatistikGorunurlugu;
        };
        return secilen != null ? secilen : bolum.getVarsayilan();
    }

    public void gorunurlukSec(ProfilBolumu bolum, Gorunurluk secim) {
        switch (bolum) {
            case ACTIVITIES -> aktiviteGorunurlugu = secim;
            case PLANNED_EVENTS -> planlananGorunurlugu = secim;
            case COMPLETED_EVENTS -> tamamlananGorunurlugu = secim;
            case ROUTES -> rotaGorunurlugu = secim;
            case STATISTICS -> istatistikGorunurlugu = secim;
        }
    }

    /** E-posta adresi henüz onaylanmamış mı? Onaylanana kadar giriş yapılamaz ve hesap kimseye görünmez. */
    @JsonIgnore
    public boolean isDogrulamaBekliyor() {
        return Boolean.TRUE.equals(epostaDogrulanmadi);
    }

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
