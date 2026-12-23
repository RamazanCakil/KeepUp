package com.ramazan.keepup.scheduler;

import com.ramazan.keepup.service.PremiumService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Her 5 dakikada bir sonucu belli olmayan Premium ödemelerini iyzico'ya sorar. */
@Component
@RequiredArgsConstructor
public class OdemeZamanlayici {

    private final PremiumService premiumService;

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void bekleyenOdemeleriKontrolEt() {
        premiumService.bekleyenleriKontrolEt();
    }
}
