package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AktiviteOzetiYaniti {
    private Long id;
    private Long kullaniciId;
    private String kullaniciAdSoyad;
    private String kullaniciEtiket;
    private String kullaniciAvatarUrl;
    private String baslik;
    private AktiviteTuru aktiviteTuru;
    private Double mesafeKm;
    private Integer sureDakika;
    private Integer sureSaniye;
    private String tempo;
    private String ortHiz;
    private String maksHiz;
    private Integer kalori;
    private Integer adimSayisi;
    private Integer yukseklikKazanci;
    private Long rotaId;
    private String rotaBasligi;
    private String rotaKoordinatlariJson;
    private LocalDateTime baslamaZamani;
    private LocalDateTime tamamlanmaZamani;
    private Boolean postOlarakPaylasildi;
    private Long postId;
    private Long etkinlikId;
    private String etkinlikBasligi;
    private Boolean rotaTamamlandi;
    private boolean uclariGizli; // başkasının aktivitesi: rotanın başı ve sonu çıkarıldı

    /** "1 sa 05 dk" / "42 dk 10 sn" biçiminde süre */
    public String getSureMetni() {
        int toplam = sureSaniye != null ? sureSaniye : (sureDakika != null ? sureDakika * 60 : 0);
        int h = toplam / 3600, m = (toplam % 3600) / 60, sn = toplam % 60;
        if (h > 0) return h + " sa " + String.format("%02d", m) + " dk";
        return m + " dk " + String.format("%02d", sn) + " sn";
    }
}
