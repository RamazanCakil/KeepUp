package com.ramazan.keepup.data_transfer;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Bir etkinlikte acil durum düğmesine basılan yerler (bildirimden açılan sayfa).
 * silinebilir: aktivite bitti, kayıtlar silinebilir
 */
public record AcilGecmisiYaniti(Long etkinlikId, String etkinlikBasligi, boolean silinebilir, List<Kayit> kayitlar) {

    /** lat, lng: düğmeye basılan yer; konum alınamadıysa null. guncel: uyarı hâlâ açıksa kişinin canlı konumu, kapandıysa null */
    public record Kayit(Long id, String adSoyad, boolean benMi, Double lat, Double lng, LocalDateTime zaman, GuvenlikYaniti.Acil guncel) {
    }
}
