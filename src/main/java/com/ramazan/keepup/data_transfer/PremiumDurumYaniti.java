package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.ProfilTemasi;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Mobil uygulamadaki Premium ekranının verisi. Giriş yapılmadıysa yalnızca fiyat ve süre doludur. */
@Data
@Builder
public class PremiumDurumYaniti {
    private BigDecimal fiyat;
    private int sureGun;
    private boolean odemeAcik;  // iyzico anahtarları girilmiş mi
    private boolean testModu;
    private boolean premiumMu;
    private LocalDateTime bitis;
    private ProfilTemasi aktifTema;
    private List<Odeme> odemeler;

    public record Odeme(LocalDateTime zaman, BigDecimal tutar, boolean test, boolean inceleniyor) {}
}
