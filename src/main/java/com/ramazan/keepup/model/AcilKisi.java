package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Üyenin acil durumda mesaj göndereceği yakını. Yalnızca üyenin kendisi görür; KeepUp bu numaraya kendisi mesaj göndermez. */
@Entity
@Table(name = "emergency_contacts", indexes = @Index(name = "idx_emergency_contacts_user", columnList = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcilKisi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kullanici kullanici;

    @Column(name = "name", nullable = false, length = 60)
    private String ad;

    /** Ülke koduyla: +905321234567 */
    @ToString.Exclude
    @Column(name = "phone", nullable = false, length = 20)
    private String telefon;
}
