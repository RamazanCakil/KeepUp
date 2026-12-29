package com.ramazan.keepup.model;

/** Profilde kimlerin göreceği ayrı ayrı seçilen bölümler */
public enum ProfilBolumu {
    ACTIVITIES("Aktivite geçmişini", Gorunurluk.PRIVATE),
    /** Süren ve iptal edilen etkinlikler de bu seçime uyar */
    PLANNED_EVENTS("Planlanan etkinliklerini", Gorunurluk.PUBLIC),
    COMPLETED_EVENTS("Tamamlanan etkinliklerini", Gorunurluk.PUBLIC),
    ROUTES("Kayıtlı rotalarını", Gorunurluk.PRIVATE),
    /** Yalnızca Premium üyelerin profilinde vardır */
    STATISTICS("İstatistiklerini", Gorunurluk.PRIVATE);

    private final String neyi;
    private final Gorunurluk varsayilan;

    ProfilBolumu(String neyi, Gorunurluk varsayilan) {
        this.neyi = neyi;
        this.varsayilan = varsayilan;
    }

    /** "... görebilecekler" cümlesinin başı */
    public String getNeyi() {
        return neyi;
    }

    /** Üye seçim yapmadıysa geçerli olan */
    public Gorunurluk getVarsayilan() {
        return varsayilan;
    }

    public static ProfilBolumu etkinlikIcin(EtkinlikDurumu durum) {
        return durum == EtkinlikDurumu.COMPLETED ? COMPLETED_EVENTS : PLANNED_EVENTS;
    }
}
