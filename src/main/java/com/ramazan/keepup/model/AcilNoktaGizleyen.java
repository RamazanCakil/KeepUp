package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Başkasının acil durum kaydını kendi listesinden silen katılımcı. Kayıt diğerlerinde durur. */
@Entity
@Table(name = "emergency_point_hides", uniqueConstraints = @UniqueConstraint(name = "uk_emergency_point_hide", columnNames = {"point_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcilNoktaGizleyen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "point_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AcilNokta nokta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;
}
