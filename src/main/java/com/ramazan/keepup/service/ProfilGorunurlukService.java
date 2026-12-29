package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.ProfilBolumu;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.TakipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Profilin bölümlerini (geçmiş, etkinlikler, rotalar, istatistikler) kimlerin göreceği */
@Service
@RequiredArgsConstructor
public class ProfilGorunurlukService {

    private final KullaniciRepository kullaniciRepository;
    private final TakipRepository takipRepository;
    private final EngellemeService engellemeService;

    /** Bakan kişinin görebildiği bölümler. Aralarında engel varsa seçim ne olursa olsun hiçbirini göremez. */
    public Set<ProfilBolumu> acikBolumler(Kullanici sahip, Kullanici bakan) {
        if (kendisiMi(sahip, bakan)) return EnumSet.allOf(ProfilBolumu.class);
        Set<ProfilBolumu> acik = EnumSet.noneOf(ProfilBolumu.class);
        if (engellemeService.gizliMi(sahip, bakan)) return acik;
        boolean takipci = bakan != null && takipRepository.existsByTakipciIdAndTakipEdilenId(bakan.getId(), sahip.getId());
        for (ProfilBolumu bolum : ProfilBolumu.values()) {
            // Üyelik bitince istatistikler sahibine de kapanır; seçim saklanır
            if (bolum == ProfilBolumu.STATISTICS && !sahip.isPremiumMu()) continue;
            Gorunurluk g = sahip.gorunurluk(bolum);
            if (g == Gorunurluk.PUBLIC || (g == Gorunurluk.FOLLOWERS && takipci)) acik.add(bolum);
        }
        return acik;
    }

    public boolean gorebilirMi(ProfilBolumu bolum, Kullanici sahip, Kullanici bakan) {
        return acikBolumler(sahip, bakan).contains(bolum);
    }

    public Map<ProfilBolumu, Gorunurluk> secimler(Kullanici sahip) {
        Map<ProfilBolumu, Gorunurluk> secimler = new EnumMap<>(ProfilBolumu.class);
        Arrays.stream(ProfilBolumu.values()).forEach(b -> secimler.put(b, sahip.gorunurluk(b)));
        return secimler;
    }

    @Transactional
    public void degistir(Long kullaniciId, ProfilBolumu bolum, Gorunurluk gorunurluk) {
        kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"))
                .gorunurlukSec(bolum, gorunurluk);
    }

    static boolean kendisiMi(Kullanici sahip, Kullanici bakan) {
        return bakan != null && Objects.equals(sahip.getId(), bakan.getId());
    }
}
