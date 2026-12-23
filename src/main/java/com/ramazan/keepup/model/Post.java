package com.ramazan.keepup.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "posts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Strava Mimari Standardı: Kullanıcı ile İlişkisel Bağlantı (Foreign Key: user_id)
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    private Kullanici kullanici;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false)
    @Builder.Default
    private Gorunurluk gorunurluk = Gorunurluk.PUBLIC;

    @Column(name = "user_full_name") private String kullaniciAdSoyad;
    @Column(name = "user_handle") private String kullaniciEtiket; // Örn: @kanor_outdoor
    @Column(name = "user_avatar_url") private String kullaniciAvatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false)
    private AktiviteTuru aktiviteTuru;

    @Column(name = "title", nullable = false)
    private String baslik;

    @Column(name = "location") private String konum;

    @Column(name = "description", columnDefinition = "TEXT")
    private String aciklama;

    // İlham verici detaylı hikaye (Story)
    @Column(name = "story", columnDefinition = "TEXT")
    private String hikaye;

    // Ana kapak görseli
    @Column(name = "image_url", columnDefinition = "TEXT")
    private String gorselUrl;

    // Aşağı kaydırılabilir fotoğraf galerisi (Aktivite boyunca çekilen çoklu fotoğraflar)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "post_gallery_images", joinColumns = @JoinColumn(name = "post_id"))
    @Column(name = "image_url", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> galeriGorselleri = new ArrayList<>();

    // Bu rotayı birlikte tamamlayan grup üyeleri
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "post_participants", joinColumns = @JoinColumn(name = "post_id"))
    @Builder.Default
    private List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();

    // Rota GPS koordinatları (Leaflet harita çizimi için JSON: [[lat, lng], [lat, lng], ...])
    // TEXT (64 KB) uzun bir GPS izine yetmiyor
    @Column(name = "route_coordinates_json", columnDefinition = "MEDIUMTEXT")
    private String rotaKoordinatlariJson;

    // Aktivite Metrikleri
    @Column(name = "distance_km") private Double mesafeKm;
    @Column(name = "duration_minutes") private Integer sureDakika;
    @Column(name = "elevation_gain") private Integer yukseklikKazanci;
    @Column(name = "pace") private String tempo;
    @Column(name = "step_count") private Integer adimSayisi; // Adım sayısı (örn: 14500)
    @Column(name = "avg_speed") private String ortHiz;   // Ortalama Hız (örn: "11.2 km/s")
    @Column(name = "max_speed") private String maksHiz;   // Maksimum Hız (örn: "24.5 km/s")
    @Column(name = "calories") private Integer kalori;  // Yakılan Kalori (örn: 720)

    // Etkileşimler
    @Column(name = "like_count") @Builder.Default
    private Integer begeniSayisi = 0;

    @Column(name = "liked_by_me") @Builder.Default
    private Boolean benBegendim = false;

    @Column(name = "saved_count") @Builder.Default
    private Integer kaydedilmeSayisi = 0;

    @Column(name = "saved_by_me") @Builder.Default
    private Boolean benKaydettim = false;

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("olusturulmaZamani ASC")
    @JsonManagedReference
    @Builder.Default
    private List<Yorum> yorumlar = new ArrayList<>();

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
        if (begeniSayisi == null) begeniSayisi = 0;
        if (benBegendim == null) benBegendim = false;
        if (kaydedilmeSayisi == null) kaydedilmeSayisi = 0;
        if (benKaydettim == null) benKaydettim = false;
        if (gorunurluk == null) gorunurluk = Gorunurluk.PUBLIC;

        if (kullanici != null) {
            if (kullaniciAdSoyad == null) kullaniciAdSoyad = kullanici.getAdSoyad();
            if (kullaniciEtiket == null) kullaniciEtiket = "@" + kullanici.getKullaniciAdi();
            if (kullaniciAvatarUrl == null) kullaniciAvatarUrl = kullanici.getAvatarUrl();
        } else if (kullaniciAdSoyad != null && kullaniciEtiket == null) {
            kullaniciEtiket = "@" + kullaniciAdSoyad.toLowerCase().replaceAll("\\s+", "");
        }
    }

    public String getKullaniciAdSoyad() {
        return (kullanici != null && kullanici.getAdSoyad() != null) ? kullanici.getAdSoyad() : kullaniciAdSoyad;
    }

    public String getKullaniciEtiket() {
        return (kullanici != null && kullanici.getKullaniciAdi() != null) ? ("@" + kullanici.getKullaniciAdi()) : kullaniciEtiket;
    }

    public String getKullaniciAvatarUrl() {
        return (kullanici != null && kullanici.getAvatarUrl() != null) ? kullanici.getAvatarUrl() : kullaniciAvatarUrl;
    }

    public void yorumEkle(Yorum yorum) {
        yorumlar.add(yorum);
        yorum.setPost(this);
    }
}
