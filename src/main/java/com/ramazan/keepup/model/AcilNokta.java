package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * Acil durum düğmesine basılan yer. Uyarı kapanınca AcilDurum silinir, bu kayıt kalır: gruptakiler bildirimden açıp
 * nerede basıldığını görür. Aktivite bitince silinebilir, kimse silmezse bildirimlerle aynı sürede silinir.
 */
@Entity
@Table(name = "emergency_points", indexes = @Index(name = "idx_emergency_points_event", columnList = "event_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcilNokta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private GrupEtkinligi etkinlik;

    /** Düğmeye basan */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;

    /** Konum hiç alınamadıysa ikisi de null */
    @Column(name = "lat") private Double lat;
    @Column(name = "lng") private Double lng;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime zaman;

    /** Uyarının kapandığı an; açıksa null */
    @Column(name = "closed_at")
    private LocalDateTime kapanmaZamani;
}
