package com.ramazan.keepup.service;

import com.ramazan.keepup.config.SaticiBilgileri;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.PremiumOdeme;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Ödeme alınınca alıcıya giden sipariş onayı. Siparişin alındığını bildirmek (6563 m. 4) ve ön bilgilendirme ile sözleşmeyi
 * alıcının saklayabileceği biçimde vermek (Mesafeli Sözleşmeler Yönetmeliği) için gönderilir.
 * templates/yasal/mesafeli-satis.html değişirse bu metin de değişmelidir.
 */
@Component
@RequiredArgsConstructor
public class SiparisEpostasi {

    private static final DateTimeFormatter TARIH = DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("tr-TR"));

    private final EpostaService epostaService;
    private final SaticiBilgileri satici;

    @Value("${keepup.site-url:http://localhost:8080}")
    private String siteUrl;

    /** Mesajı şimdi yazar, döndürdüğü iş çalıştırılınca gönderir. */
    public Runnable hazirla(PremiumOdeme odeme, Kullanici alici, int sureGun) {
        String adres = alici.getEmail();
        if (adres == null || adres.isBlank()) return () -> { };
        String metin = metin(odeme, alici, sureGun);
        return () -> epostaService.gonder(adres, "KeepUp Premium siparişin alındı", metin);
    }

    private String metin(PremiumOdeme odeme, Kullanici alici, int sureGun) {
        String site = siteUrl.trim().replaceAll("/+$", "");
        String saticiBilgisi = Stream.of(satir("", satici.getUnvan()), satir("Adres: ", satici.getAdres()), satir("E-posta: ", satici.getEposta()),
                        satir("Telefon: ", satici.getTelefon()), satir("Vergi kimlik no: ", satici.getVergiNo()), satir("MERSİS no: ", satici.getMersis()),
                        satir("KEP: ", satici.getKep()))
                .filter(s -> !s.isEmpty()).collect(Collectors.joining("\n"));
        return """
                Merhaba %s,

                Siparişini aldık, ödemen onaylandı ve Premium üyeliğin açıldı.%s Bu mesajı sakla: siparişinin, ön bilgilendirme formunun ve sözleşmenin sendeki kopyasıdır.

                SİPARİŞ
                Sipariş no: %s
                Sipariş tarihi: %s
                Hizmet: KeepUp Premium üyeliği, %d gün
                Toplam (vergiler dahil): %s TL, tek ödeme
                Üyeliğin bitişi: %s

                SATICI
                %s

                ÖN BİLGİLENDİRME VE SÖZLEŞME (sürüm %s)
                1. Taraflar yukarıdaki satıcı ile @%s kullanıcı adlı KeepUp hesabının sahibi olan alıcıdır.
                2. Hizmet dijital bir üyeliktir: Premium rozeti ve altın çerçeve, profil temaları, gelişmiş istatistikler ve kayıtlı rotaları GPX olarak indirme. Güncel bir tarayıcı ya da KeepUp uygulaması ve internet bağlantısı yeterlidir. Ek ücret ve kargo yoktur.
                3. Üyelik ödeme onaylanınca açılır, %d gün sürer ve kendiliğinden yenilenmez.
                4. Cayma hakkı: sipariş tarihinden itibaren 14 gün içinde, neden göstermeden ve ceza ödemeden cayabilirsin. Premium özelliklerini kullanmış olman bu hakkı kaldırmaz. Satıcının e-posta adresine caydığını yazman yeterlidir. Ödediğin tutarın tamamı, bildirimin ulaştıktan sonra en geç 14 gün içinde ödeme yaptığın karta masrafsız iade edilir. Örnek form: %s/iade
                5. Hizmet anlatıldığı gibi sunulmazsa 6502 sayılı Kanun'daki ayıplı hizmet haklarını kullanabilirsin.
                6. Şikayetlerini satıcının e-posta adresine ya da telefonuna iletebilirsin. Uyuşmazlıkta, kanundaki parasal sınıra kadar Tüketici Hakem Heyeti'ne, sınırın üzerinde Tüketici Mahkemesi'ne başvurabilirsin. Mahkemeden önce arabulucuya başvurmak gerekir.

                Sözleşmenin tam metni: %s/mesafeli-satis
                Kişisel verilerin: %s/gizlilik

                KeepUp
                """.formatted(alici.getAdSoyad(), odeme.isTest() ? " (Test ödemesi: gerçek para çekilmedi.)" : "",
                odeme.getSiparisNo(), TARIH.format(odeme.getOdemeZamani()), sureGun,
                odeme.getTutar().toPlainString().replace('.', ','), TARIH.format(odeme.getGecerlilikBitisi()),
                saticiBilgisi, odeme.getSozlesmeSurumu(), alici.getKullaniciAdi(), sureGun, site, site, site);
    }

    private static String satir(String ad, String deger) {
        return deger.isBlank() ? "" : ad + deger;
    }
}
