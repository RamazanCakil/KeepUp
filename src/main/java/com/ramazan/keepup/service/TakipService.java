package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.KisiYaniti;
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

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class TakipService {

    private static final int EN_KISA_ARAMA = 2, EN_COK_SONUC = 30;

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
        return takipRepository.gorunenTakipciSayisi(kullaniciId);
    }

    public long getTakipEdilenSayisi(Long kullaniciId) {
        return takipRepository.gorunenTakipEdilenSayisi(kullaniciId);
    }

    /** Beni takip edenler. Liste yalnızca sahibine açıktır; başkaları profilde sadece sayıyı görür. */
    @Transactional(readOnly = true)
    public List<KisiYaniti> getTakipcilerim(Kullanici ben) {
        return kisilereDonustur(takipRepository.findByTakipEdilenIdOrderByIdDesc(ben.getId()).stream().map(Takip::getTakipci), ben);
    }

    @Transactional(readOnly = true)
    public List<KisiYaniti> getTakipEttiklerim(Kullanici ben) {
        return kisilereDonustur(takipRepository.findByTakipciIdOrderByIdDesc(ben.getId()).stream().map(Takip::getTakipEdilen), ben);
    }

    private List<KisiYaniti> kisilereDonustur(Stream<Kullanici> kisiler, Kullanici ben) {
        Set<Long> gizliler = engellemeService.gizliIdler(ben);
        Set<Long> takipEttiklerim = new HashSet<>(takipRepository.findTakipEdilenKullaniciIdleri(ben.getId()));
        return kisiler.filter(k -> !gizliler.contains(k.getId()))
                .map(k -> KisiYaniti.olustur(k, takipEttiklerim.contains(k.getId()))).toList();
    }

    /**
     * Ad soyad ve kullanıcı adında arar (e-postada aramaz). Büyük/küçük harf ve Türkçe karakter fark etmez: "isik" → "Işık".
     * Kendim, arada engel olanlar, askıdaki, silinmiş ve e-postası onaylanmamış hesaplar çıkmaz.
     * Türkçe harfler veritabanından veritabanına farklı karşılaştırıldığı için eşleşmeye burada bakılır.
     */
    @Transactional(readOnly = true)
    public List<KisiYaniti> kisiAra(String metin, Kullanici ben) {
        String aranan = sadelestir(metin == null ? "" : metin.strip().replaceFirst("^@", "").strip());
        if (aranan.length() < EN_KISA_ARAMA) return List.of();
        String[] kelimeler = aranan.split("\\s+");
        Set<Long> gizliler = engellemeService.gizliIdler(ben);

        record Aday(Long id, int sira, String ad) {}
        List<Long> idler = kullaniciRepository.aramaSatirlari().stream()
                .filter(k -> !k.getId().equals(ben.getId()) && !gizliler.contains(k.getId()))
                .map(k -> {
                    String ad = sadelestir(k.getAdSoyad()), kullaniciAdi = sadelestir(k.getKullaniciAdi());
                    if (!Arrays.stream(kelimeler).allMatch((ad + " " + kullaniciAdi)::contains)) return null;
                    // Önce adı, soyadı ya da kullanıcı adı aranan metinle başlayanlar
                    boolean basta = (" " + ad).contains(" " + aranan) || kullaniciAdi.startsWith(aranan);
                    return new Aday(k.getId(), basta ? 0 : 1, ad);
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(Aday::sira).thenComparing(Aday::ad).thenComparing(Aday::id))
                .limit(EN_COK_SONUC).map(Aday::id).toList();

        Map<Long, Kullanici> bulunanlar = kullaniciRepository.findAllById(idler).stream().collect(Collectors.toMap(Kullanici::getId, k -> k));
        return kisilereDonustur(idler.stream().map(bulunanlar::get).filter(Objects::nonNull), ben);
    }

    /** Küçük harfe çevirir, harflerin işaretlerini atar: "Çağrı IŞIK" → "cagri isik" */
    static String sadelestir(String metin) {
        if (metin == null) return "";
        return Normalizer.normalize(metin, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replace('ı', 'i');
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
