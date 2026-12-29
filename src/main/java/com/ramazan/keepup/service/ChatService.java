package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.ChatMesaji;
import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.ChatMesajiRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Paylaşılan rotaya katılanların grup sohbeti.
 * Yalnızca katılımcılar mesajları okuyabilir ve yazabilir. Kişi sayısı şartı varsa sohbet o sayıya ulaşılınca açılır.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final ChatMesajiRepository chatMesajiRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final SimpMessagingTemplate mesajSablonu;
    private final EngellemeService engellemeService;
    private final BildirimService bildirimService;

    public List<ChatMesaji> getMesajlar(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = acikSohbetGerekli(etkinlikId, kullanici);
        return gorunenler(chatMesajiRepository.findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc(etkinlik.getId()), kullanici);
    }

    public List<ChatMesaji> getSonrakiMesajlar(Long etkinlikId, Long sonrakiId, Kullanici kullanici) {
        if (sonrakiId == null) return getMesajlar(etkinlikId, kullanici);
        GrupEtkinligi etkinlik = acikSohbetGerekli(etkinlikId, kullanici);
        return gorunenler(chatMesajiRepository.findByGrupEtkinligiIdAndIdGreaterThanOrderByIdAsc(etkinlik.getId(), sonrakiId), kullanici);
    }

    private List<ChatMesaji> gorunenler(List<ChatMesaji> mesajlar, Kullanici bakan) {
        if (mesajlar.isEmpty()) return mesajlar;
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return mesajlar.stream().filter(m -> !gizliler.contains(m.getGonderenId())).toList();
    }

    @Transactional
    public ChatMesaji mesajGonder(Long etkinlikId, String icerik, Kullanici gonderen) {
        GrupEtkinligi etkinlik = acikSohbetGerekli(etkinlikId, gonderen);
        String metin = icerik == null ? "" : icerik.trim();
        if (metin.isEmpty()) throw new HataliIstekException("Mesaj boş olamaz.");
        if (metin.length() > 1000) throw new HataliIstekException("Mesaj en fazla 1000 karakter olabilir.");

        ChatMesaji mesaj = ChatMesaji.builder()
                .grupEtkinligi(etkinlik)
                .gonderen(gonderen)
                .gonderenAdSoyad(gonderen.getAdSoyad())
                .gonderenEtiket("@" + gonderen.getKullaniciAdi())
                .gonderenAvatarUrl(gonderen.getAvatarUrl())
                .icerik(metin)
                .sistemMesajiMi(false)
                .gonderilmeZamani(LocalDateTime.now())
                .build();

        ChatMesaji kaydedilen = chatMesajiRepository.save(mesaj);
        yayinla(kaydedilen);
        bildirimService.mesajGeldi(etkinlikId, gonderen.getId());
        return kaydedilen;
    }

    @Transactional
    public void sistemMesajiGonder(GrupEtkinligi etkinlik, String metin) {
        if (etkinlik == null) return;
        ChatMesaji sistemMesaji = ChatMesaji.builder()
                .grupEtkinligi(etkinlik)
                .gonderenAdSoyad("KeepUp")
                .gonderenEtiket("@keepup")
                .icerik(metin)
                .sistemMesajiMi(true)
                .gonderilmeZamani(LocalDateTime.now())
                .build();
        yayinla(chatMesajiRepository.save(sistemMesaji));
    }

    private GrupEtkinligi acikSohbetGerekli(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = katilimciGerekli(etkinlikId, kullanici);
        if (etkinlik.kisiBekleniyorMu()) {
            throw new ErisimEngellendiException(etkinlik.getDurum() == EtkinlikDurumu.CANCELLED
                    ? "Etkinlik kişi sayısı tamamlanmadan iptal edildi, grup sohbeti açılmadı."
                    : "Grup sohbeti " + etkinlik.getKisiSarti() + " kişi olunca açılır.");
        }
        return etkinlik;
    }

    public GrupEtkinligi katilimciGerekli(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = grupEtkinligiRepository.findById(etkinlikId)
                .orElseThrow(() -> new KaynakBulunamadiException("Grup bulunamadı: " + etkinlikId));
        if (!etkinlik.katilimciMi(kullanici)) {
            throw new ErisimEngellendiException("Bu grup sohbetini görmek için önce rotaya katılmalısınız.");
        }
        return etkinlik;
    }

    private void yayinla(ChatMesaji mesaj) {
        try {
            mesajSablonu.convertAndSend("/topic/event." + mesaj.getGrupEtkinligi().getId() + ".chat", (Object) mesaj);
        } catch (Exception e) {
            log.debug("Sohbet mesajı WebSocket ile yayınlanamadı: {}", e.getMessage());
        }
    }
}
