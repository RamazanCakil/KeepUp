package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AcilKisi;

/** Acil durumda mesaj gönderilecek yakın; istekte de yanıtta da kullanılır. Yanıtta telefon ülke koduyla gelir */
public record AcilKisiBilgisi(String ad, String telefon) {

    public static AcilKisiBilgisi of(AcilKisi k) {
        return new AcilKisiBilgisi(k.getAd(), k.getTelefon());
    }
}
