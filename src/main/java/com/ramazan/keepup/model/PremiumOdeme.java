package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** iyzico üzerinden yapılan Premium ödemesi. Kart bilgisi, TC kimlik no ve adres burada TUTULMAZ. */
@Entity
@Table(name = "premium_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PremiumOdeme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Kullanici kullanici;

    /** iyzico'ya conversationId ve basketId olarak gönderilen, bize ait sipariş numarası */
    @Column(name = "order_no", nullable = false, unique = true, length = 36)
    private String siparisNo;

    @Column(name = "iyzico_token", unique = true)
    private String token;

    /** iyzico panelinde ödemeyi bulmak / iade etmek için */
    @Column(name = "iyzico_payment_id", length = 50)
    private String iyzicoOdemeNo;

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal tutar;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private OdemeDurumu durum;

    /** iyzico sandbox (test) ortamında yapıldıysa true: gerçek para çekilmemiştir */
    @Column(name = "is_test", nullable = false)
    private boolean test;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime olusturulmaZamani;

    /** Alıcının onayladığı mesafeli satış metninin sürümü; onay anı created_at ile aynıdır */
    @Column(name = "contract_version", length = 20)
    private String sozlesmeSurumu;
    @Column(name = "paid_at")
    private LocalDateTime odemeZamani;

    @Column(name = "valid_until")
    private LocalDateTime gecerlilikBitisi;
}
