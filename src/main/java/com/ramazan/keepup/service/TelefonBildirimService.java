package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.TelefonCihazi;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.TelefonCihaziRepository;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Uygulama kapalıyken telefona düşen bildirimler. Expo'nun ücretsiz hizmetine gönderilir, Expo da Google (Android)
 * ya da Apple (iPhone) üzerinden telefona iletir. Üçü de yurt dışında olduğu için varsayılan olarak KAPALIDIR
 * (gizli.properties: keepup.telefon-bildirimi.acik) ve yalnızca uygulamada kendisi açan üyelere gönderilir.
 * Belge: https://docs.expo.dev/push-notifications/sending-notifications/
 */
@Service
@Slf4j
public class TelefonBildirimService {

    public record Mesaj(String baslik, String metin, String link, boolean acil) {}

    private record Bilet(String token, Instant zaman) {}

    /** Expo tek istekte en çok 100 bildirim kabul eder. */
    private static final int PAKET = 100;
    /** Expo teslim sonucunu birkaç dakikada hazırlar, bir gün saklar. */
    private static final Duration SONUC_BEKLEME = Duration.ofMinutes(15), SONUC_OMRU = Duration.ofHours(23);

    private final TelefonCihaziRepository cihazRepository;
    private final KullaniciRepository kullaniciRepository;
    private final RestClient expo;
    @Getter
    private final boolean acik;
    /** Sonucu henüz sorulmamış gönderimler (Expo bilet no → cihaz). Sunucu yeniden başlarsa kaybolması zararsızdır. */
    private final Map<String, Bilet> biletler = new ConcurrentHashMap<>();

    public TelefonBildirimService(TelefonCihaziRepository cihazRepository, KullaniciRepository kullaniciRepository,
                                  @Value("${keepup.telefon-bildirimi.acik:false}") boolean acik,
                                  @Value("${keepup.telefon-bildirimi.expo-anahtari:}") String anahtar,
                                  @Value("${keepup.telefon-bildirimi.adres:https://exp.host/--/api/v2/push}") String adres) {
        this.cihazRepository = cihazRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.acik = acik;
        var baglanti = new SimpleClientHttpRequestFactory();
        baglanti.setConnectTimeout(Duration.ofSeconds(10));
        baglanti.setReadTimeout(Duration.ofSeconds(15));
        RestClient.Builder kurucu = RestClient.builder().requestFactory(baglanti).baseUrl(adres);
        if (!anahtar.isBlank()) kurucu.defaultHeader("Authorization", "Bearer " + anahtar.trim());
        this.expo = kurucu.build();
    }

    @Transactional
    public void cihazEkle(Kullanici kullanici, String token) {
        if (!acik) throw new HataliIstekException("Telefon bildirimleri şu an kapalı.");
        // Aynı telefonda başka bir hesaba geçildiyse eski hesabın bildirimleri artık buraya gelmez
        TelefonCihazi cihaz = cihazRepository.findByToken(token).orElseGet(() -> TelefonCihazi.builder().token(token).build());
        cihaz.setKullanici(kullaniciRepository.getReferenceById(kullanici.getId()));
        cihaz.setKayitZamani(java.time.LocalDateTime.now());
        cihazRepository.save(cihaz);
    }

    @Transactional
    public void cihazCikar(Kullanici kullanici, String token) {
        cihazRepository.findByToken(token)
                .filter(c -> c.getKullanici().getId().equals(kullanici.getId()))
                .ifPresent(cihazRepository::delete);
    }

    /** Arka planda gönderir; Expo'ya ulaşılamazsa yalnızca telefona düşmez, uygulamadaki bildirim yine durur. */
    public void gonder(Collection<Long> aliciIdleri, Mesaj mesaj) {
        if (!acik || aliciIdleri.isEmpty()) return;
        List<String> tokenlar = cihazRepository.tokenlar(aliciIdleri);
        if (tokenlar.isEmpty()) return;
        Thread.startVirtualThread(() -> {
            for (int i = 0; i < tokenlar.size(); i += PAKET) {
                paketGonder(tokenlar.subList(i, Math.min(i + PAKET, tokenlar.size())), mesaj);
            }
        });
    }

    private void paketGonder(List<String> tokenlar, Mesaj mesaj) {
        List<Map<String, Object>> govde = tokenlar.stream().map(token -> Map.<String, Object>of(
                "to", token, "title", mesaj.baslik(), "body", mesaj.metin(), "data", Map.of("link", mesaj.link()),
                "sound", "default", "channelId", "etkinlik", "priority", mesaj.acil() ? "high" : "default")).toList();
        try {
            Map<?, ?> yanit = expo.post().uri("/send").contentType(MediaType.APPLICATION_JSON).body(govde).retrieve().body(Map.class);
            if (yanit == null || !(yanit.get("data") instanceof List<?> sonuclar)) return;
            for (int i = 0; i < Math.min(sonuclar.size(), tokenlar.size()); i++) {
                if (!(sonuclar.get(i) instanceof Map<?, ?> sonuc)) continue;
                if (sonuc.get("id") instanceof String bilet) biletler.put(bilet, new Bilet(tokenlar.get(i), Instant.now()));
                else hatayiIsle(sonuc, tokenlar.get(i));
            }
        } catch (Exception e) {
            log.warn("Telefon bildirimi gönderilemedi: {}", e.getMessage());
        }
    }

    /** Uygulamayı kaldıranların cihazı ancak teslim sonucundan anlaşılır; o cihazlara gönderim kesilir. */
    @Scheduled(fixedDelay = 900_000, initialDelay = 900_000)
    public void sonuclariSor() {
        Instant simdi = Instant.now();
        biletler.values().removeIf(b -> b.zaman().isBefore(simdi.minus(SONUC_OMRU)));
        List<String> idler = biletler.entrySet().stream()
                .filter(b -> b.getValue().zaman().isBefore(simdi.minus(SONUC_BEKLEME)))
                .map(Map.Entry::getKey).limit(1000).toList();
        sonuclariSor(idler);
    }

    void sonuclariSor(List<String> idler) {
        if (idler.isEmpty()) return;
        try {
            Map<?, ?> yanit = expo.post().uri("/getReceipts").contentType(MediaType.APPLICATION_JSON).body(Map.of("ids", idler)).retrieve().body(Map.class);
            if (yanit == null || !(yanit.get("data") instanceof Map<?, ?> sonuclar)) return;
            sonuclar.forEach((id, sonuc) -> {
                Bilet bilet = biletler.remove(String.valueOf(id));
                if (bilet != null && sonuc instanceof Map<?, ?> s && !"ok".equals(s.get("status"))) hatayiIsle(s, bilet.token());
            });
        } catch (Exception e) {
            log.warn("Telefon bildirimi sonuçları alınamadı: {}", e.getMessage());
        }
    }

    List<String> bekleyenBiletler() {
        return List.copyOf(biletler.keySet());
    }

    private void hatayiIsle(Map<?, ?> sonuc, String token) {
        Object hata = sonuc.get("details") instanceof Map<?, ?> d ? d.get("error") : null;
        if ("DeviceNotRegistered".equals(hata)) cihazRepository.tokenlariSil(List.of(token));
        else log.warn("Telefon bildirimi teslim edilemedi ({}): {}", hata, sonuc.get("message"));
    }
}
