package com.ramazan.keepup.scheduler;

import com.ramazan.keepup.service.GuvenlikService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Süresi dolan acil durum uyarılarını (konumlarıyla) ve biten konum paylaşımlarını siler. Süresi dolanlar o ana kadar da kimseye gösterilmez. */
@Component
@RequiredArgsConstructor
@Slf4j
public class GuvenlikTemizleyici {

    private final GuvenlikService guvenlikService;

    @Scheduled(fixedDelay = 900_000, initialDelay = 60_000)
    public void bitenleriSil() {
        int silinen = guvenlikService.bitenleriSil();
        if (silinen > 0) log.info("{} bitmiş uyarı ya da konum paylaşımı silindi", silinen);
    }
}
