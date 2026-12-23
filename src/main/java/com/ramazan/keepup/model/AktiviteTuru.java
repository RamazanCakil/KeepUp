package com.ramazan.keepup.model;

public enum AktiviteTuru {
    RUNNING("Koşu", "🏃‍♂️", "runner"),
    CYCLING("Bisiklet", "🚴‍♂️", "bicycle"),
    HIKING("Doğa Yürüyüşü", "🥾", "hiking"),
    WALKING("Yürüyüş", "🚶‍♂️", "walking");

    private final String gorunenAd;
    private final String emoji;
    private final String ikonAdi;

    AktiviteTuru(String gorunenAd, String emoji, String ikonAdi) {
        this.gorunenAd = gorunenAd;
        this.emoji = emoji;
        this.ikonAdi = ikonAdi;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }

    public String getEmoji() {
        return emoji;
    }

    public String getIkonAdi() {
        return ikonAdi;
    }
}
