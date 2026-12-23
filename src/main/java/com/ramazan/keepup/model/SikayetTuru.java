package com.ramazan.keepup.model;

/** Neyin şikayet edildiği */
public enum SikayetTuru {
    GONDERI("Gönderi"),
    YORUM("Yorum"),
    MESAJ("Sohbet mesajı"),
    ETKINLIK("Etkinlik"),
    KULLANICI("Kullanıcı");

    private final String gorunenAd;

    SikayetTuru(String gorunenAd) {
        this.gorunenAd = gorunenAd;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }
}
