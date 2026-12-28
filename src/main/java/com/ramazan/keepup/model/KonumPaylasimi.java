package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * Katılımcının, canlı konumunu üye olmayan bir yakınına göstermek için açtığı bağlantı. Konum burada saklanmaz.
 * Paylaşım bitince satır silinir ve bağlantı bir daha çalışmaz.
 */
@Entity
@Table(name = "location_shares", uniqueConstraints = @UniqueConstraint(name = "uk_location_share", columnNames = {"event_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KonumPaylasimi {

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

    /** Bağlantının tahmin edilemeyen kısmı (256 bit rastgele) */
    @ToString.Exclude
    @Column(name = "token", nullable = false, unique = true, length = 64)
    private String anahtar;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime olusturulmaZamani;
}
