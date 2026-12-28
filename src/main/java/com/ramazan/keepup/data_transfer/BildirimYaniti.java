package com.ramazan.keepup.data_transfer;

import java.time.LocalDateTime;

/** link: hem sitede hem uygulamada aynı olan sayfa adresi; gidilecek yer yoksa null */
public record BildirimYaniti(Long id, String tur, String ikon, String baslik, String metin, String link, LocalDateTime zaman, boolean okundu) {
}
