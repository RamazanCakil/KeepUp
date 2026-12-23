package com.ramazan.keepup.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "chat_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMesaji {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    @JsonBackReference
    private GrupEtkinligi grupEtkinligi;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sender_id")
    @JsonIgnore
    private Kullanici gonderen;

    @Column(name = "sender_full_name") private String gonderenAdSoyad;
    @Column(name = "sender_handle") private String gonderenEtiket;
    @Column(name = "sender_avatar_url") private String gonderenAvatarUrl;

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String icerik;

    @Column(name = "sent_at") private LocalDateTime gonderilmeZamani;

    @Column(name = "is_system_message") @Builder.Default
    private Boolean sistemMesajiMi = false;

    @PrePersist
    public void kaydetmedenOnce() {
        if (gonderilmeZamani == null) {
            gonderilmeZamani = LocalDateTime.now();
        }
        if (sistemMesajiMi == null) {
            sistemMesajiMi = false;
        }
        if (gonderen != null) {
            if (gonderenAdSoyad == null) gonderenAdSoyad = gonderen.getAdSoyad();
            if (gonderenEtiket == null) gonderenEtiket = "@" + gonderen.getKullaniciAdi();
            if (gonderenAvatarUrl == null) gonderenAvatarUrl = gonderen.getAvatarUrl();
        }
    }

    public String getGonderenAdSoyad() {
        return (gonderen != null && gonderen.getAdSoyad() != null) ? gonderen.getAdSoyad() : gonderenAdSoyad;
    }

    public String getGonderenEtiket() {
        return (gonderen != null && gonderen.getKullaniciAdi() != null) ? ("@" + gonderen.getKullaniciAdi()) : gonderenEtiket;
    }

    public String getGonderenAvatarUrl() {
        return (gonderen != null && gonderen.getAvatarUrl() != null) ? gonderen.getAvatarUrl() : gonderenAvatarUrl;
    }

    public Long getGonderenId() {
        return gonderen != null ? gonderen.getId() : null;
    }
}
