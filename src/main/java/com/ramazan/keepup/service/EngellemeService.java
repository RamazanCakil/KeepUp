package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Engelleme;
import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.EngellemeRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.TakipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Üyelerin birbirini engellemesi. Engel iki yönlüdür: iki taraf da diğerinin profilini, gönderilerini, yorumlarını,
 * düzenlediği etkinlikleri, sohbet mesajlarını ve canlı konumunu görmez.
 */
@Service
@RequiredArgsConstructor
public class EngellemeService {

    private final EngellemeRepository engellemeRepository;
    private final KullaniciRepository kullaniciRepository;
    private final TakipRepository takipRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;

    /** İçeriği bu kişiye gösterilmeyecek üyeler: arasında engel olanlar askıya alınmış ve e-postası onaylanmamış hesaplar. */
    public Set<Long> gizliIdler(Kullanici bakan) {
        Set<Long> idler = new HashSet<>(kullaniciRepository.gorunmeyenIdler());
        if (bakan != null) {
            idler.addAll(engellemeRepository.engellediklerininIdleri(bakan.getId()));
            idler.addAll(engellemeRepository.engelleyenlerinIdleri(bakan.getId()));
            idler.remove(bakan.getId());
        }
        return idler;
    }

    public boolean gizliMi(Kullanici sahip, Kullanici bakan) {
        return sahip != null && gizliIdler(bakan).contains(sahip.getId());
    }

    public boolean engelledimMi(Kullanici ben, Long digerId) {
        return ben != null && engellemeRepository.existsByEngelleyenIdAndEngellenenId(ben.getId(), digerId);
    }

    public List<Kullanici> getEngellediklerim(Kullanici ben) {
        return engellemeRepository.engellediklerim(ben.getId()).stream().map(Engelleme::getEngellenen).toList();
    }

    @Transactional
    public void engelle(Kullanici ben, Long hedefId) {
        if (ben.getId().equals(hedefId)) throw new HataliIstekException("Kendini engelleyemezsin.");
        Kullanici hedef = kullaniciRepository.findById(hedefId).filter(k -> k.getSilinmeZamani() == null && !k.isDogrulamaBekliyor())
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"));
        if (engelledimMi(ben, hedefId)) return;

        engellemeRepository.save(Engelleme.builder()
                .engelleyen(kullaniciRepository.getReferenceById(ben.getId())).engellenen(hedef)
                .olusturulmaZamani(LocalDateTime.now()).build());
        takipRepository.deleteByTakipciIdAndTakipEdilenId(ben.getId(), hedefId);
        takipRepository.deleteByTakipciIdAndTakipEdilenId(hedefId, ben.getId());
        planlananlardanCikar(ben, hedef);
        planlananlardanCikar(hedef, ben);
    }

    @Transactional
    public void engeliKaldir(Kullanici ben, Long hedefId) {
        engellemeRepository.deleteByEngelleyenIdAndEngellenenId(ben.getId(), hedefId);
    }

    /**
     * Birinin düzenlediği, henüz başlamamış etkinliklerden diğerini çıkarır. Başlamış etkinliklerde kalır,
     * yoksa aktivitesini kaydedemezdi; orada da birbirlerinin mesajını ve konumunu görmezler.
     */
    private void planlananlardanCikar(Kullanici katilimci, Kullanici organizator) {
        for (GrupEtkinligi e : grupEtkinligiRepository.findByKatilimciKullaniciId(katilimci.getId())) {
            if (e.getDurum() == EtkinlikDurumu.PLANNED && e.organizatorMu(organizator)) e.katilimciCikar(katilimci);
        }
    }
}
