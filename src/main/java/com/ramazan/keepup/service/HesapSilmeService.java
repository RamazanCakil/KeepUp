package com.ramazan.keepup.service;

import org.springframework.transaction.annotation.Transactional;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Stream;

/**
 * "Hesabımı sil": üyenin bütün verilerini kalıcı olarak siler.
 * Ödenmiş ya da sonucu beklenen Premium siparişi varsa sipariş yasal olarak saklanır; bu durumda users satırı
 * silinmez, içindeki kişisel bilgiler boşaltılır.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HesapSilmeService {

    private final KullaniciRepository kullaniciRepository;
    private final PostRepository postRepository;
    private final YorumRepository yorumRepository;
    private final PostBegeniRepository postBegeniRepository;
    private final TakipRepository takipRepository;
    private final AktiviteRepository aktiviteRepository;
    private final RotaRepository rotaRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final PremiumOdemeRepository premiumOdemeRepository;
    private final EngellemeRepository engellemeRepository;
    private final SikayetRepository sikayetRepository;
    private final BildirimRepository bildirimRepository;
    private final TelefonCihaziRepository telefonCihaziRepository;
    private final AcilDurumRepository acilDurumRepository;
    private final AcilDurumGorenRepository acilDurumGorenRepository;
    private final AcilNoktaRepository acilNoktaRepository;
    private final AcilNoktaGizleyenRepository acilNoktaGizleyenRepository;
    private final AcilKisiRepository acilKisiRepository;
    private final KonumPaylasimiRepository konumPaylasimiRepository;
    private final BildirimService bildirimService;
    private final DosyaDepolamaService dosyaDepolamaService;
    private final CanliKonumService canliKonumService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final PasswordEncoder sifreKodlayici;
    private final TransactionTemplate islem;

    public void sil(Long id, String sifre) {
        String anahtar = "hesap-sil:" + id;
        denemeSinirlayici.kontrolEt(anahtar, 5);
        String kayitliSifre = kullaniciRepository.findById(id).map(Kullanici::getSifre).orElse(null);
        if (kayitliSifre == null || !sifreKodlayici.matches(sifre, kayitliSifre)) {
            denemeSinirlayici.say(anahtar, Duration.ofMinutes(15));
            throw new HataliIstekException("Şifre hatalı.");
        }
        islem.executeWithoutResult(durum -> kayitlariSil(id));
        // Dosyalar ancak veritabanı işlemi başarılı olunca silinir
        canliKonumService.kullaniciyiKaldir(id);
        dosyaDepolamaService.kullanicininTumDosyalariniSil(id);
        log.info("Hesap silindi, kullanıcı no {}", id);
    }

    /**
     * E-postası onaylanmamış hesabı siler; onaylanmışsa dokunmaz ve false döner.
     * Giriş yapılamadığı için bu hesabın başka hiçbir kaydı yoktur.
     */
    @Transactional
    public boolean dogrulanmamisiSil(Long id) {
        Kullanici k = kullaniciRepository.kilitleyerekBul(id).orElse(null);
        if (k == null) return true;
        if (!k.isDogrulamaBekliyor()) return false;
        kullaniciRepository.delete(k);
        kullaniciRepository.flush(); // aynı adresle yeni kayıt hemen ardından eklenebilsin
        return true;
    }

    /** Sıra önemlidir: bir kayda bağlı olanlar ondan önce silinir. */
    private void kayitlariSil(Long id) {
        Kullanici ben = kullaniciRepository.kilitleyerekBul(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı"));
        List<Long> etkinliklerim = silinecekEtkinlikler(id);
        Set<String> adlarim = katilimciKayitlariniCikar(ben);

        // Sohbetler: yazdıkları, "... gruba katıldı" bildirimleri ve düzenlediği etkinliklerin bütün mesajları
        chatMesajiRepository.gonderenleSil(id);
        chatMesajiRepository.sistemMesajlariniSil(adlarim.stream()
                .flatMap(ad -> Stream.of(GrupEtkinligiService.katildiMetni(ad), GrupEtkinligiService.ayrildiMetni(ad), GrupEtkinligiService.devredildiMetni(ad))).toList());
        if (!etkinliklerim.isEmpty()) chatMesajiRepository.etkinliklerleSil(etkinliklerim);

        // Başkalarının bu etkinliklerdeki aktiviteleri kendi geçmişlerinde kalır, yalnızca bağlantısı kopar
        aktiviteRepository.kullaniciylaSil(id);
        if (!etkinliklerim.isEmpty()) aktiviteRepository.etkinlikBaginiKopar(etkinliklerim);
        aktiviteRepository.rotaBaginiKopar(id);
        grupEtkinligiRepository.deleteAllById(etkinliklerim);
        rotaRepository.kullaniciylaSil(id);

        postRepository.begeniSayilariniDusur(id);
        postBegeniRepository.kullaniciylaSil(id);
        yorumRepository.kullaniciylaSil(id);
        postRepository.deleteAll(postRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc(id));
        takipRepository.kullaniciylaSil(id);
        engellemeRepository.kullaniciylaSil(id);
        sikayetRepository.kullaniciylaSil(id);
        bildirimRepository.kullaniciylaSil(id);
        telefonCihaziRepository.kullaniciylaSil(id);
        acilDurumGorenRepository.kullaniciylaSil(id);
        acilDurumRepository.kullaniciylaSil(id);
        acilNoktaGizleyenRepository.kullaniciylaSil(id);
        acilNoktaRepository.kullaniciylaSil(id);
        acilKisiRepository.kullaniciylaSil(id);
        konumPaylasimiRepository.kullaniciylaSil(id);

        premiumOdemeRepository.deleteByKullaniciIdAndDurum(id, OdemeDurumu.BASARISIZ);
        Kullanici kalan = kullaniciRepository.findById(id).orElseThrow();
        if (premiumOdemeRepository.existsByKullaniciId(id)) kisiselBilgileriBosalt(kalan);
        else kullaniciRepository.delete(kalan);
    }

    /** Düzenlediği etkinlikler onun rotasını gösterdiği için hesapla birlikte silinir. */
    private List<Long> silinecekEtkinlikler(Long id) {
        List<GrupEtkinligi> etkinlikler = grupEtkinligiRepository.findByOrganizatorIdOrRotaKullaniciId(id, id);
        // Süren bir etkinlik silinseydi diğer katılımcılar aktivitelerini kaydedemezdi
        if (etkinlikler.stream().anyMatch(e -> e.getDurum() == EtkinlikDurumu.ACTIVE
                && e.getKatilimcilar().stream().anyMatch(k -> !id.equals(k.getKullaniciId())))) {
            throw new HataliIstekException("Düzenlediğin bir etkinlik şu an sürüyor. Bitince hesabını silebilirsin (en geç "
                    + GrupEtkinligiService.OTOMATIK_TAMAMLAMA_SAATI + " saat içinde).");
        }
        etkinlikler.forEach(e -> bildirimService.kaldirilacak(e, id));
        return etkinlikler.stream().map(GrupEtkinligi::getId).toList();
    }

    /** Başkalarının etkinlik ve gönderilerindeki katılımcı listelerinden çıkarır; o listelerdeki eski adlarını da döndürür. */
    private Set<String> katilimciKayitlariniCikar(Kullanici ben) {
        Set<String> adlar = new HashSet<>(Set.of(ben.getAdSoyad()));
        List<List<AktiviteKatilimcisi>> listeler = new ArrayList<>();
        grupEtkinligiRepository.findByKatilimciKullaniciId(ben.getId()).forEach(e -> listeler.add(e.getKatilimcilar()));
        postRepository.findByKatilimciKullaniciId(ben.getId()).forEach(p -> listeler.add(p.getKatilimcilar()));
        for (List<AktiviteKatilimcisi> liste : listeler) {
            liste.removeIf(k -> {
                if (!Objects.equals(k.getKullaniciId(), ben.getId())) return false;
                if (k.getAdSoyad() != null) adlar.add(k.getAdSoyad());
                return true;
            });
        }
        return adlar;
    }

    private static void kisiselBilgileriBosalt(Kullanici k) {
        k.setKullaniciAdi("#silinen-" + k.getId()); // # kayıtta kullanılamaz, başka bir üyeyle çakışmaz
        k.setAdSoyad("Silinen Kullanıcı");
        k.setEmail(null);
        k.setSifre(null);
        k.setAvatarUrl(null);
        k.setBio(null);
        k.setKonum(null);
        k.setRol("USER");
        k.setAydinlatmaZamani(null);
        k.setKosullarKabulZamani(null);
        k.setKosullarSurumu(null);
        k.setYasBeyanZamani(null);
        k.setTotpAnahtari(null);
        k.setTotpSonAdim(null);
        k.setPremiumBitis(null);
        k.setProfilTemasi(null);
        for (ProfilBolumu bolum : ProfilBolumu.values()) k.gorunurlukSec(bolum, null);
        k.setSilinmeZamani(LocalDateTime.now());
    }
}
