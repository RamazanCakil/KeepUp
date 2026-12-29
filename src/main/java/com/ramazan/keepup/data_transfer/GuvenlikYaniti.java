package com.ramazan.keepup.data_transfer;

import java.util.List;

/**
 * Canlı takip ekranının birkaç saniyede bir sorduğu güvenlik bilgileri.
 * uyariGorebilecekler: acil durum uyarısının ulaşacağı kişi sayısı. ilkLat, ilkLng: uyarının ilk verildiği nokta
 * gizledimMi: üye bu uyarıyı kendi ekranından kaldırdı
 * paylasimYolu: açık paylaşım bağlantısı ("/konum#..."), yoksa null
 */
public record GuvenlikYaniti(List<Acil> acilDurumlar, List<Uzaklasan> uzaklasanlar, int uyariGorebilecekler, String paylasimYolu) {

    public record Acil(Long id, Long kullaniciId, String adSoyad, boolean benMi, Double lat, Double lng, Long konumYasiSn, long yasSn,
                       boolean gordumMu, List<String> gorenler, Double ilkLat, Double ilkLng, boolean gizledimMi) {
    }

    public record Uzaklasan(Long kullaniciId, String adSoyad, boolean benMi, int mesafeM) {
    }

    /** Üyenin herhangi bir sayfadayken gördüğü şerit */
    public record AcilOzet(Long acilId, Long etkinlikId, String etkinlikBasligi, String adSoyad, boolean benMi) {
    }
}
