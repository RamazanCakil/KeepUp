package com.ramazan.keepup.service;

import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Küçültme özelliğinden önce yüklenmiş büyük fotoğrafları, uygulama açılınca arka planda küçültür.
 * Asılları "uploads-yedek" klasöründe kalır; küçülmüş fotoğraf bir daha işlenmez.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EskiFotografKucultucu {

    private final DosyaDepolamaService dosyaDepolamaService;
    private final KullaniciRepository kullaniciRepository;

    @Value("${keepup.eski-fotograflari-kucult:true}")
    private boolean acik;

    @EventListener(ApplicationReadyEvent.class)
    public void baslat() {
        if (!acik) return;
        Thread.ofPlatform().name("fotograf-kucultme").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
            try {
                Set<String> avatarlar = Set.copyOf(kullaniciRepository.findAvatarUrlleri());
                int adet = dosyaDepolamaService.eskileriKucult(avatarlar);
                if (adet > 0) log.info("{} eski fotoğraf küçültüldü, asılları yedek klasöründe", adet);
            } catch (RuntimeException e) {
                log.error("Eski fotoğraflar küçültülemedi", e);
            }
        });
    }
}
