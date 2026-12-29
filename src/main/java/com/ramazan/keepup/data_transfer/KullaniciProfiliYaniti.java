package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.model.ProfilBolumu;
import com.ramazan.keepup.model.ProfilTemasi;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KullaniciProfiliYaniti {
    private Long id;
    private String kullaniciAdi;
    private String adSoyad;
    private String avatarUrl;
    private boolean premiumMu;
    private ProfilTemasi tema; // profil kapağının rengi
    private String bio;
    private String konum;
    private LocalDateTime olusturulmaZamani;

    // Sosyal Metrikler
    private Long takipciSayisi;
    private Long takipEdilenSayisi;
    private Boolean takipEdiliyorMu;
    private boolean engelledimMi; // doğruysa gönderi ve etkinlik listeleri boş gelir

    private Set<ProfilBolumu> acikBolumler; // bakan kişinin görebildiği bölümler
    private Map<ProfilBolumu, Gorunurluk> gorunurlukler; // seçimlerim; yalnızca kendi profilimde dolu

    // Sporcu İstatistikleri
    private Long toplamAktivite;
    private Double toplamMesafeKm;
    private Long toplamSureDakika;
    private Long toplamKalori;
    private Long toplamAdim;
    private Long kayitliRotaSayisi; // rotalar bakan kişiye kapalıysa null
}
