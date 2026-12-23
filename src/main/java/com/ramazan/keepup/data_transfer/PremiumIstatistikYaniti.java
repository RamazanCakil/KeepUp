package com.ramazan.keepup.data_transfer;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/** Premium üyelerin profilindeki "İstatistikler" sekmesinin verisi. */
@Data
@Builder
public class PremiumIstatistikYaniti {
    private List<Hafta> haftalar;      // eskiden yeniye son 8 hafta
    private double buAyKm;
    private double gecenAyKm;
    private double enUzunMesafeKm;
    private String enUzunSure;         // kayıt yoksa "-"
    private String enYuksekOrtHiz;     // kayıt yoksa "-"

    @Data
    @Builder
    public static class Hafta {
        private String etiket;         // haftanın pazartesisi, ör. "22 Ara"
        private double km;
        private int yuzde;             // en yüksek haftaya göre çubuk yüksekliği (0-100)
        private boolean etiketGoster;  // çubuk üstünde değer yazılsın mı (en yüksek hafta ve bu hafta)
    }
}
