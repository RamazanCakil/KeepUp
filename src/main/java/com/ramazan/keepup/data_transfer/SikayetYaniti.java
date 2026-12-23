package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.Sikayet;
import com.ramazan.keepup.model.SikayetTuru;

import java.time.LocalDateTime;

/** Yöneticinin şikayet listesindeki bir satır */
public record SikayetYaniti(Long id, SikayetTuru tur, String turAdi, Long hedefId, String neden, String aciklama,
                            String icerikMetni, String durum, LocalDateTime olusturulmaZamani, LocalDateTime sonuclanmaZamani,
                            Kisi sikayetEden, Kisi sikayetEdilen) {

    public record Kisi(Long id, String kullaniciAdi, String adSoyad, boolean askidaMi) {
        static Kisi of(Kullanici k) {
            return new Kisi(k.getId(), k.getKullaniciAdi(), k.getAdSoyad(), k.getAskiyaAlinmaZamani() != null);
        }
    }

    public static SikayetYaniti of(Sikayet s) {
        return new SikayetYaniti(s.getId(), s.getTur(), s.getTur().getGorunenAd(), s.getHedefId(), s.getNeden().getGorunenAd(),
                s.getAciklama(), s.getIcerikMetni(), s.getDurum().name(), s.getOlusturulmaZamani(), s.getSonuclanmaZamani(),
                Kisi.of(s.getSikayetEden()), Kisi.of(s.getSikayetEdilen()));
    }
}
