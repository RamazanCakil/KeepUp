package com.ramazan.keepup.controller;

import com.ramazan.keepup.repository.ChatMesajiRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.PostRepository;
import com.ramazan.keepup.repository.RotaRepository;
import com.ramazan.keepup.service.VeritabaniYedekService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

@RestController
@RequestMapping("/api/database")
@RequiredArgsConstructor
public class VeritabaniController {

    private final VeritabaniYedekService veritabaniYedekService;
    private final RotaRepository rotaRepository;
    private final PostRepository postRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final Environment ortam;

    /**
     * Tüm veritabanını (Rotalar, Postlar, Aktiviteler, Sohbetler)
     * doğrudan indirilebilir MySQL SQL dosyası olarak verir.
     */
    @GetMapping("/export-sql")
    public ResponseEntity<byte[]> veritabaniSqlDisaAktar() {
        String sql = veritabaniYedekService.sqlDokumuUret();
        byte[] baytlar = sql.getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"keepup_mysql_dump.sql\"")
                .contentType(MediaType.parseMediaType("application/sql"))
                .contentLength(baytlar.length)
                .body(baytlar);
    }

    /**
     * SQL yedeğini doğrudan proje ana dizinine ve resources klasörüne kaydeder.
     */
    @PostMapping("/save-dump")
    public ResponseEntity<Map<String, Object>> dokumuDiskeKaydet() {
        String projeKokYolu = "keepup_mysql_dump.sql";
        veritabaniYedekService.dokumuDosyayaKaydet(projeKokYolu);

        return ResponseEntity.ok(Map.of(
                "basarili", true,
                "mesaj", "MySQL SQL yedeği başarıyla oluşturuldu.",
                "yol", projeKokYolu
        ));
    }

    /**
     * Veritabanı ve tablo durum bilgisini döndürür.
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getVeritabaniDurumu() {
        String[] aktifProfiller = ortam.getActiveProfiles();
        boolean mysqlMi = Arrays.asList(aktifProfiller).contains("mysql");

        return ResponseEntity.ok(Map.of(
                "aktifMotor", mysqlMi ? "MySQL 8.0" : "H2 In-Memory (Geliştirme)",
                "rotaSayisi", rotaRepository.count(),
                "postSayisi", postRepository.count(),
                "etkinlikSayisi", grupEtkinligiRepository.count(),
                "mesajSayisi", chatMesajiRepository.count(),
                "dokumDosyaYolu", "keepup_mysql_dump.sql"
        ));
    }
}
