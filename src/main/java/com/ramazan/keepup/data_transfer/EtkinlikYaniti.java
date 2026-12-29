package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.*;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Bir etkinliğin, bakan kişiye göre hazırlanmış hali (hem sayfalar hem mobil uygulama bunu kullanır):
 *  - giriş yapmamış: rotanın başı ve sonu gizli; buluşma yeri, açıklama ve katılımcılar yok
 *  - giriş yapmış: rotanın başı ve sonu gizli
 *  - katılımcı ve düzenleyen: her şey (canlı takip için tam rota gerekir)
 * Kişi sayısı şartı tamamlanana kadar katılımcı listesinde herkes yalnızca düzenleyeni ve kendisini görür.
 */
@Getter
@Builder
public class EtkinlikYaniti {
    private Long id;
    private RotaOzeti rota;
    private String baslik;
    private LocalDate etkinlikTarihi;
    private LocalTime etkinlikSaati;
    private LocalDateTime baslangicZamani;
    private String bulusmaNoktasi;
    private String uzunAciklama;
    private AktiviteTuru aktiviteTuru;
    private String zorluk;
    private EtkinlikDurumu durum;
    private Kullanici organizator;
    private String organizatorAdSoyad;
    private String organizatorEtiket;
    private String organizatorAvatarUrl;
    private List<AktiviteKatilimcisi> katilimcilar;
    private int katilimciSayisi;
    /** Sohbetin ve aktivitenin başlaması için gereken kişi sayısı; null: sınırsız */
    private Integer kisiSarti;
    /** Doğruysa bu sayıya henüz ulaşılmadı: sohbet kapalı, katilimcilar listesi eksik */
    private boolean kisiBekleniyor;
    private LocalDateTime olusturulmaZamani;

    /** Doğruysa buluşma yeri, açıklama ve katılımcılar giriş yapılmadığı için boş */
    private boolean girisGerekli;
    private boolean katilimciMi;
    private boolean organizatorMu;

    @Getter
    @Builder
    public static class RotaOzeti {
        private Long id;
        private String baslik;
        private String aciklama;
        private AktiviteTuru aktiviteTuru;
        private Double mesafeKm;
        private Integer tahminiDakika;
        private Integer yukseklikKazanci;
        private String zorluk;
        private String baslangicKonumAdi;
        private String bitisKonumAdi;
        private String rotaKoordinatlariJson;
        /** Doğruysa çizginin iki ucu rotanın gerçek başı ve sonu değildir */
        private boolean uclariGizli;
    }
}
