package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.model.AktiviteKatilimcisi;
import com.ramazan.keepup.model.AktiviteTuru;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PostOlusturmaIstegi {
    private String kullaniciAdSoyad;
    private String kullaniciEtiket;
    private String kullaniciAvatarUrl;
    private AktiviteTuru aktiviteTuru;
    private String baslik;
    /** Boşsa herkese açık */
    private Gorunurluk gorunurluk;
    private String konum;
    private String aciklama;
    private String hikaye; // Detaylı hikaye

    private String gorselUrl;

    @Builder.Default
    private List<String> galeriGorselleri = new ArrayList<>();

    @Builder.Default
    private List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();

    private String rotaKoordinatlariJson;

    private Double mesafeKm;
    private Integer sureDakika;
    private Integer yukseklikKazanci;
    private String tempo;
    private Integer adimSayisi;
    private String ortHiz;
    private String maksHiz;
    private Integer kalori;

    /**
     * Biten aktivitenin ID'si — post, bu aktivitenin istatistikleri ve rotasıyla bağlanır.
     * AktiviteService.shareActivityAsPost() bunu kullanarak Aktivite <-> Post FK'sını kurar.
     */
    private Long aktiviteId;

    /**
     * Rotanın ID'si — route_coordinates_json post'a otomatik kopyalanır.
     */
    private Long rotaId;
}
