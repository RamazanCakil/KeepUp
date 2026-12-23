package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KonumGuncellemeIstegi {
    private Long etkinlikId;
    private Long kullaniciId;
    private String kullaniciAdi;
    private String adSoyad;
    private String avatarUrl;

    private Double lat;
    private Double lng;
    private Double hiz;
    private Double rakim;
    private Double yon;

    // Kullanıcının o ana kadar gittiği mesafe ve rotadaki ilerleme yüzdesi (diğerleri görsün diye)
    private Double mesafeKm;
    private Integer ilerlemeYuzdesi;

    @Builder.Default
    private LocalDateTime zamanDamgasi = LocalDateTime.now();
}
