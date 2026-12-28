package com.ramazan.keepup.model;

public enum EtkinlikDurumu {
    PLANNED("Planlandı"),
    ACTIVE("Şu an aktif"),
    COMPLETED("Tamamlandı"),
    CANCELLED("İptal edildi");

    private final String gorunenAd;

    EtkinlikDurumu(String gorunenAd) {
        this.gorunenAd = gorunenAd;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }
}
