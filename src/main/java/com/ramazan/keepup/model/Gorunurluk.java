package com.ramazan.keepup.model;

/** Bir gönderiyi kimlerin görebileceği */
public enum Gorunurluk {
    PUBLIC("Herkese Açık", "🌍"),
    FOLLOWERS("Takipçiler", "👥"),
    PRIVATE("Yalnızca Ben", "🔒");

    private final String gorunenAd;
    private final String emoji;

    Gorunurluk(String gorunenAd, String emoji) {
        this.gorunenAd = gorunenAd;
        this.emoji = emoji;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }

    public String getEmoji() {
        return emoji;
    }
}
