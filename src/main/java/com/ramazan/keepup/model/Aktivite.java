package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "activities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Aktivite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private Kullanici kullanici;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "route_id")
    private Rota rota;

    // Bu aktivite bir grup etkinliği (paylaşılan rota) sırasında yapıldıysa
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private GrupEtkinligi grupEtkinligi;

    // Rotanın bitiş noktasına ulaşılarak mı tamamlandı?
    @Column(name = "route_completed") @Builder.Default
    private Boolean rotaTamamlandi = false;

    @Column(name = "title", nullable = false)
    private String baslik;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false)
    private AktiviteTuru aktiviteTuru;

    @Column(name = "distance_km") private Double mesafeKm;
    @Column(name = "duration_minutes") private Integer sureDakika;
    @Column(name = "duration_seconds") private Integer sureSaniye;
    @Column(name = "elevation_gain") private Integer yukseklikKazanci;
    @Column(name = "pace") private String tempo;
    @Column(name = "avg_speed") private String ortHiz;
    @Column(name = "max_speed") private String maksHiz;
    @Column(name = "calories") private Integer kalori;
    @Column(name = "step_count") private Integer adimSayisi;

    // TEXT (64 KB) uzun bir GPS izine yetmiyor
    @Column(name = "route_coordinates_json", columnDefinition = "MEDIUMTEXT")
    private String rotaKoordinatlariJson;

    @Column(name = "started_at") private LocalDateTime baslamaZamani;
    @Column(name = "completed_at") private LocalDateTime tamamlanmaZamani;

    @Column(name = "is_shared_as_post") @Builder.Default
    private Boolean postOlarakPaylasildi = false;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
        if (tamamlanmaZamani == null) {
            tamamlanmaZamani = LocalDateTime.now();
        }
        if (postOlarakPaylasildi == null) {
            postOlarakPaylasildi = false;
        }
    }
}
