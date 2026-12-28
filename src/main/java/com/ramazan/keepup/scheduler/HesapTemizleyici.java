package com.ramazan.keepup.scheduler;

import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.service.EpostaDogrulamaService;
import com.ramazan.keepup.service.HesapSilmeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/** E-posta adresi iki gün içinde doğrulanmayan hesapları siler. */
@Component
@RequiredArgsConstructor
@Slf4j
public class HesapTemizleyici {

    private final KullaniciRepository kullaniciRepository;
    private final HesapSilmeService hesapSilmeService;

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 120_000)
    public void dogrulanmayanlariSil() {
        List<Long> idler = kullaniciRepository.dogrulanmamisIdler(LocalDateTime.now().minus(EpostaDogrulamaService.SILINME_SURESI));
        idler.forEach(hesapSilmeService::dogrulanmamisiSil);
        if (!idler.isEmpty()) log.info("E-postası doğrulanmayan {} hesap silindi", idler.size());
    }
}
