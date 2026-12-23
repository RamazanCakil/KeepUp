package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "follows", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"follower_id", "following_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Takip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Takip eden kullanıcı
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "follower_id", nullable = false)
    private Kullanici takipci;

    // Takip edilen kullanıcı
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "following_id", nullable = false)
    private Kullanici takipEdilen;

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) {
            olusturulmaZamani = LocalDateTime.now();
        }
    }
}
