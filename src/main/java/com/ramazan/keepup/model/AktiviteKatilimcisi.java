package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Bir grup etkinliğine / gönderiye katılan kullanıcının anlık kopyası.
 * kullaniciId gerçek kullanıcıya bağlanır; isim/kullanıcı adı/avatar görüntüleme içindir.
 * kullaniciAdi alanı "@" OLMADAN saklanır (örn: "selin_runs").
 */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AktiviteKatilimcisi {
    @Column(name = "user_id") private Long kullaniciId;
    @Column(name = "full_name") private String adSoyad;
    @Column(name = "username") private String kullaniciAdi;
    private String avatarUrl;

    public static AktiviteKatilimcisi of(Kullanici kullanici) {
        return new AktiviteKatilimcisi(kullanici.getId(), kullanici.getAdSoyad(), kullanici.getKullaniciAdi(), kullanici.getAvatarUrl());
    }

    /** Ekranda gösterim için "@kullanici" biçimi */
    public String getEtiket() {
        if (kullaniciAdi == null) return "";
        return kullaniciAdi.startsWith("@") ? kullaniciAdi : "@" + kullaniciAdi;
    }
}
