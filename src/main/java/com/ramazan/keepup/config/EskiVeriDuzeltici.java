package com.ramazan.keepup.config;

import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Geliştirme döneminden kalan verileri yayına uygun hale getirir (her açılışta çalışır, düzeltilecek bir şey yoksa dokunmaz).
 * Eski örnek hesapların herkesçe bilinen şifresini kapatır: hesap ve içeriği kalır ama o şifreyle giriş yapılamaz.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EskiVeriDuzeltici implements ApplicationRunner {

    private static final String ESKI_ORNEK_SIFRE = "keepup123";
    private static final List<String> ORNEK_HESAPLAR =
            List.of("ramazan", "kanor", "kanor_dogada", "buraky", "selin_runs", "mertc", "gizem_k");

    private final KullaniciRepository kullaniciRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final PasswordEncoder sifreKodlayici;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String kullaniciAdi : ORNEK_HESAPLAR) {
            kullaniciRepository.findByKullaniciAdi(kullaniciAdi)
                    .filter(k -> k.getSifre() != null && sifreKodlayici.matches(ESKI_ORNEK_SIFRE, k.getSifre()))
                    .ifPresent(k -> {
                        k.setSifre(sifreKodlayici.encode(UUID.randomUUID().toString()));
                        kullaniciRepository.save(k);
                        log.warn("Örnek hesabın herkesçe bilinen şifresi kapatıldı: {}", kullaniciAdi);
                    });
        }
        grupEtkinligiRepository.findAll().stream().filter(e -> e.getDurum() == null).forEach(e -> {
            e.setDurum(EtkinlikDurumu.PLANNED);
            grupEtkinligiRepository.save(e);
        });
    }
}
