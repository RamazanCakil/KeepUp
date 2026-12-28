package com.ramazan.keepup.service;

import com.iyzipay.model.CheckoutForm;
import com.ramazan.keepup.model.OdemeDurumu;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IyzicoServiceTests {

    @Test
    void yayindaDonusAdresiIsteginAdresineBakmaz() {
        IyzicoService yayin = new IyzicoService("a", "b", "https://api.iyzipay.com", "https://keepup.test/");
        assertEquals("https://keepup.test/premium/odeme-sonucu", yayin.donusAdresi("https://kotu.test"));
    }

    @Test
    void bilgisayardaTelefonunBaglandigiAdreseDoner() {
        IyzicoService yerel = new IyzicoService("a", "b", "https://sandbox-api.iyzipay.com", "http://localhost:8080");
        assertEquals("http://192.168.1.5:8080/premium/odeme-sonucu", yerel.donusAdresi("http://192.168.1.5:8080"));
        assertEquals("http://localhost:8080/premium/odeme-sonucu", yerel.donusAdresi(null));
    }

    @Test
    void ucBoyutluDogrulamadanSonraReddedilenKartBasarisizSayilir() {
        assertEquals(OdemeDurumu.BASARISIZ, IyzicoService.yorumla(hata("10051", "FAILURE"), "gizli").durum());
    }

    @Test
    void odemeSonucuTasimayanHataBelirsizKalir() {
        assertEquals(OdemeDurumu.BEKLIYOR, IyzicoService.yorumla(hata("1001", null), "gizli").durum());
        assertEquals(OdemeDurumu.BEKLIYOR, IyzicoService.yorumla(hata("1001", "SUCCESS"), "gizli").durum());
        assertEquals(OdemeDurumu.BEKLIYOR, IyzicoService.yorumla(null, "gizli").durum());
    }

    private static CheckoutForm hata(String kod, String odemeDurumu) {
        CheckoutForm yanit = new CheckoutForm();
        yanit.setStatus("failure");
        yanit.setErrorCode(kod);
        yanit.setPaymentStatus(odemeDurumu);
        return yanit;
    }
}
