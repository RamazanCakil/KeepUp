package com.ramazan.keepup.config;

import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.service.EngellemeService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Grup sohbeti ve canlı konum yayınlarını yalnızca o etkinliğin katılımcıları dinleyebilir.
 * Kişi sayısı şartı tamamlanmadan sohbet kapalı olduğu için dinlenemez.
 * Tarayıcıdan WebSocket ile mesaj gönderilmez (gönderme işi REST üzerindendir), o yüzden SEND kapalıdır.
 */
@Component
@RequiredArgsConstructor
public class WebSocketYetkilendirici implements ChannelInterceptor {

    private static final Pattern ETKINLIK_KANALI = Pattern.compile("/topic/event\\.(\\d{1,18})\\.(chat|location|leave|system)");

    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final EngellemeService engellemeService;

    @Override
    public Message<?> preSend(Message<?> mesaj, MessageChannel kanal) {
        SimpMessageType tur = SimpMessageHeaderAccessor.getMessageType(mesaj.getHeaders());
        if (tur == SimpMessageType.MESSAGE) throw new AccessDeniedException("Bu kanala mesaj gönderilemez.");
        if (tur == SimpMessageType.SUBSCRIBE && !dinleyebilirMi(mesaj)) {
            throw new AccessDeniedException("Bu kanalı yalnızca etkinliğin katılımcıları dinleyebilir.");
        }
        return mesaj;
    }

    /** Kanal herkese aynı mesajı yollar, engellenen ayıklanamaz. Aralarında engel olanlar REST üzerinden (ayıklanmış) okur. */
    private boolean engelliUyeVarMi(GrupEtkinligi etkinlik, Kullanici kullanici) {
        Set<Long> gizliler = engellemeService.gizliIdler(kullanici);
        return etkinlik.getKatilimcilar().stream().anyMatch(k -> gizliler.contains(k.getKullaniciId()));
    }

    private boolean dinleyebilirMi(Message<?> mesaj) {
        String hedef = SimpMessageHeaderAccessor.getDestination(mesaj.getHeaders());
        Matcher m = ETKINLIK_KANALI.matcher(hedef != null ? hedef : "");
        return m.matches()
                && SimpMessageHeaderAccessor.getUser(mesaj.getHeaders()) instanceof Authentication auth
                && auth.getPrincipal() instanceof Kullanici kullanici
                && grupEtkinligiRepository.findById(Long.valueOf(m.group(1))).filter(e -> e.katilimciMi(kullanici) && !e.kisiBekleniyorMu() && !engelliUyeVarMi(e, kullanici)).isPresent();
    }
}
