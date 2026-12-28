package com.ramazan.keepup.service;

import com.ramazan.keepup.config.SaticiBilgileri;
import com.ramazan.keepup.data_transfer.SikayetIstegi;
import com.ramazan.keepup.data_transfer.SikayetYaniti;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Üyelerin içerik ve kullanıcı şikayetleri ile yöneticinin bunları sonuçlandırması. */
@Service
@RequiredArgsConstructor
public class SikayetService {

    private static final int SAATLIK_SINIR = 20;
    private static final int LISTE_SINIRI = 200;

    private final SikayetRepository sikayetRepository;
    private final PostRepository postRepository;
    private final YorumRepository yorumRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final KullaniciRepository kullaniciRepository;
    private final PostService postService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final CanliKonumService canliKonumService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final EpostaService epostaService;
    private final SaticiBilgileri saticiBilgileri;

    private record Hedef(Kullanici sahip, String metin) {}

    @Transactional
    public void sikayetEt(SikayetIstegi istek, Kullanici ben) {
        String anahtar = "sikayet:" + ben.getId();
        denemeSinirlayici.kontrolEt(anahtar, SAATLIK_SINIR);
        Hedef hedef = hedefiBul(istek.tur(), istek.hedefId(), ben);
        if (hedef.sahip() == null) throw new HataliIstekException("Bu içerik şikayet edilemiyor.");
        if (Objects.equals(hedef.sahip().getId(), ben.getId())) throw new HataliIstekException("Kendi içeriğini şikayet edemezsin.");
        denemeSinirlayici.say(anahtar, Duration.ofHours(1));
        // Aynı şikayet hâlâ inceleniyorsa ikinci kez kaydedilmez
        if (sikayetRepository.existsBySikayetEdenIdAndTurAndHedefIdAndDurum(ben.getId(), istek.tur(), istek.hedefId(), SikayetDurumu.ACIK)) return;

        sikayetRepository.save(Sikayet.builder()
                .sikayetEden(kullaniciRepository.getReferenceById(ben.getId())).sikayetEdilen(hedef.sahip())
                .tur(istek.tur()).hedefId(istek.hedefId()).neden(istek.neden())
                .aciklama(istek.aciklama() == null || istek.aciklama().isBlank() ? null : istek.aciklama().trim())
                .icerikMetni(hedef.metin()).durum(SikayetDurumu.ACIK).olusturulmaZamani(LocalDateTime.now()).build());
        if (!saticiBilgileri.getEposta().isBlank()) {
            epostaService.gonder(saticiBilgileri.getEposta(), "KeepUp: yeni şikayet",
                    istek.tur().getGorunenAd() + " şikayet edildi. Neden: " + istek.neden().getGorunenAd()
                            + "\n\nİncelemek için yönetici hesabınla giriş yapıp Profil → Şikayetler sekmesini aç.");
        }
    }

    private Hedef hedefiBul(SikayetTuru tur, Long id, Kullanici ben) {
        Optional<Hedef> hedef = switch (tur) {
            case GONDERI -> Optional.of(postService.getPostById(id, ben)) // göremediği gönderiyi şikayet edemez
                    .map(p -> new Hedef(p.getKullanici(), birlestir(p.getBaslik(), p.getHikaye(), p.getAciklama())));
            case YORUM -> yorumRepository.findById(id)
                    .filter(y -> !postService.gorunenler(List.of(y.getPost()), ben).isEmpty()).map(y -> new Hedef(y.getKullanici(), y.getIcerik()));
            // Mesajı yalnızca o sohbetin üyeleri görebilir, o yüzden yalnızca onlar şikayet edebilir
            case MESAJ -> chatMesajiRepository.findById(id).filter(m -> m.getGrupEtkinligi().katilimciMi(ben))
                    .map(m -> new Hedef(m.getGonderen(), m.getIcerik()));
            case ETKINLIK -> grupEtkinligiRepository.findById(id)
                    .map(e -> new Hedef(e.getOrganizator(), birlestir(e.getBaslik(), e.getBulusmaNoktasi(), e.getUzunAciklama())));
            case KULLANICI -> kullaniciRepository.findById(id).filter(k -> k.getSilinmeZamani() == null && !k.isDogrulamaBekliyor())
                    .map(k -> new Hedef(k, birlestir(k.getAdSoyad(), k.getBio(), k.getKonum())));
        };
        return hedef.orElseThrow(() -> new KaynakBulunamadiException("Şikayet ettiğin içerik bulunamadı, silinmiş olabilir."));
    }

    private static String birlestir(String... parcalar) {
        return Stream.of(parcalar).filter(p -> p != null && !p.isBlank()).collect(Collectors.joining("\n"));
    }

    // ---- Yönetici ----

    @Transactional(readOnly = true)
    public List<SikayetYaniti> getSikayetler(SikayetDurumu durum) {
        return sikayetRepository.durumaGore(durum, Limit.of(LISTE_SINIRI)).stream().map(SikayetYaniti::of).toList();
    }

    /** Şikayet edilen içeriği siler ve o içerikle ilgili bütün açık şikayetleri kapatır. */
    @Transactional
    public void icerigiKaldir(Long sikayetId) {
        Sikayet s = bul(sikayetId);
        SikayetTuru tur = s.getTur();
        Long hedefId = s.getHedefId();
        switch (tur) {
            case GONDERI -> postRepository.findById(hedefId).ifPresent(postService::postKaldir);
            case YORUM -> yorumRepository.findById(hedefId).ifPresent(postService::yorumKaldir);
            case MESAJ -> chatMesajiRepository.deleteById(hedefId);
            case ETKINLIK -> grupEtkinligiRepository.findById(hedefId).ifPresent(grupEtkinligiService::etkinlikKaldir);
            case KULLANICI -> throw new HataliIstekException("Kullanıcı şikayetinde hesabı askıya alabilirsin.");
        }
        sikayetRepository.sonuclandir(tur, hedefId, SikayetDurumu.KALDIRILDI, LocalDateTime.now());
    }

    @Transactional
    public void kapat(Long sikayetId) {
        Sikayet s = bul(sikayetId);
        sikayetRepository.sonuclandir(s.getTur(), s.getHedefId(), SikayetDurumu.KAPATILDI, LocalDateTime.now());
    }

    /** Askıdaki hesap giriş yapamaz, içerikleri kimseye görünmez. Hiçbir şey silinmez, geri alınabilir. */
    @Transactional
    public void askiyaAl(Long kullaniciId) {
        Kullanici k = kullanici(kullaniciId);
        if ("ADMIN".equals(k.getRol())) throw new HataliIstekException("Yönetici hesabı askıya alınamaz.");
        if (k.getAskiyaAlinmaZamani() == null) k.setAskiyaAlinmaZamani(LocalDateTime.now());
        canliKonumService.kullaniciyiKaldir(kullaniciId);
        sikayetRepository.sonuclandir(SikayetTuru.KULLANICI, kullaniciId, SikayetDurumu.KALDIRILDI, LocalDateTime.now());
    }

    @Transactional
    public void askiyiKaldir(Long kullaniciId) {
        kullanici(kullaniciId).setAskiyaAlinmaZamani(null);
    }

    private Sikayet bul(Long id) {
        return sikayetRepository.findById(id).orElseThrow(() -> new KaynakBulunamadiException("Şikayet bulunamadı: " + id));
    }

    private Kullanici kullanici(Long id) {
        return kullaniciRepository.findById(id).orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı: " + id));
    }
}
