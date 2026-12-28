package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.KonumGuncellemeIstegi;
import com.ramazan.keepup.model.Kullanici;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Canlı aktivite sırasında katılımcıların son konumlarını bellekte tutar ve WebSocket ile yayınlar.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CanliKonumService {

    private final SimpMessagingTemplate mesajSablonu;
    private final EngellemeService engellemeService;
    private final UzaklasmaTakibi uzaklasmaTakibi;

    // etkinlikId -> (kullaniciId -> son konum). Kişi bitirene, ayrılana ya da etkinlik bitene kadar bellekte kalır
    private final Map<Long, Map<Long, KonumGuncellemeIstegi>> aktifKonumlar = new ConcurrentHashMap<>();

    /** Kimliği sunucu tarafında doğrulanmış kullanıcının konumunu kaydeder ve gruba yayınlar. */
    public KonumGuncellemeIstegi konumGuncelle(Long etkinlikId, Kullanici kullanici, KonumGuncellemeIstegi guncelleme) {
        guncelleme.setEtkinlikId(etkinlikId);
        guncelleme.setKullaniciId(kullanici.getId());
        guncelleme.setKullaniciAdi(kullanici.getKullaniciAdi());
        guncelleme.setAdSoyad(kullanici.getAdSoyad());
        guncelleme.setAvatarUrl(kullanici.getAvatarUrl());
        guncelleme.setZamanDamgasi(LocalDateTime.now());

        aktifKonumlar.computeIfAbsent(etkinlikId, id -> new ConcurrentHashMap<>()).put(kullanici.getId(), guncelleme);
        try {
            mesajSablonu.convertAndSend("/topic/event." + etkinlikId + ".location", (Object) guncelleme);
        } catch (Exception e) {
            log.debug("Konum yayınlanamadı: {}", e.getMessage());
        }
        return guncelleme;
    }

    /** Son 2 dakika içinde konum gönderen katılımcılar (bakan kişiyle arasında engel olanlar hariç). */
    public List<KonumGuncellemeIstegi> getEtkinlikAktifKonumlari(Long etkinlikId, Kullanici bakan) {
        Map<Long, KonumGuncellemeIstegi> etkinlikHaritasi = aktifKonumlar.get(etkinlikId);
        if (etkinlikHaritasi == null) return Collections.emptyList();
        LocalDateTime limit = LocalDateTime.now().minusMinutes(2);
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        List<KonumGuncellemeIstegi> liste = new ArrayList<>();
        for (KonumGuncellemeIstegi l : etkinlikHaritasi.values()) {
            if (l.getZamanDamgasi() != null && l.getZamanDamgasi().isAfter(limit) && !gizliler.contains(l.getKullaniciId())) liste.add(l);
        }
        return liste;
    }

    /** Ne kadar eski olursa olsun bilinen son konum: acil durum uyarısı ve yakınla paylaşma için */
    public Optional<KonumGuncellemeIstegi> getSonKonum(Long etkinlikId, Long kullaniciId) {
        return Optional.ofNullable(aktifKonumlar.getOrDefault(etkinlikId, Map.of()).get(kullaniciId));
    }

    /** Etkinlik bitti ya da silindi */
    public void etkinligiKaldir(Long etkinlikId) {
        aktifKonumlar.remove(etkinlikId);
        uzaklasmaTakibi.etkinligiKaldir(etkinlikId);
    }

    public void kullaniciyiKaldir(Long kullaniciId) {
        aktifKonumlar.keySet().forEach(etkinlikId -> kullaniciKonumunuKaldir(etkinlikId, kullaniciId));
    }

    public void kullaniciKonumunuKaldir(Long etkinlikId, Long kullaniciId) {
        Map<Long, KonumGuncellemeIstegi> etkinlikHaritasi = aktifKonumlar.get(etkinlikId);
        if (etkinlikHaritasi != null && etkinlikHaritasi.remove(kullaniciId) != null) {
            try {
                mesajSablonu.convertAndSend("/topic/event." + etkinlikId + ".leave", (Object) Map.of("kullaniciId", kullaniciId));
            } catch (Exception ignored) {
            }
        }
    }
}
