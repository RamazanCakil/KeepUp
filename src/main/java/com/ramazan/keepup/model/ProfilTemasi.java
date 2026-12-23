package com.ramazan.keepup.model;

/** Premium üyelerin profil kapağı için seçebildiği renk temaları. ZUMRUT herkesin varsayılanıdır. */
public enum ProfilTemasi {
    ZUMRUT("Zümrüt", "tema-zumrut"),
    GECE("Gece", "tema-gece"),
    GUN_BATIMI("Gün Batımı", "tema-gun-batimi"),
    OKYANUS("Okyanus", "tema-okyanus"),
    ALTIN("Altın", "tema-altin");

    private final String gorunenAd;
    private final String cssSinifi;

    ProfilTemasi(String gorunenAd, String cssSinifi) {
        this.gorunenAd = gorunenAd;
        this.cssSinifi = cssSinifi;
    }

    public String getGorunenAd() {
        return gorunenAd;
    }

    public String getCssSinifi() {
        return cssSinifi;
    }
}
