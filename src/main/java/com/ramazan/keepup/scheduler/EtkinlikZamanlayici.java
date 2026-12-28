package com.ramazan.keepup.scheduler;

import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.service.GrupEtkinligiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;

/**
 * "Aktivite zamanı gelince sistem başlayacak":
 * Her 30 saniyede bir planlanan etkinliklerin saatini kontrol eder,
 * zamanı gelenleri ACTIVE yapar; herkes bitirdiyse ya da süre dolduysa COMPLETED yapar.
 * Durum veritabanında (group_events.status) saklanır.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EtkinlikZamanlayici {

    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final GrupEtkinligiService grupEtkinligiService;

    @Scheduled(fixedDelay = 30_000, initialDelay = 5_000)
    public void etkinlikDurumlariniGuncelle() {
        List<GrupEtkinligi> acikEtkinlikler = grupEtkinligiRepository.findByDurumIn(EnumSet.of(EtkinlikDurumu.PLANNED, EtkinlikDurumu.ACTIVE));
        for (GrupEtkinligi etkinlik : acikEtkinlikler) {
            try {
                EtkinlikDurumu onceki = etkinlik.getDurum();
                EtkinlikDurumu yeni = grupEtkinligiService.durumuGuncelle(etkinlik).getDurum();
                if (onceki != yeni) {
                    log.info("Etkinlik #{} durumu: {} → {}", etkinlik.getId(), onceki, yeni);
                }
            } catch (Exception e) {
                log.warn("Etkinlik #{} durumu güncellenemedi: {}", etkinlik.getId(), e.getMessage());
            }
        }
    }
}
