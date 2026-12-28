package com.ramazan.keepup.data_transfer;

/**
 * Paylaşım bağlantısını açan yakının gördüğü bilgilerin tamamı. Etkinlik, rota ve diğer katılımcılar bilerek yoktur.
 * Süreler saniyedir: bakanın saat dilimi farklı olabilir. Henüz konum gelmediyse konum alanları null'dır.
 */
public record IzlenenKonumYaniti(String ad, Double lat, Double lng, Long konumYasiSn, Double mesafeKm, boolean acil, Long acilYasiSn) {
}
