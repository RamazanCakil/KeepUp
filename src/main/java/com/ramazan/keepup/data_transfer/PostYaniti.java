package com.ramazan.keepup.data_transfer;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.AktiviteKatilimcisi;
import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.model.Gorunurluk;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PostYaniti {
    private Long id;
    /** Yalnızca sayfa şablonları için (profil bağlantısı, Premium rozeti); JSON yanıtında yer almaz */
    @JsonIgnore
    private Kullanici kullanici;
    private Long kullaniciId;
    private String kullaniciAdSoyad;
    private String kullaniciEtiket;
    private String kullaniciAvatarUrl;
    private boolean kullaniciPremiumMu;

    private AktiviteTuru aktiviteTuru;
    private String baslik;
    private String konum;
    private String aciklama;
    private String hikaye;
    private String gorselUrl;

    @Builder.Default
    private List<String> galeriGorselleri = new ArrayList<>();

    @Builder.Default
    private List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();

    private int katilimciSayisi;

    private String rotaKoordinatlariJson;
    /** Doğruysa çizginin iki ucu rotanın gerçek başı ve sonu değildir */
    private boolean uclariGizli;
    private Double mesafeKm;
    private Integer sureDakika;
    private Integer yukseklikKazanci;
    private String tempo;
    private Integer adimSayisi;
    private String ortHiz;
    private String maksHiz;
    private Integer kalori;

    private Integer begeniSayisi;
    private Boolean benBegendim;
    private Integer kaydedilmeSayisi;
    private Boolean benKaydettim;
    private Integer yorumSayisi;

    private Gorunurluk gorunurluk;
    private LocalDateTime olusturulmaZamani;
}
