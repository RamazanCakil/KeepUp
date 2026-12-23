package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RotaOlusturmaIstegi {
    private String baslik;
    private String aciklama;
    private AktiviteTuru aktiviteTuru;
    private Double mesafeKm;
    private Integer tahminiDakika;
    private Integer yukseklikKazanci;
    private String baslangicKonumAdi;
    private String bitisKonumAdi;
    private Double baslangicLat;
    private Double baslangicLng;
    private Double bitisLat;
    private Double bitisLng;
    private String rotaKoordinatlariJson;
    private String zorluk;
}
