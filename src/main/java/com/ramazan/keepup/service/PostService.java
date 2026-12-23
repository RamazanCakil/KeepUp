package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.PostOlusturmaIstegi;
import com.ramazan.keepup.data_transfer.PostYaniti;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.YorumRepository;
import com.ramazan.keepup.repository.PostBegeniRepository;
import com.ramazan.keepup.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Akış gönderileri: Tamamlanan aktivitelerin fotoğraf + rota ile paylaşılmış hali.
 * Herkese açık (PUBLIC) gönderileri herkes görebilir; beğeni ve yorum için giriş gerekir.
 */
@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final YorumRepository yorumRepository;
    private final PostBegeniRepository postBegeniRepository;
    private final AktiviteRepository aktiviteRepository;
    private final DosyaDepolamaService dosyaDepolamaService;
    private final EngellemeService engellemeService;

    /** Akış; bakan kişiyle arasında engel olanların gönderileri çıkarılır. */
    public List<Post> getTureGorePostlar(AktiviteTuru aktiviteTuru, Kullanici bakan) {
        List<Post> postlar = aktiviteTuru == null
                ? postRepository.findByGorunurlukOrderByOlusturulmaZamaniDesc(Gorunurluk.PUBLIC)
                : postRepository.findByGorunurlukAndAktiviteTuruOrderByOlusturulmaZamaniDesc(Gorunurluk.PUBLIC, aktiviteTuru);
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        return postlar.stream().filter(p -> p.getKullanici() == null || !gizliler.contains(p.getKullanici().getId())).toList();
    }

    public List<Post> getKullaniciPostlari(Long kullaniciId) {
        return postRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc(kullaniciId);
    }

    /** Bakan kişiyle gönderi sahibi arasında engel varsa gönderi yokmuş gibi davranılır. */
    public Post getPostById(Long id, Kullanici bakan) {
        return postRepository.findById(id).filter(p -> !engellemeService.gizliMi(p.getKullanici(), bakan))
                .orElseThrow(() -> new KaynakBulunamadiException("Gönderi bulunamadı: " + id));
    }

    /** Bakan kişiye gösterilecek yorumlar (aralarında engel olanlarınki çıkarılır). */
    public List<Yorum> getYorumlar(Post post, Kullanici bakan) {
        return gorunenYorumlar(post, engellemeService.gizliIdler(bakan));
    }

    private static List<Yorum> gorunenYorumlar(Post post, Set<Long> gizliler) {
        if (post.getYorumlar() == null) return List.of();
        return post.getYorumlar().stream().filter(y -> !gizliler.contains(y.getKullaniciId())).toList();
    }

    /** Akış sayfasındaki yorum sayıları: gönderi id → sayı */
    public Map<Long, Integer> getYorumSayilari(List<Post> postlar, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        Map<Long, Integer> sayilar = new HashMap<>();
        for (Post p : postlar) sayilar.put(p.getId(), gorunenYorumlar(p, gizliler).size());
        return sayilar;
    }

    /** Giriş yapan kullanıcının beğendiği gönderi id'leri (kalp ikonunu doldurmak için). */
    public Set<Long> begenilenPostIdleri(Kullanici kullanici) {
        if (kullanici == null) return Collections.emptySet();
        return new HashSet<>(postBegeniRepository.findBegenilenPostIdleri(kullanici.getId()));
    }

    @Transactional
    public Post postOlustur(PostOlusturmaIstegi istek, Kullanici yazar) {
        if (istek.getBaslik() == null || istek.getBaslik().isBlank()) {
            throw new HataliIstekException("Gönderi başlığı boş olamaz.");
        }
        List<String> gorseller = new ArrayList<>();
        if (istek.getGaleriGorselleri() != null) {
            istek.getGaleriGorselleri().stream().filter(s -> s != null && !s.isBlank()).forEach(gorseller::add);
        }
        String kapak = (istek.getGorselUrl() != null && !istek.getGorselUrl().isBlank())
                ? istek.getGorselUrl()
                : (gorseller.isEmpty() ? null : gorseller.get(0));
        if (kapak != null && !gorseller.contains(kapak)) gorseller.add(0, kapak);

        Post post = Post.builder()
                .kullanici(yazar)
                .gorunurluk(Gorunurluk.PUBLIC)
                .kullaniciAdSoyad(yazar.getAdSoyad())
                .kullaniciEtiket("@" + yazar.getKullaniciAdi())
                .kullaniciAvatarUrl(yazar.getAvatarUrl())
                .aktiviteTuru(istek.getAktiviteTuru() != null ? istek.getAktiviteTuru() : AktiviteTuru.RUNNING)
                .baslik(istek.getBaslik().trim())
                .konum(istek.getKonum())
                .aciklama(istek.getAciklama())
                .hikaye(istek.getHikaye())
                .gorselUrl(kapak)
                .galeriGorselleri(gorseller)
                .katilimcilar(istek.getKatilimcilar() != null ? new ArrayList<>(istek.getKatilimcilar()) : new ArrayList<>())
                .rotaKoordinatlariJson(istek.getRotaKoordinatlariJson())
                .mesafeKm(istek.getMesafeKm())
                .sureDakika(istek.getSureDakika())
                .yukseklikKazanci(istek.getYukseklikKazanci())
                .tempo(istek.getTempo())
                .adimSayisi(istek.getAdimSayisi())
                .ortHiz(istek.getOrtHiz())
                .maksHiz(istek.getMaksHiz())
                .kalori(istek.getKalori())
                .olusturulmaZamani(LocalDateTime.now())
                .begeniSayisi(0)
                .benBegendim(false)
                .kaydedilmeSayisi(0)
                .benKaydettim(false)
                .build();

        return postRepository.save(post);
    }

    /** Kullanıcı bazlı beğen / beğeniyi geri al. */
    @Transactional
    public Map<String, Object> begeniDegistir(Long postId, Kullanici kullanici) {
        Post post = getPostById(postId, kullanici);
        Optional<PostBegeni> varolan = postBegeniRepository.findByKullaniciIdAndPostId(kullanici.getId(), postId);
        boolean begenildi;
        if (varolan.isPresent()) {
            postBegeniRepository.delete(varolan.get());
            begenildi = false;
        } else {
            postBegeniRepository.save(PostBegeni.builder().kullanici(kullanici).post(post).build());
            begenildi = true;
        }
        postBegeniRepository.flush();
        int sayi = (int) postBegeniRepository.countByPostId(postId);
        post.setBegeniSayisi(sayi);
        postRepository.save(post);
        return Map.of("begeniSayisi", sayi, "benBegendim", begenildi);
    }

    @Transactional
    public Yorum yorumEkle(Long postId, String icerik, Kullanici kullanici) {
        Post post = getPostById(postId, kullanici);
        String metin = icerik == null ? "" : icerik.trim();
        if (metin.isEmpty()) throw new HataliIstekException("Yorum boş olamaz.");
        if (metin.length() > 1000) throw new HataliIstekException("Yorum en fazla 1000 karakter olabilir.");

        Yorum yorum = Yorum.builder()
                .kullanici(kullanici)
                .kullaniciAdSoyad(kullanici.getAdSoyad())
                .kullaniciAvatarUrl(kullanici.getAvatarUrl())
                .icerik(metin)
                .olusturulmaZamani(LocalDateTime.now())
                .post(post)
                .build();
        return yorumRepository.save(yorum);
    }

    /** Yorumu yalnızca yazan kişi veya gönderi sahibi silebilir. */
    @Transactional
    public void yorumSil(Long yorumId, Kullanici kullanici) {
        Yorum yorum = yorumRepository.findById(yorumId)
                .orElseThrow(() -> new KaynakBulunamadiException("Yorum bulunamadı: " + yorumId));
        boolean yazarMi = Objects.equals(yorum.getKullaniciId(), kullanici.getId());
        boolean postSahibiMi = yorum.getPost() != null && yorum.getPost().getKullanici() != null
                && Objects.equals(yorum.getPost().getKullanici().getId(), kullanici.getId());
        if (!yazarMi && !postSahibiMi) {
            throw new ErisimEngellendiException("Bu yorumu silme yetkiniz yok.");
        }
        yorumKaldir(yorum);
    }

    @Transactional
    public void yorumKaldir(Yorum yorum) {
        Post post = yorum.getPost();
        if (post != null) post.getYorumlar().remove(yorum);
        yorumRepository.delete(yorum);
    }

    /** Gönderiyi yalnızca sahibi silebilir. */
    @Transactional
    public void postSil(Long postId, Kullanici kullanici) {
        Post post = getPostById(postId, kullanici);
        if (post.getKullanici() == null || !Objects.equals(post.getKullanici().getId(), kullanici.getId())) {
            throw new ErisimEngellendiException("Bu gönderiyi silme yetkiniz yok.");
        }
        postKaldir(post);
    }

    /** Gönderiyi beğenileri, yorumları ve fotoğraf dosyalarıyla siler; aktivite sahibinin geçmişinde kalır. */
    @Transactional
    public void postKaldir(Post post) {
        aktiviteRepository.findByPostId(post.getId()).ifPresent(a -> {
            a.setPost(null);
            a.setPostOlarakPaylasildi(false);
            aktiviteRepository.save(a);
        });
        postBegeniRepository.deleteByPostId(post.getId());
        List<String> fotograflar = post.getGaleriGorselleri() != null ? new ArrayList<>(post.getGaleriGorselleri()) : List.of();
        postRepository.delete(post);
        dosyaDepolamaService.kendiDosyalariniSil(fotograflar, post.getKullanici().getId());
    }

    public List<PostYaniti> yanitlaraDonustur(List<Post> postlar, Kullanici bakan) {
        Set<Long> begenilenIdler = begenilenPostIdleri(bakan), gizliler = engellemeService.gizliIdler(bakan);
        return postlar.stream().map(p -> yanitaDonustur(p, begenilenIdler, gizliler)).toList();
    }

    private static PostYaniti yanitaDonustur(Post p, Set<Long> begenilenIdler, Set<Long> gizliler) {
        return PostYaniti.builder()
                .id(p.getId())
                .kullaniciId(p.getKullanici() != null ? p.getKullanici().getId() : null)
                .kullaniciAdSoyad(p.getKullaniciAdSoyad())
                .kullaniciEtiket(p.getKullaniciEtiket())
                .kullaniciAvatarUrl(p.getKullaniciAvatarUrl())
                .kullaniciPremiumMu(p.getKullanici() != null && p.getKullanici().isPremiumMu())
                .aktiviteTuru(p.getAktiviteTuru())
                .baslik(p.getBaslik())
                .konum(p.getKonum())
                .aciklama(p.getAciklama())
                .hikaye(p.getHikaye())
                .gorselUrl(p.getGorselUrl())
                .galeriGorselleri(p.getGaleriGorselleri() != null ? new ArrayList<>(p.getGaleriGorselleri()) : new ArrayList<>())
                .katilimcilar(p.getKatilimcilar() != null ? new ArrayList<>(p.getKatilimcilar()) : new ArrayList<>())
                .rotaKoordinatlariJson(p.getRotaKoordinatlariJson())
                .mesafeKm(p.getMesafeKm())
                .sureDakika(p.getSureDakika())
                .yukseklikKazanci(p.getYukseklikKazanci())
                .tempo(p.getTempo())
                .adimSayisi(p.getAdimSayisi())
                .ortHiz(p.getOrtHiz())
                .maksHiz(p.getMaksHiz())
                .kalori(p.getKalori())
                .begeniSayisi(p.getBegeniSayisi())
                .benBegendim(begenilenIdler != null && begenilenIdler.contains(p.getId()))
                .kaydedilmeSayisi(0)
                .benKaydettim(false)
                .yorumSayisi(gorunenYorumlar(p, gizliler).size())
                .gorunurluk(p.getGorunurluk())
                .olusturulmaZamani(p.getOlusturulmaZamani())
                .build();
    }
}
