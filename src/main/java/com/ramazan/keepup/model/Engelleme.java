package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Bir üyenin başka bir üyeyi engellemesi. İki taraf da birbirini göremez, listede yalnızca engelleyen görür. */
@Entity
@Table(name = "user_blocks", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"blocker_id", "blocked_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Engelleme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocker_id", nullable = false)
    private Kullanici engelleyen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_id", nullable = false)
    private Kullanici engellenen;

    @Column(name = "created_at", nullable = false) private LocalDateTime olusturulmaZamani;
}
