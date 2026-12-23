package com.ramazan.keepup.model;

public enum OdemeDurumu {
    BEKLIYOR,     // ödeme sayfası açıldı, sonuç henüz kesinleşmedi
    INCELENIYOR,  // ödeme alındı, iyzico risk incelemesi sürüyor
    BASARILI,     // iyzico onayladı, üyelik süresi işlendi
    BASARISIZ     // başlatılamadı, reddedildi ya da yarım bırakıldı
}
