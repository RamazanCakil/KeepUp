package com.ramazan.keepup.scheduler;

import com.ramazan.keepup.service.BildirimService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Saklama süresi dolan bildirimleri siler. */
@Component
@RequiredArgsConstructor
@Slf4j
public class BildirimTemizleyici {

    private final BildirimService bildirimService;

    @Scheduled(fixedDelay = 21_600_000, initialDelay = 180_000)
    public void eskileriSil() {
        int silinen = bildirimService.eskileriSil();
        if (silinen > 0) log.info("{} eski bildirim silindi", silinen);
    }
}
