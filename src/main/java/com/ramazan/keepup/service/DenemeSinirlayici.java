package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.CokFazlaIstekException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Şifre deneme ve toplu hesap açma saldırılarını yavaşlatır: aynı anahtar (ör. IP adresi) belirli sürede
 * en fazla N deneme yapabilir. Sayaçlar bellektedir, uygulama yeniden başlayınca sıfırlanır.
 */
@Component
public class DenemeSinirlayici {

    private static final int TEMIZLIK_ESIGI = 10_000;

    private record Sayac(int adet, long bitis) {}

    private final Map<String, Sayac> sayaclar = new ConcurrentHashMap<>();

    /** Sınır dolduysa CokFazlaIstekException (429) fırlatır; sayacı artırmaz. */
    public void kontrolEt(String anahtar, int enFazla) {
        Sayac s = sayaclar.get(anahtar);
        if (s != null && s.bitis() > System.currentTimeMillis() && s.adet() >= enFazla) {
            long dakika = Math.max(1, Math.ceilDiv(s.bitis() - System.currentTimeMillis(), 60_000L));
            throw new CokFazlaIstekException("Çok fazla deneme yapıldı. " + dakika + " dakika sonra tekrar dene.");
        }
    }

    public void say(String anahtar, Duration sure) {
        long simdi = System.currentTimeMillis();
        if (sayaclar.size() > TEMIZLIK_ESIGI) sayaclar.values().removeIf(s -> s.bitis() <= simdi);
        sayaclar.compute(anahtar, (k, s) -> s == null || s.bitis() <= simdi
                ? new Sayac(1, simdi + sure.toMillis())
                : new Sayac(s.adet() + 1, s.bitis()));
    }

    public void sifirla(String anahtar) {
        sayaclar.remove(anahtar);
    }
}
