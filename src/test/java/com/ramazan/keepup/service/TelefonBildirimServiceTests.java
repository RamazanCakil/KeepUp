package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.TelefonCihaziRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Expo'nun yerine geçen yerel bir sunucuyla: gerçek hizmete bağlanılmaz. */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class TelefonBildirimServiceTests {

    @Autowired TelefonCihaziRepository cihazlar;
    @Autowired KullaniciRepository kullanicilar;
    final BlockingQueue<String> gelen = new LinkedBlockingQueue<>();
    final Map<String, String> yanitlar = new ConcurrentHashMap<>();
    HttpServer sahteExpo;
    TelefonBildirimService servis;

    @BeforeEach
    void kur() throws Exception {
        cihazlar.deleteAll();
        sahteExpo = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        sahteExpo.createContext("/", istek -> {
            gelen.add(istek.getRequestHeaders().getFirst("Authorization") + " " + new String(istek.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] yanit = yanitlar.get(istek.getRequestURI().getPath()).getBytes(StandardCharsets.UTF_8);
            istek.getResponseHeaders().add("Content-Type", "application/json");
            istek.sendResponseHeaders(200, yanit.length);
            istek.getResponseBody().write(yanit);
            istek.close();
        });
        sahteExpo.start();
        servis = new TelefonBildirimService(cihazlar, kullanicilar, true, "anahtar", "http://localhost:" + sahteExpo.getAddress().getPort());
    }

    @AfterEach
    void kapat() {
        sahteExpo.stop(0);
    }

    @Test
    void gonderilirVeUygulamasiKaldirilanCihazSilinir() throws Exception {
        Kullanici ben = kullanici();
        String iyi = token(), kaldirilmis = token(), sonradan = token();
        for (String t : List.of(iyi, kaldirilmis, sonradan)) servis.cihazEkle(ben, t);
        yanitlar.put("/send", "{\"data\":[{\"status\":\"ok\",\"id\":\"b1\"},{\"status\":\"error\",\"message\":\"x\",\"details\":{\"error\":\"DeviceNotRegistered\"}},{\"status\":\"ok\",\"id\":\"b3\"}]}");
        servis.gonder(List.of(ben.getId()), new TelefonBildirimService.Mesaj("Pazar turu", "Grup sohbetinde yeni mesaj var.", "/chat/5", true));
        String istek = gelen.poll(10, TimeUnit.SECONDS);
        assertNotNull(istek);
        assertTrue(istek.startsWith("Bearer anahtar ") && istek.contains("\"to\":\"" + iyi + "\"") && istek.contains("/chat/5"), istek);
        bekle(() -> cihazlar.findByToken(kaldirilmis).isEmpty() && servis.bekleyenBiletler().size() == 2);

        yanitlar.put("/getReceipts", "{\"data\":{\"b1\":{\"status\":\"ok\"},\"b3\":{\"status\":\"error\",\"details\":{\"error\":\"DeviceNotRegistered\"}}}}");
        servis.sonuclariSor(servis.bekleyenBiletler());
        assertTrue(servis.bekleyenBiletler().isEmpty());
        assertEquals(List.of(iyi), cihazlar.tokenlar(List.of(ben.getId())));
    }

    @Test
    void cihazSonGirisYapanaAittir() {
        Kullanici ben = kullanici(), baskasi = kullanici();
        String t = token();
        servis.cihazEkle(ben, t);
        servis.cihazEkle(baskasi, t);
        assertEquals(List.of(), cihazlar.tokenlar(List.of(ben.getId())));
        assertEquals(List.of(t), cihazlar.tokenlar(List.of(baskasi.getId())));
    }

    @Test
    void kapaliykenCihazKaydedilmezVeBirSeyGonderilmez() throws Exception {
        Kullanici ben = kullanici();
        servis.cihazEkle(ben, token());
        TelefonBildirimService kapali = new TelefonBildirimService(cihazlar, kullanicilar, false, "", "http://localhost:" + sahteExpo.getAddress().getPort());
        assertThrows(HataliIstekException.class, () -> kapali.cihazEkle(ben, token()));
        kapali.gonder(List.of(ben.getId()), new TelefonBildirimService.Mesaj("a", "b", "/c", true));
        assertNull(gelen.poll(500, TimeUnit.MILLISECONDS));
    }

    private static void bekle(java.util.function.BooleanSupplier kosul) throws InterruptedException {
        for (int i = 0; i < 100 && !kosul.getAsBoolean(); i++) Thread.sleep(50);
        assertTrue(kosul.getAsBoolean());
    }

    private static String token() {
        return "ExponentPushToken[" + UUID.randomUUID().toString().replace("-", "") + "]";
    }

    private Kullanici kullanici() {
        String ad = "t" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad(ad).email(ad + "@test.com").sifre("x").build());
    }
}
