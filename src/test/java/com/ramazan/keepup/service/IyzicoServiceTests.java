package com.ramazan.keepup.service;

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
}
