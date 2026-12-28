package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.KullaniciProfiliYaniti;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.Takip;
import com.ramazan.keepup.model.Post;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.TakipRepository;
import com.ramazan.keepup.repository.PostRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TakipService {

    private final TakipRepository takipRepository;
    private final KullaniciRepository kullaniciRepository;
    private final PostRepository postRepository;
    private final EngellemeService engellemeService;
    private final PostService postService;

    @Transactional
    public boolean kullaniciTakipEt(Long takipciId, Long hedefKullaniciId) {
        if (takipciId.equals(hedefKullaniciId)) {
            throw new HataliIstekException("Kendi hesabınızı takip edemezsiniz.");
        }

        Kullanici takipci = kullaniciRepository.findById(takipciId)
                .orElseThrow(() -> new KaynakBulunamadiException("Takip eden kullanıcı bulunamadı: " + takipciId));
        Kullanici hedef = kullaniciRepository.findById(hedefKullaniciId)
                .filter(k -> k.getSilinmeZamani() == null && !engellemeService.gizliMi(k, takipci))
                .orElseThrow(() -> new KaynakBulunamadiException("Takip edilecek kullanıcı bulunamadı: " + hedefKullaniciId));

        if (takipRepository.existsByTakipciIdAndTakipEdilenId(takipciId, hedefKullaniciId)) {
            return false; // Zaten takip ediyor
        }

        Takip takip = Takip.builder()
                .takipci(takipci)
                .takipEdilen(hedef)
                .olusturulmaZamani(LocalDateTime.now())
                .build();

        takipRepository.save(takip);
        return true;
    }

    @Transactional
    public boolean kullaniciTakiptenCik(Long takipciId, Long hedefKullaniciId) {
        if (takipRepository.existsByTakipciIdAndTakipEdilenId(takipciId, hedefKullaniciId)) {
            takipRepository.deleteByTakipciIdAndTakipEdilenId(takipciId, hedefKullaniciId);
            return true;
        }
        return false;
    }

    public boolean takipEdiyorMu(Long takipciId, Long hedefKullaniciId) {
        if (takipciId == null || hedefKullaniciId == null) return false;
        return takipRepository.existsByTakipciIdAndTakipEdilenId(takipciId, hedefKullaniciId);
    }

    public long getTakipciSayisi(Long kullaniciId) {
        return takipRepository.countByTakipEdilenId(kullaniciId);
    }

    public long getTakipEdilenSayisi(Long kullaniciId) {
        return takipRepository.countByTakipciId(kullaniciId);
    }

    public List<Kullanici> getTakipciler(Long kullaniciId, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return takipRepository.findByTakipEdilenId(kullaniciId).stream()
                .map(Takip::getTakipci)
                .filter(k -> !gizliler.contains(k.getId()))
                .collect(Collectors.toList());
    }

    public List<Kullanici> getTakipEdilenler(Long kullaniciId, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return takipRepository.findByTakipciId(kullaniciId).stream()
                .map(Takip::getTakipEdilen)
                .filter(k -> !gizliler.contains(k.getId()))
                .collect(Collectors.toList());
    }

    /**
     * Strava Takip Akışı (Following Feed):
     * Yalnızca takip edilen sporcuların paylaştığı gönderileri getirir.
     */
    public List<Post> getTakipAkisi(Kullanici ben) {
        List<Long> takipEdilenIdler = new ArrayList<>(takipRepository.findTakipEdilenKullaniciIdleri(ben.getId()));
        takipEdilenIdler.removeAll(engellemeService.gizliIdler(ben)); // askıya alınmış hesaplar
        if (takipEdilenIdler.isEmpty()) {
            return Collections.emptyList();
        }
        return postService.gorunenler(postRepository.findAllByOrderByOlusturulmaZamaniDesc(), ben).stream()
                .filter(p -> p.getKullanici() != null && takipEdilenIdler.contains(p.getKullanici().getId()))
                .collect(Collectors.toList());
    }
}
