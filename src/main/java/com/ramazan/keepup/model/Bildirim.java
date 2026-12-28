package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * Bir üyeye gösterilen bildirim. Ekranda yazan cümle burada saklanmaz, okunurken kurulur (BildirimService.yanitaDonustur);
 * sohbet mesajının metni de buraya kopyalanmaz.
 */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_user", columnList = "user_id, read_at"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Bildirim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Üye ya da etkinlik silinince bildirimlerini veritabanı kendisi siler
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici alici;

    /** Bildirime yol açan üye (mesajı yazan, gruba katılan). Etkinliğin kendisiyle ilgiliyse null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici yapan;

    /** Etkinlik tamamen kaldırıldıysa null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private GrupEtkinligi etkinlik;

    // Metin olarak saklanır: yeni bir tür eklenince veritabanı sütununu değiştirmek gerekmez
    @Column(name = "type", nullable = false, length = 30)
    private String tur;

    /** Okunmamış mesajlar tek bildirimde toplanır: kaç mesaj olduğu */
    @Column(name = "item_count", nullable = false) @Builder.Default
    private int adet = 1;

    /** Değişiklik ve kaldırma bildirimlerinde ne olduğu */
    @Column(name = "detail", length = 600)
    private String detay;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime zaman;

    @Column(name = "read_at")
    private LocalDateTime okunmaZamani;
}
