package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.model.Rota;
import lombok.Builder;
import lombok.Data;

/** Profildeki kayıtlı rota. Açıklama, yer adları ve başlangıç/bitiş koordinatları burada yoktur. */
@Data
@Builder
public class ProfilRotasiYaniti {
    private Long id;
    private String baslik;
    private AktiviteTuru aktiviteTuru;
    private Double mesafeKm;
    private Integer tahminiDakika;
    private String zorluk;
    private String rotaKoordinatlariJson;
    private boolean uclariGizli; // başkasının rotası: başlangıç ve bitiş çevresi çıkarıldı

    public static ProfilRotasiYaniti of(Rota r, String koordinatlar, boolean uclariGizli) {
        return builder().id(r.getId()).baslik(r.getBaslik()).aktiviteTuru(r.getAktiviteTuru()).mesafeKm(r.getMesafeKm())
                .tahminiDakika(r.getTahminiDakika()).zorluk(r.getZorluk()).rotaKoordinatlariJson(koordinatlar).uclariGizli(uclariGizli).build();
    }
}
