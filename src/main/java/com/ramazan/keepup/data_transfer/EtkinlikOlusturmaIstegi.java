package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EtkinlikOlusturmaIstegi {
    private Long rotaId;
    private String baslik;
    private LocalDate etkinlikTarihi;
    private LocalTime etkinlikSaati;
    private String bulusmaNoktasi;
    private String uzunAciklama;
    private AktiviteTuru aktiviteTuru;
    private String zorluk;
    /** 3, 4, 5 ya da 6; null: sınırsız. Yalnızca paylaşırken seçilir, düzenlerken dikkate alınmaz. */
    private Integer kisiSarti;
    // Organizatör bilgileri (frontend localStorage'dan gönderir)
    private String organizatorAdSoyad;
    private String organizatorEtiket;
    private String organizatorAvatarUrl;
}
