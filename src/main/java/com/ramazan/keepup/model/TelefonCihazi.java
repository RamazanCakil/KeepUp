package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** Mobil uygulamada telefon bildirimlerini açan üyenin cihazı. Bir cihaz aynı anda tek üyeye bağlıdır. */
@Entity
@Table(name = "push_devices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TelefonCihazi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;

    /** Expo'nun bu cihaza verdiği adres: ExponentPushToken[...] */
    @Column(name = "token", nullable = false, unique = true, length = 200)
    private String token;

    @Column(name = "registered_at", nullable = false)
    private LocalDateTime kayitZamani;
}
