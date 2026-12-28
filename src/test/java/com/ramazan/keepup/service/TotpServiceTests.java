package com.ramazan.keepup.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TotpServiceTests {

    private final TotpService totp = new TotpService();

    /** RFC 6238 Ek B örnekleri (gizli anahtar "12345678901234567890"), son 6 hane */
    @Test
    void standarttakiOrnekKodlariUretir() {
        String anahtar = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        assertEquals("287082", totp.kodUret(anahtar, 59 / 30));
        assertEquals("081804", totp.kodUret(anahtar, 1111111109L / 30));
        assertEquals("005924", totp.kodUret(anahtar, 1234567890L / 30));
        assertEquals("353130", totp.kodUret(anahtar, 20000000000L / 30));
    }

    @Test
    void uretilenAnahtarinKoduKabulEdilirEskisiEdilmez() {
        String anahtar = totp.anahtarUret();
        assertTrue(anahtar.matches("[A-Z2-7]{32}"));
        long adim = Instant.now().getEpochSecond() / 30;
        assertTrue(totp.eslesenAdim(anahtar, totp.kodUret(anahtar, adim)).isPresent());
        assertTrue(totp.eslesenAdim(anahtar, totp.kodUret(anahtar, adim - 5)).isEmpty());
        assertTrue(totp.eslesenAdim(anahtar, null).isEmpty());
        assertTrue(totp.eslesenAdim(anahtar, "12345").isEmpty());
        assertTrue(totp.karekod(anahtar, "yönetici").startsWith("data:image/svg+xml;base64,"));
    }
}
