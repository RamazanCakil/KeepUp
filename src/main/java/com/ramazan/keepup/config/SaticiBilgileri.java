package com.ramazan.keepup.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Yasal sayfalarda görünen satıcı / veri sorumlusu bilgileri. Hepsi gizli.properties dosyasından gelir.
 * Boş bırakılan alan sayfada "[DOLDURULACAK: ...]" olarak görünür.
 */
@Component
@Getter
public class SaticiBilgileri {

    /** Yasal metinler değiştikçe artırılır; her siparişe ve her yeni üyeliğe hangi sürümün onaylandığı yazılır. */
    public static final String METIN_SURUMU = "2026-12-28-3";

    private final String unvan;
    private final String adres;
    private final String eposta;
    private final String telefon;
    private final String vergiNo;
    private final String mersis;
    private final String kep;
    private final String meslekOdasi;
    /** Sitenin barındırıldığı firma ve ülke; gizlilik metninde görünür */
    private final String sunucu;
    /** Doğrulama ve "Şifremi unuttum" e-postalarını taşıyan firma ve ülkesi; gizlilik metninde görünür */
    private final String epostaFirmasi;
    /** Sunucu ya da e-posta firması veriyi yurt dışında tutuyorsa true: gizlilik metnine KVKK m. 9 açıklaması eklenir */
    private final boolean yurtDisiAktarim;
    /** Telefon bildirimleri açıksa gizlilik metnine Expo, Google ve Apple'a aktarım eklenir */
    private final boolean telefonBildirimi;
    /** Site sahibi metinleri okuyup kesinleştirdi mi? false iken sayfalarda "taslak" uyarısı çıkar. */
    private final boolean metinlerOnayli;

    public SaticiBilgileri(@Value("${keepup.satici.unvan:}") String unvan,
                           @Value("${keepup.satici.adres:}") String adres,
                           @Value("${keepup.satici.eposta:}") String eposta,
                           @Value("${keepup.satici.telefon:}") String telefon,
                           @Value("${keepup.satici.vergi-no:}") String vergiNo,
                           @Value("${keepup.satici.mersis:}") String mersis,
                           @Value("${keepup.satici.kep:}") String kep,
                           @Value("${keepup.satici.meslek-odasi:}") String meslekOdasi,
                           @Value("${keepup.satici.sunucu:}") String sunucu,
                           @Value("${keepup.satici.eposta-firmasi:}") String epostaFirmasi,
                           @Value("${keepup.satici.yurt-disi-aktarim:}") String yurtDisiAktarim,
                           @Value("${keepup.telefon-bildirimi.acik:false}") boolean telefonBildirimi,
                           @Value("${keepup.yasal.metinler-onayli:false}") boolean metinlerOnayli) {
        this.unvan = unvan.trim();
        this.adres = adres.trim();
        this.eposta = eposta.trim();
        this.telefon = telefon.trim();
        this.vergiNo = vergiNo.trim();
        this.mersis = mersis.trim();
        this.kep = kep.trim();
        this.meslekOdasi = meslekOdasi.trim();
        this.sunucu = sunucu.trim();
        this.epostaFirmasi = epostaFirmasi.trim();
        this.yurtDisiAktarim = yurtDisiAktarim.trim().equalsIgnoreCase("evet");
        this.telefonBildirimi = telefonBildirimi;
        this.metinlerOnayli = metinlerOnayli;
    }

    public String getMetinSurumu() {
        return METIN_SURUMU;
    }
}
