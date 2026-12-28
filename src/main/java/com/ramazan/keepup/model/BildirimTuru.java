package com.ramazan.keepup.model;

public enum BildirimTuru {
    MESAJ("💬"),
    KATILIM("👋"),
    BASLADI("🚀"),
    DEGISIKLIK("✏️"),
    IPTAL("❌"),
    ORGANIZATOR("⭐"),
    ACIL("🆘"),
    ACIL_BITTI("✅");

    private final String ikon;

    BildirimTuru(String ikon) {
        this.ikon = ikon;
    }

    public String getIkon() {
        return ikon;
    }
}
