package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * Bir katılımcının açık acil durum uyarısı. Konumu yalnızca uyarı açıkken saklanır: kişi uyarıyı kapatınca,
 * gruptan ayrılınca ya da 24 saat dolunca satır silinir. Düğmeye basılan yer AcilNokta'da kalır.
 */
@Entity
@Table(name = "emergency_alerts", uniqueConstraints = @UniqueConstraint(name = "uk_emergency_event_user", columnNames = {"event_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcilDurum {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private GrupEtkinligi etkinlik;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;

    /** Konum alınamadıysa üçü de null: uyarı konum beklenmeden gider */
    @Column(name = "lat") private Double lat;
    @Column(name = "lng") private Double lng;
    @Column(name = "location_at") private LocalDateTime konumZamani;

    /** Uyarının verildiği yer (konum sonradan bulunduysa bulunan ilk konum); kişi hareket etse de değişmez */
    @Column(name = "first_lat") private Double ilkLat;
    @Column(name = "first_lng") private Double ilkLng;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime zaman;
}
