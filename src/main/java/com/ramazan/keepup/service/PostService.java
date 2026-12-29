package com.ramazan.keepup.service;

import com.ramazan.keepup.repository.TakipRepository;
import com.ramazan.keepup.data_transfer.ListeFiltresi;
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
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Akış gönderileri: Tamamlanan aktivitelerin fotoğraf + rota ile paylaşılmış hali.
 * Kimin göreceğini gönderi sahibi seçer (Gorunurluk): herkes, takipçileri ya da yalnızca kendisi.
 * Beğeni ve yorum için giriş gerekir. Rotanın başı ve sonu yalnızca gönderi sahibine gösterilir.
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
    private final TakipRepository takipRepository;
    private final KonumGizliligi konumGizliligi;
    private final IlService ilService;

    /** Akış: herkese açık gönderiler ve takip edilenlerin takipçilerine açtıkları, en yeni üstte; arada engel olanlarınki çıkarılır. */
    public List<Post> getAkis(ListeFiltresi filtre, Kullanici bakan) {
        AktiviteTuru aktiviteTuru = filtre.tur();
        List<Post> postlar = aktiviteTuru == null
                ? postRepository.findByGorunurlukInOrderByOlusturulmaZamaniDesc(AKISTAKILER)
                : postRepository.findByGorunurlukInAndAktiviteTuruOrderByOlusturulmaZamaniDesc(AKISTAKILER, aktiviteTuru);
        return suz(postlar, filtre, bakan);
    }

    /**
     * Akışın sıradaki en fazla `adet` gönderisi. Az gönderi gelmesi listenin bittiğini gösterir.
     * @param once yalnızca bu numaralı gönderiden eskiler; null ise en baştan
     */
    public List<Post> getAkisParcasi(ListeFiltresi filtre, Kullanici bakan, Long once, int adet) {
        List<AktiviteTuru> turler = filtre.tur() == null ? List.of(AktiviteTuru.values()) : List.of(filtre.tur());
        LocalDateTime zaman = LocalDateTime.of(9999, 1, 1, 0, 0);
        long id = Long.MAX_VALUE;
        if (once != null) {
            Optional<Post> son = postRepository.findById(once);
            id = once;
            if (son.isEmpty()) { // bu arada silinmiş: ondan önce paylaşılanı da kapsayacak yerden sür
                son = postRepository.findFirstByIdLessThanOrderByIdDesc(once);
                if (son.isEmpty()) return List.of();
                id = son.get().getId() + 1;
            }
            zaman = son.get().getOlusturulmaZamani();
        }
        List<Post> sonuc = new ArrayList<>();
        // Filtreye ve gizliliğe takılanlar düşünce sayı eksik kalırsa devamı okunur; her turda daha büyük parça
        for (int parca = adet; ; parca = Math.min(parca * 2, 200)) {
            List<Post> okunan = postRepository.akisParcasi(AKISTAKILER, turler, zaman, id, Limit.of(parca));
            sonuc.addAll(suz(okunan, filtre, bakan));
            if (sonuc.size() >= adet) return sonuc.subList(0, adet);
            if (okunan.size() < parca) return sonuc;
            zaman = okunan.getLast().getOlusturulmaZamani();
            id = okunan.getLast().getId();
        }
    }

    /** Bakan kişinin göremeyeceklerini ve filtreye uymayanları çıkarır. */
    private List<Post> suz(List<Post> postlar, ListeFiltresi filtre, Kullanici bakan) {
        if (filtre.arkadaslar()) {
            Set<Long> arkadaslar = arkadasIdleri(bakan);
            postlar = postlar.stream().filter(p -> p.getKullanici() != null && arkadaslar.contains(p.getKullanici().getId())).toList();
        }
        postlar = gorunenler(postlar, bakan);
        return filtre.il() == null ? postlar : postlar.stream().filter(p -> ilService.ildeMi(p.getRotaKoordinatlariJson(), filtre.il())).toList();
    }

    /** "Arkadaşlarım" filtresi: uygulamada ayrı bir arkadaşlık yok, takip ettiğim kişiler sayılır. */
    private Set<Long> arkadasIdleri(Kullanici bakan) {
        return bakan == null ? Set.of() : new HashSet<>(takipRepository.findTakipEdilenKullaniciIdleri(bakan.getId()));
    }

    private static final List<Gorunurluk> AKISTAKILER = List.of(Gorunurluk.PUBLIC, Gorunurluk.FOLLOWERS);

    /** Birinin profilindeki gönderiler; bakan kişinin göremeyecekleri çıkarılır. */
    public List<Post> getKullaniciPostlari(Long kullaniciId, Kullanici bakan) {
        return gorunenler(postRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc(kullaniciId), bakan);
    }

    /** Listeden, bakan kişinin görmemesi gereken gönderileri çıkarır (engel, askıya alma, görünürlük seçimi). */
    public List<Post> gorunenler(List<Post> postlar, Kullanici bakan) {
        if (postlar.isEmpty()) return postlar;
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        Set<Long> takipEttiklerim = arkadasIdleri(bakan);
        return postlar.stream().filter(p -> gorebilirMi(p, bakan, gizliler, takipEttiklerim)).toList();
    }

    private static boolean gorebilirMi(Post p, Kullanici bakan, Set<Long> gizliler, Set<Long> takipEttiklerim) {
        Long sahipId = p.getKullanici() != null ? p.getKullanici().getId() : null;
        if (sahipId != null && gizliler.contains(sahipId)) return false;
        if (sahibiMi(p, bakan)) return true;
        return switch (p.getGorunurluk()) {
            case PUBLIC -> true;
            case FOLLOWERS -> sahipId != null && takipEttiklerim.contains(sahipId);
            case PRIVATE -> false;
        };
    }

    private static boolean sahibiMi(Post p, Kullanici bakan) {
        return bakan != null && p.getKullanici() != null && Objects.equals(p.getKullanici().getId(), bakan.getId());
    }

    /** Bakan kişinin görmemesi gereken gönderi yokmuş gibi davranılır. */
    public Post getPostById(Long id, Kullanici bakan) {
        return postRepository.findById(id).filter(p -> !gorunenler(List.of(p), bakan).isEmpty())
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
                .gorunurluk(istek.getGorunurluk() != null ? istek.getGorunurluk() : Gorunurluk.PUBLIC)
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

    /** Paylaşılmış gönderiyi kimlerin göreceğini sonradan değiştirir. */
    @Transactional
    public void gorunurlukDegistir(Long postId, Gorunurluk gorunurluk, Kullanici kullanici) {
        Post post = getPostById(postId, kullanici);
        if (!sahibiMi(post, kullanici)) throw new ErisimEngellendiException("Bu gönderiyi değiştirme yetkiniz yok.");
        post.setGorunurluk(gorunurluk);
    }

    /** Gönderiyi yalnızca sahibi silebilir. */
    @Transactional
    public void postSil(Long postId, Kullanici kullanici) {
        Post post = getPostById(postId, kullanici);
        if (!sahibiMi(post, kullanici)) {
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
        return postlar.stream().map(p -> yanitaDonustur(p, bakan, begenilenIdler, gizliler)).toList();
    }

    /** Gönderiyi bakan kişinin görebileceği bilgilerle hazırlar. Sayfalar ve mobil uygulama gönderiyi yalnızca bu yolla alır. */
    private PostYaniti yanitaDonustur(Post p, Kullanici bakan, Set<Long> begenilenIdler, Set<Long> gizliler) {
        boolean sahibiMi = sahibiMi(p, bakan);
        List<AktiviteKatilimcisi> katilimcilar = p.getKatilimcilar() != null ? new ArrayList<>(p.getKatilimcilar()) : new ArrayList<>();
        return PostYaniti.builder()
                .id(p.getId())
                .kullanici(p.getKullanici())
                .kullaniciId(p.getKullanici() != null ? p.getKullanici().getId() : null)
                .kullaniciAdSoyad(p.getKullaniciAdSoyad())
                .kullaniciEtiket(p.getKullaniciEtiket())
                .kullaniciAvatarUrl(p.getKullaniciAvatarUrl())
                .kullaniciPremiumMu(p.getKullanici() != null && p.getKullanici().isPremiumMu())
                .aktiviteTuru(p.getAktiviteTuru())
                .baslik(p.getBaslik())
                .konum(sahibiMi ? p.getKonum() : null) // buluşma yeri ya da rotanın başlangıç adresi olabilir
                .aciklama(p.getAciklama())
                .hikaye(p.getHikaye())
                .gorselUrl(p.getGorselUrl())
                .galeriGorselleri(p.getGaleriGorselleri() != null ? new ArrayList<>(p.getGaleriGorselleri()) : new ArrayList<>())
                .katilimcilar(bakan != null ? katilimcilar : List.of()) // adları yalnızca üyeler görür
                .katilimciSayisi(katilimcilar.size())
                .rotaKoordinatlariJson(sahibiMi ? p.getRotaKoordinatlariJson() : konumGizliligi.kirp(p.getRotaKoordinatlariJson()))
                .uclariGizli(!sahibiMi)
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
