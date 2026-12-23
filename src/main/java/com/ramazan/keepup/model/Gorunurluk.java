package com.ramazan.keepup.model;

public enum Gorunurluk {
    PUBLIC("Herkese Açık"),
    FOLLOWERS("Takipçiler"),
    PRIVATE("Yalnızca Ben");

    private final String gorunenAd;

    Gorunurluk(String gorunenAd) {
        this.gorunenAd = gorunenAd;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }
}
