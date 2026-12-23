package com.ramazan.keepup.model;

public enum SikayetNedeni {
    SPAM("Spam veya reklam"),
    HAKARET("Hakaret, taciz veya nefret söylemi"),
    CINSEL("Cinsel içerik"),
    SIDDET("Şiddet veya tehlikeli davranış"),
    SAHTE("Sahte hesap ya da izinsiz kişisel bilgi"),
    DIGER("Başka bir neden");

    private final String gorunenAd;

    SikayetNedeni(String gorunenAd) {
        this.gorunenAd = gorunenAd;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }
}
