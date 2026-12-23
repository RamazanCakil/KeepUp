package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Sunucudan istemciye (WebSocket STOMP broadcast) gönderilen canlı telemetri paketi.
 *
 * Kullanım senaryoları:
 *  1. Sporcunun kendi ekranında anlık hız, mesafe, süre gösterimi.
 *  2. Grup üyelerinin harita üzerinde birbirinin konumunu görmesi.
 *  3. Aktivite bittiğinde özet istatistiklerin anlık güncellenmesi.
 *
 * WebSocket topic: /topic/event.{eventId}.telemetry
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CanliTelemetriYaniti {

    // ----- Kim? -----
    private Long etkinlikId;
    private Long kullaniciId;
    private String kullaniciAdi;
    private String adSoyad;
    private String avatarUrl;

    // ----- Nerede? -----
    private Double lat;
    private Double lng;
    private Double rakim;      // metre
    private Double yon;       // 0-360 derece (kuzey = 0)
    private Double dogruluk;      // GPS doğruluğu (metre)

    // ----- Ne kadar hızlı? -----
    private Double anlikHizKmSa;    // Anlık hız (km/saat)
    private Double ortHizKmSa;        // Etkinlik başından beri ortalama hız
    private Double maksHizKmSa;        // Etkinlik süresince maksimum hız
    private String anlikTempoKm;   // Anlık tempo (örn: "5:14 /km"), koşu için

    // ----- Ne kadar gitti? -----
    private Double katEdilenMesafeKm;  // Başlangıçtan bu yana gidilen toplam mesafe
    private Double kalanMesafeKm; // Rotadan geriye kalan tahmini mesafe

    // ----- Ne kadar sürdü? -----
    private Long gecenSaniye;       // Aktivite başından geçen saniye
    private String gecenSureMetni;   // İnsan okunabilir: "1:23:45"

    // ----- Diğer anlık metrikler -----
    private Integer anlikAdimSayisi;  // Anlık adım sayısı (pedometreyle)
    private Integer anlikKalori;   // Tahmini yakılan kalori

    // ----- Durum -----
    private String durum;             // "ACTIVE", "PAUSED", "FINISHED", "LEFT"

    // ----- Zaman damgası -----
    @Builder.Default
    private LocalDateTime zamanDamgasi = LocalDateTime.now();

    // ----- Grup anlık snapshot (tüm katılımcılar) -----
    // Sadece periyodik "grup güncellemesi" paketlerinde doldurulur.
    // Normal GPS tick'lerinde null bırakılır (bant genişliği tasarrufu).
    private List<KatilimciAnlikGoruntusu> grupAnlikGoruntusu;

    /**
     * Grup haritasında her katılımcı için anlık mini konum bilgisi.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class KatilimciAnlikGoruntusu {
        private Long kullaniciId;
        private String kullaniciAdi;
        private String adSoyad;
        private String avatarUrl;
        private Double lat;
        private Double lng;
        private Double anlikHizKmSa;
        private Double katEdilenMesafeKm;
        private String durum; // "ACTIVE", "PAUSED", "LEFT"
        private LocalDateTime sonGorulme;
    }

    // -------------------------------------------------------------------------
    // Hesap yardımcıları (KonumGuncellemeIstegi'ten dönüştürürken kullanılır)
    // -------------------------------------------------------------------------

    /**
     * Hız (m/s) → km/saat dönüşümü.
     */
    public static double msdenKmSaya(double mps) {
        return mps * 3.6;
    }

    /**
     * km/saat → tempo (dak:sn / km) dönüşümü.
     * Örnek: 10 km/s → "6:00 /km"
     */
    public static String kmSadenTempoMetni(double kph) {
        if (kph <= 0) return "--:-- /km";
        double dakikaPerKm = 60.0 / kph;
        int dakika = (int) dakikaPerKm;
        int saniye = (int) Math.round((dakikaPerKm - dakika) * 60);
        return String.format("%d:%02d /km", dakika, saniye);
    }

    /**
     * Saniyeyi "SS:dd:sn" formatına çevirir.
     */
    public static String gecenSureyiBicimlendir(long toplamSaniye) {
        long h = toplamSaniye / 3600;
        long m = (toplamSaniye % 3600) / 60;
        long s = toplamSaniye % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, s);
        return String.format("%d:%02d", m, s);
    }
}
