package com.ramazan.keepup.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "routes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Rota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false)
    private String baslik;

    @Column(name = "description", columnDefinition = "TEXT")
    private String aciklama;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false)
    private AktiviteTuru aktiviteTuru;

    @Column(name = "distance_km") private Double mesafeKm;
    @Column(name = "estimated_minutes") private Integer tahminiDakika;
    @Column(name = "elevation_gain") private Integer yukseklikKazanci;

    @Column(name = "start_location_name") private String baslangicKonumAdi;
    @Column(name = "end_location_name") private String bitisKonumAdi;

    @Column(name = "start_lat") private Double baslangicLat;
    @Column(name = "start_lng") private Double baslangicLng;
    @Column(name = "end_lat") private Double bitisLat;
    @Column(name = "end_lng") private Double bitisLng;

    // GeoJSON veya [[lat, lng], [lat, lng], ...] koordinat dizisi
    // TEXT (64 KB) uzun bir GPS izine yetmiyor
    @Column(name = "route_coordinates_json", columnDefinition = "MEDIUMTEXT")
    private String rotaKoordinatlariJson;

    @Column(name = "difficulty") @Builder.Default
    private String zorluk = "Orta"; // Kolay, Orta, Zor

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    private Kullanici kullanici;

    @Column(name = "creator_full_name") private String olusturanAdSoyad;
    @Column(name = "creator_handle") private String olusturanEtiket;
    @Column(name = "creator_avatar_url") private String olusturanAvatarUrl;

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    /** Sahibi sildi ama paylaşıldığı etkinlikler duruyor: listelerde görünmez, son etkinlik de silinince kayıt kalkar. */
    @JsonIgnore
    @Column(name = "deleted_at") private LocalDateTime silinmeZamani;

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
        if (kullanici != null) {
            if (olusturanAdSoyad == null) olusturanAdSoyad = kullanici.getAdSoyad();
            if (olusturanEtiket == null) olusturanEtiket = "@" + kullanici.getKullaniciAdi();
            if (olusturanAvatarUrl == null) olusturanAvatarUrl = kullanici.getAvatarUrl();
        }
        if (zorluk == null) {
            zorluk = "Orta";
        }
    }

    public String getOlusturanAdSoyad() {
        return (kullanici != null && kullanici.getAdSoyad() != null) ? kullanici.getAdSoyad() : olusturanAdSoyad;
    }

    public String getOlusturanEtiket() {
        return (kullanici != null && kullanici.getKullaniciAdi() != null) ? ("@" + kullanici.getKullaniciAdi()) : olusturanEtiket;
    }

    public String getOlusturanAvatarUrl() {
        return (kullanici != null && kullanici.getAvatarUrl() != null) ? kullanici.getAvatarUrl() : olusturanAvatarUrl;
    }
}
