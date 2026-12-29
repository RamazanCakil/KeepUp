package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Kullanici;

/** Kişi listelerindeki bir satır: arama sonucu, takipçi ya da takip edilen. E-posta bilerek yoktur. */
public record KisiYaniti(Long id, String kullaniciAdi, String adSoyad, String avatarUrl, boolean premiumMu, boolean takipEdiliyorMu) {

    public static KisiYaniti olustur(Kullanici k, boolean takipEdiliyorMu) {
        return new KisiYaniti(k.getId(), k.getKullaniciAdi(), k.getAdSoyad(), k.getAvatarUrl(), k.isPremiumMu(), takipEdiliyorMu);
    }
}
