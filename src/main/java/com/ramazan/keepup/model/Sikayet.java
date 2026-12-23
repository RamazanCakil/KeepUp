package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Bir üyenin şikayet ettiği içerik. İçerik sonradan silinse de yönetici ne yazdığını görebilsin diye metni saklanır. */
@Entity
@Table(name = "reports", indexes = {
        @Index(name = "idx_reports_status", columnList = "status, created_at"),
        @Index(name = "idx_reports_target", columnList = "target_type, target_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sikayet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id", nullable = false)
    private Kullanici sikayetEden;

    /** İçeriğin sahibi */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_user_id", nullable = false)
    private Kullanici sikayetEdilen;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private SikayetTuru tur;

    @Column(name = "target_id", nullable = false)
    private Long hedefId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 20)
    private SikayetNedeni neden;

    @Column(name = "description", length = 500)
    private String aciklama;

    @Column(name = "content_snapshot", columnDefinition = "TEXT")
    private String icerikMetni;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SikayetDurumu durum;

    @Column(name = "created_at", nullable = false) private LocalDateTime olusturulmaZamani;
    @Column(name = "resolved_at") private LocalDateTime sonuclanmaZamani;
}
