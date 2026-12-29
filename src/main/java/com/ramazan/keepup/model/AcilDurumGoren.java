package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** Acil durum uyarısında "Gördüm"e basan katılımcı. Uyarıyı veren, kendisinden kimin haberi olduğunu buradan bilir. */
@Entity
@Table(name = "emergency_alert_views", uniqueConstraints = @UniqueConstraint(name = "uk_emergency_view", columnNames = {"alert_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcilDurumGoren {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alert_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AcilDurum acilDurum;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;

    /** Uyarıyı kendi ekranından kaldırdıysa ne zaman; uyarı diğerlerinde ve bildirimdeki sayfada durur */
    @Column(name = "hidden_at")
    private LocalDateTime gizlemeZamani;
}
