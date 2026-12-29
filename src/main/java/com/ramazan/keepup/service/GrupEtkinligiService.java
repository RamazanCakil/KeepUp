package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.EtkinlikYaniti;
import com.ramazan.keepup.data_transfer.EtkinlikOlusturmaIstegi;
import com.ramazan.keepup.data_transfer.ListeFiltresi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.AcilDurumRepository;
import com.ramazan.keepup.repository.AcilNoktaRepository;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.repository.ChatMesajiRepository;
import com.ramazan.keepup.repository.GrupEtkinligiRepository;
import com.ramazan.keepup.repository.KonumPaylasimiRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import com.ramazan.keepup.repository.RotaRepository;
import com.ramazan.keepup.repository.TakipRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Paylaşılan rotalar (grup etkinlikleri): oluşturma, katılma, ayrılma ve durum yönetimi.
 */
@Service
@RequiredArgsConstructor
public class GrupEtkinligiService {

    /** Başladıktan bu kadar saat sonra etkinlik otomatik olarak tamamlanmış sayılır. */
    public static final int OTOMATIK_TAMAMLAMA_SAATI = 12;
    /** Paylaşırken seçilebilen kişi sayıları (organizatör dahil); seçilmezse şart yok. */
    public static final int EN_AZ_KISI_SARTI = 3, EN_COK_KISI_SARTI = 6;
    /** Başlangıç saatinden bu kadar sonra da kişi sayısı tamamlanmadıysa etkinlik kendiliğinden iptal olur. */
    public static final int KISI_BEKLEME_SAATI = 2;
    private static final DateTimeFormatter TARIH = DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("tr"));

    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final RotaService rotaService;
    private final ChatService chatService;
    private final AktiviteRepository aktiviteRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final KullaniciRepository kullaniciRepository;
    private final EngellemeService engellemeService;
    private final ProfilGorunurlukService profilGorunurlukService;
    private final CanliKonumService canliKonumService;
    private final SimpMessagingTemplate mesajSablonu;
    private final BildirimService bildirimService;
    private final EntityManager entityManager;
    private final AcilDurumRepository acilDurumRepository;
    private final AcilNoktaRepository acilNoktaRepository;
    private final KonumPaylasimiRepository konumPaylasimiRepository;
    private final TakipRepository takipRepository;
    private final IlService ilService;
    private final RotaRepository rotaRepository;

    /**
     * Rotalar sayfası: yalnızca vakti gelmemiş etkinlikler, tarihi en yakın olan önce. Başlayan, saati geçen, tamamlanan ve
     * iptal edilenler listelenmez; katılanlar onlara sohbetinden ve profilinden ulaşır.
     */
    public List<GrupEtkinligi> getTumEtkinlikler(ListeFiltresi filtre, Kullanici bakan) {
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        // Arkadaş: takip ettiğim kişi. Yalnızca organizatöre bakılır, katılanlar kişi sayısı tamamlanana kadar gizlidir
        Set<Long> arkadaslar = filtre.arkadaslar() && bakan != null
                ? new HashSet<>(takipRepository.findTakipEdilenKullaniciIdleri(bakan.getId())) : Set.of();
        LocalDateTime simdi = LocalDateTime.now();
        List<GrupEtkinligi> liste = grupEtkinligiRepository.findAllByOrderByEtkinlikTarihiAscEtkinlikSaatiAsc().stream()
                .filter(e -> vaktiGelmediMi(e, simdi))
                .filter(e -> e.getRota().getSilinmeZamani() == null || !rotaSahibininMi(e)) // sahibi rotayı sildi; organizatörlüğü devredilen kalır
                .filter(e -> filtre.tur() == null || e.getAktiviteTuru() == filtre.tur())
                .filter(e -> filtre.kisi() == null || filtre.kisi().equals(e.getKisiSarti() == null ? ListeFiltresi.KISI_YOK : e.getKisiSarti().toString()))
                .filter(e -> !filtre.arkadaslar() || e.getOrganizator() != null && arkadaslar.contains(e.getOrganizator().getId()))
                .filter(e -> gorunurMu(e, bakan, gizliler))
                .filter(e -> filtre.il() == null || ilService.ildeMi(e.getRota().getRotaKoordinatlariJson(), filtre.il()))
                .toList();
        if (!ListeFiltresi.YENI.equals(filtre.sirala())) return liste;
        return liste.stream().sorted(Comparator.comparing(GrupEtkinligi::getOlusturulmaZamani, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    /** Durum, zamanlayıcı çalışana kadar eski kalabildiği için saate de bakılır. */
    private static boolean vaktiGelmediMi(GrupEtkinligi e, LocalDateTime simdi) {
        return e.getDurum() == EtkinlikDurumu.PLANNED && (e.getBaslangicZamani() == null || e.getBaslangicZamani().isAfter(simdi));
    }

    public List<GrupEtkinligi> getKullaniciEtkinlikleri(Kullanici kullanici) {
        if (kullanici == null) return List.of();
        return grupEtkinligiRepository.findByKatilimciKullaniciId(kullanici.getId());
    }

    /**
     * Birinin profilindeki etkinlikler; bakan kişiyle arasında engel olanların düzenledikleri çıkarılır.
     * Kimin nereye katılacağını yalnızca üyeler görür: giriş yapmayana liste boş döner.
     * Kişi sayısı tamamlanmamış gruba katıldığı, profilinden de anlaşılmaz.
     * Planlanan ve tamamlanan etkinliklerini kimlerin göreceğini profil sahibi ayrı ayrı seçer.
     */
    public List<GrupEtkinligi> getKullaniciEtkinlikleri(Kullanici kullanici, Kullanici bakan) {
        if (bakan == null) return List.of();
        Set<Long> gizliler = engellemeService.gizliIdler(bakan);
        boolean kendisi = ProfilGorunurlukService.kendisiMi(kullanici, bakan);
        Set<ProfilBolumu> acik = profilGorunurlukService.acikBolumler(kullanici, bakan);
        return getKullaniciEtkinlikleri(kullanici).stream().filter(e -> acik.contains(ProfilBolumu.etkinlikIcin(e.getDurum())))
                .filter(e -> gorunurMu(e, bakan, gizliler))
                .filter(e -> kendisi || !e.kisiBekleniyorMu() || e.organizatorMu(kullanici)).toList();
    }

    /** Düzenleyenle arasında engel olan kişi etkinliği göremez; başlamış etkinliğin katılımcısıysa görmeye devam eder. */
    private static boolean gorunurMu(GrupEtkinligi etkinlik, Kullanici bakan, Set<Long> gizliler) {
        return etkinlik.getOrganizator() == null || !gizliler.contains(etkinlik.getOrganizator().getId()) || etkinlik.katilimciMi(bakan);
    }

    public GrupEtkinligi getGorunurEtkinlik(Long id, Kullanici bakan) {
        GrupEtkinligi etkinlik = getEtkinlikById(id);
        if (!gorunurMu(etkinlik, bakan, engellemeService.gizliIdler(bakan))) {
            throw new KaynakBulunamadiException("Paylaşılan rota bulunamadı: " + id);
        }
        return etkinlik;
    }

    public List<EtkinlikYaniti> yanitlaraDonustur(List<GrupEtkinligi> etkinlikler, Kullanici bakan) {
        return etkinlikler.stream().map(e -> yanitaDonustur(e, bakan)).toList();
    }

    /** Etkinliği, bakan kişinin görebileceği bilgilerle hazırlar. Etkinlik dışarıya yalnızca bu yolla verilir. */
    public EtkinlikYaniti yanitaDonustur(GrupEtkinligi e, Kullanici bakan) {
        boolean uye = bakan != null, organizatorMu = e.organizatorMu(bakan), katilimciMi = e.katilimciMi(bakan);
        boolean gruptaMi = katilimciMi || organizatorMu;
        Rota r = e.getRota();
        return EtkinlikYaniti.builder()
                .id(e.getId())
                .rota(EtkinlikYaniti.RotaOzeti.builder()
                        .id(r.getId())
                        .baslik(gruptaMi ? r.getBaslik() : e.getBaslik())
                        .aciklama(gruptaMi ? r.getAciklama() : null)
                        .aktiviteTuru(r.getAktiviteTuru())
                        .mesafeKm(r.getMesafeKm())
                        .tahminiDakika(r.getTahminiDakika())
                        .yukseklikKazanci(r.getYukseklikKazanci())
                        .zorluk(r.getZorluk())
                        .baslangicKonumAdi(uye ? r.getBaslangicKonumAdi() : null)
                        .bitisKonumAdi(uye ? r.getBitisKonumAdi() : null)
                        .rotaKoordinatlariJson(r.getRotaKoordinatlariJson())
                        .build())
                .baslik(e.getBaslik())
                .etkinlikTarihi(e.getEtkinlikTarihi())
                .etkinlikSaati(e.getEtkinlikSaati())
                .baslangicZamani(e.getBaslangicZamani())
                .bulusmaNoktasi(uye ? e.getBulusmaNoktasi() : null)
                .uzunAciklama(uye ? e.getUzunAciklama() : null)
                .aktiviteTuru(e.getAktiviteTuru())
                .zorluk(e.getZorluk())
                .durum(e.getDurum())
                .organizator(e.getOrganizator())
                .organizatorAdSoyad(e.getOrganizatorAdSoyad())
                .organizatorEtiket(e.getOrganizatorEtiket())
                .organizatorAvatarUrl(e.getOrganizatorAvatarUrl())
                .katilimcilar(uye ? gorunenKatilimcilar(e, bakan) : List.of())
                .katilimciSayisi(e.getKatilimciSayisi())
                .kisiSarti(e.getKisiSarti())
                .kisiBekleniyor(e.kisiBekleniyorMu())
                .olusturulmaZamani(e.getOlusturulmaZamani())
                .girisGerekli(!uye)
                .katilimciMi(katilimciMi)
                .organizatorMu(organizatorMu)
                .build();
    }

    /** Kişi sayısı tamamlanana kadar herkes yalnızca organizatörü ve kendisini görür; organizatör de katılanları göremez. */
    private static List<AktiviteKatilimcisi> gorunenKatilimcilar(GrupEtkinligi e, Kullanici bakan) {
        if (!e.kisiBekleniyorMu()) return List.copyOf(e.getKatilimcilar());
        Long organizatorId = e.getOrganizator() != null ? e.getOrganizator().getId() : null;
        return e.getKatilimcilar().stream().filter(k -> k.getKullaniciId() != null
                && (k.getKullaniciId().equals(organizatorId) || k.getKullaniciId().equals(bakan.getId()))).toList();
    }

    public GrupEtkinligi getEtkinlikById(Long id) {
        return grupEtkinligiRepository.findById(id)
                .orElseThrow(() -> new KaynakBulunamadiException("Paylaşılan rota bulunamadı: " + id));
    }

    @Transactional
    public GrupEtkinligi etkinlikOlustur(EtkinlikOlusturmaIstegi istek, Kullanici organizator) {
        if (istek.getRotaId() == null) {
            throw new HataliIstekException("Paylaşmak için kayıtlı bir rota seçmelisiniz.");
        }
        Rota rota = rotaService.getSahipOlunanRota(istek.getRotaId(), organizator);

        LocalDate tarih = istek.getEtkinlikTarihi() != null ? istek.getEtkinlikTarihi() : LocalDate.now().plusDays(1);
        LocalTime zaman = istek.getEtkinlikSaati() != null ? istek.getEtkinlikSaati() : LocalTime.of(9, 0);
        gecmisteOlmasin(LocalDateTime.of(tarih, zaman));
        uzunluklariKontrolEt(istek);
        Integer kisiSarti = istek.getKisiSarti();
        if (kisiSarti != null && (kisiSarti < EN_AZ_KISI_SARTI || kisiSarti > EN_COK_KISI_SARTI)) {
            throw new HataliIstekException("Kişi sayısı 3, 4, 5, 6 ya da yok olabilir.");
        }

        List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();
        katilimcilar.add(AktiviteKatilimcisi.of(organizator)); // Organizatör ilk katılımcıdır

        GrupEtkinligi etkinlik = GrupEtkinligi.builder()
                .rota(rota)
                .organizator(organizator)
                .baslik(bosDegil(istek.getBaslik()) ? istek.getBaslik().trim() : rota.getBaslik())
                .etkinlikTarihi(tarih)
                .etkinlikSaati(zaman)
                .bulusmaNoktasi(bosDegil(istek.getBulusmaNoktasi()) ? istek.getBulusmaNoktasi().trim() : rota.getBaslangicKonumAdi())
                .uzunAciklama(bosDegil(istek.getUzunAciklama()) ? istek.getUzunAciklama().trim() : rota.getAciklama())
                .aktiviteTuru(istek.getAktiviteTuru() != null ? istek.getAktiviteTuru() : rota.getAktiviteTuru())
                .zorluk(bosDegil(istek.getZorluk()) ? istek.getZorluk() : rota.getZorluk())
                .durum(EtkinlikDurumu.PLANNED)
                .katilimcilar(katilimcilar)
                .kisiSarti(kisiSarti)
                .olusturulmaZamani(LocalDateTime.now())
                .build();

        GrupEtkinligi kaydedilen = grupEtkinligiRepository.save(etkinlik);
        chatService.sistemMesajiGonder(kaydedilen, "🗺️ " + organizator.getAdSoyad() + " bu rotayı paylaştı. Katılanlar bu grupta mesajlaşabilir.");
        return kaydedilen;
    }

    @Transactional
    public GrupEtkinligi etkinligeKatil(Long etkinlikId, Kullanici kullanici) {
        kilitle(etkinlikId);
        GrupEtkinligi etkinlik = getGorunurEtkinlik(etkinlikId, kullanici);
        if (etkinlik.kapandiMi()) {
            throw new HataliIstekException("Bu etkinlik " + (etkinlik.getDurum() == EtkinlikDurumu.CANCELLED ? "iptal edildi" : "tamamlandı") + ", artık katılım alınmıyor.");
        }
        if (!etkinlik.katilimciMi(kullanici)) {
            etkinlik.getKatilimcilar().add(AktiviteKatilimcisi.of(kullanici));
            grupEtkinligiRepository.save(etkinlik);
            if (etkinlik.kisiBekleniyorMu()) {
                kisiSayisiniKontrolEt(etkinlik, kullanici);
            } else {
                chatService.sistemMesajiGonder(etkinlik, katildiMetni(kullanici.getAdSoyad()));
                bildirimService.katildi(etkinlikId, kullanici.getId());
            }
        }
        return etkinlik;
    }

    /**
     * Şart konan sayıya ulaşıldıysa grubu açar. Beklerken katılanın adı sohbete de bildirime de yazılmaz:
     * sayı tamamlanmadan ayrılan biri, sohbet açılınca okunmasın.
     */
    private void kisiSayisiniKontrolEt(GrupEtkinligi etkinlik, Kullanici katilan) {
        int kisi = etkinlik.getKatilimciSayisi(), gereken = etkinlik.getKisiSarti();
        if (kisi < gereken) {
            bildirimService.adsizKatildi(etkinlik.getId(), katilan.getId(), kisi, gereken);
            return;
        }
        etkinlik.setGrupTamamlanmaZamani(LocalDateTime.now());
        grupEtkinligiRepository.save(etkinlik);
        chatService.sistemMesajiGonder(etkinlik, "🎉 " + gereken + " kişi tamamlandı! Grup sohbeti açıldı, artık birbirinizi görebilirsiniz.");
        durumuBildir(etkinlik);
        bildirimService.grupTamamlandi(etkinlik.getId(), katilan.getId());
    }

    /**
     * Gruptan ayrılma; etkinlik başlamadan, sürerken ve bittikten sonra yapılabilir. Kaydedilmiş aktivite geçmişte kalır.
     * Bitmemiş etkinliğin düzenleyeni ayrılırsa düzenleyicilik sıradaki katılımcıya geçer. Kişi sayısı henüz tamamlanmadıysa
     * geçmez, etkinlik iptal olur: düzenleyenin adı herkese görünür, sıradakinin profili ise gizli kalmalı.
     *
     * @return grupta kimse kalmadığı için etkinlik sohbetiyle birlikte silindiyse true
     */
    @Transactional
    public boolean etkinliktenAyril(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = kilitle(etkinlikId);
        if (!etkinlik.katilimciCikar(kullanici)) return false;
        canliKonumService.kullaniciKonumunuKaldir(etkinlikId, kullanici.getId());
        // Konumunu gösteren her şey de biter: yakınına verdiği bağlantı ve açık acil durum uyarısı
        konumPaylasimiRepository.durdur(etkinlikId, kullanici.getId());
        if (acilDurumRepository.kapat(etkinlikId, kullanici.getId()) > 0) bildirimService.acilDurumBitti(etkinlikId, kullanici.getId());
        acilNoktaRepository.ayrilaninkiniSil(etkinlikId, kullanici.getId());

        Optional<Kullanici> siradaki = siradakiKatilimci(etkinlik);
        if (siradaki.isEmpty()) {
            sohbetiyleSil(etkinlikId);
            return true;
        }
        if (etkinlik.kisiBekleniyorMu()) {
            grupEtkinligiRepository.save(etkinlik);
            if (etkinlik.organizatorMu(kullanici) && !etkinlik.kapandiMi()) {
                kisiBeklerkenIptalEt(etkinlik, "Organizatör gruptan ayrıldığı için etkinlik iptal edildi.");
            }
            return false;
        }
        boolean devredilecek = etkinlik.organizatorMu(kullanici) && !etkinlik.kapandiMi();
        if (devredilecek) etkinlik.organizatoruDegistir(siradaki.get());
        grupEtkinligiRepository.save(etkinlik);
        chatService.sistemMesajiGonder(etkinlik, ayrildiMetni(kullanici.getAdSoyad()));
        if (devredilecek) {
            chatService.sistemMesajiGonder(etkinlik, devredildiMetni(siradaki.get().getAdSoyad()));
            bildirimService.organizatorOldu(etkinlikId, siradaki.get().getId());
        }
        return false;
    }

    /** Satırı kilitler ve son halini okur: aynı istekte daha önce okunan hali bu arada eskimiş olabilir. */
    private GrupEtkinligi kilitle(Long etkinlikId) {
        GrupEtkinligi etkinlik = grupEtkinligiRepository.kilitleyerekBul(etkinlikId)
                .orElseThrow(() -> new KaynakBulunamadiException("Paylaşılan rota bulunamadı: " + etkinlikId));
        entityManager.refresh(etkinlik);
        return etkinlik;
    }

    /** Listedeki ilk üye; askıdaki hesaplar yalnızca başka kimse yoksa seçilir. */
    private Optional<Kullanici> siradakiKatilimci(GrupEtkinligi etkinlik) {
        return etkinlik.getKatilimcilar().stream()
                .map(AktiviteKatilimcisi::getKullaniciId).filter(Objects::nonNull)
                .flatMap(id -> kullaniciRepository.findById(id).stream())
                .filter(k -> k.getSilinmeZamani() == null)
                .min(Comparator.comparing(k -> k.getAskiyaAlinmaZamani() != null)); // eşitlikte ilk sıradaki
    }

    private void sohbetiyleSil(Long etkinlikId) {
        List<Long> id = List.of(etkinlikId);
        Long rotaId = getEtkinlikById(etkinlikId).getRota().getId();
        chatMesajiRepository.etkinliklerleSil(id);
        aktiviteRepository.etkinlikBaginiKopar(id);
        grupEtkinligiRepository.deleteAllById(id);
        canliKonumService.etkinligiKaldir(etkinlikId);
        silinmisRotayiKaldir(rotaId);
    }

    /**
     * Sahibi rotasını siler; paylaşılmış olması engel değildir. Başlamamış etkinlikleri iptal olur (kimse katılmadıysa silinir),
     * süren ve bitenler katılanlar için durur. Organizatörlüğü başkasına geçmiş etkinliklere dokunulmaz.
     */
    @Transactional
    public void rotaSil(Long rotaId, Kullanici kullanici) {
        rotaService.getSahipOlunanRota(rotaId, kullanici);
        for (GrupEtkinligi okunan : grupEtkinligiRepository.findByRotaId(rotaId)) {
            GrupEtkinligi e = durumuGuncelle(kilitle(okunan.getId()));
            if (!rotaSahibininMi(e) || e.getDurum() != EtkinlikDurumu.PLANNED) continue;
            if (baskasiVarMi(e, kullanici)) etkinligiIptalEt(e.getId(), kullanici);
            else sohbetiyleSil(e.getId());
        }
        Rota rota = rotaService.getRotaById(rotaId);
        rota.setSilinmeZamani(LocalDateTime.now());
        rotaRepository.save(rota);
        silinmisRotayiKaldir(rotaId);
    }

    /** Rota silinmeden önce sahibine gösterilen açıklama */
    public String rotaSilmeOzeti(Long rotaId, Kullanici kullanici) {
        rotaService.getSahipOlunanRota(rotaId, kullanici);
        int iptal = 0, silinecek = 0, suren = 0, biten = 0, devredilen = 0;
        for (GrupEtkinligi e : grupEtkinligiRepository.findByRotaId(rotaId)) {
            EtkinlikDurumu d = olmasiGerekenDurum(e);
            if (d == EtkinlikDurumu.CANCELLED) continue;
            if (d == EtkinlikDurumu.COMPLETED) biten++;
            else if (!rotaSahibininMi(e)) devredilen++;
            else if (d == EtkinlikDurumu.ACTIVE) suren++;
            else if (baskasiVarMi(e, kullanici)) iptal++;
            else silinecek++;
        }
        List<String> satirlar = new ArrayList<>(List.of("Rota kalıcı olarak silinir, geri alınamaz."));
        if (iptal > 0) satirlar.add("Bu rotayla paylaştığın, henüz başlamamış " + iptal + " etkinlik iptal edilir ve katılanlara haber verilir.");
        if (silinecek > 0) satirlar.add("Senden başka kimsenin katılmadığı " + silinecek + " etkinlik de silinir.");
        if (suren > 0) satirlar.add("Şu an süren etkinlik yarıda kesilmez, katılanlar tamamlayabilir.");
        if (devredilen > 0) satirlar.add("Organizatörlüğü başkasına geçen etkinlik devam eder.");
        if (biten > 0) satirlar.add("Biten etkinliğin sohbeti, aktivite geçmişi ve gönderileri silinmez.");
        return String.join("\n\n", satirlar);
    }

    /** Sahibinin sildiği rotayı, onu kullanan etkinlik kalmadıysa veritabanından da kaldırır. */
    private void silinmisRotayiKaldir(Long rotaId) {
        if (rotaService.getRotaById(rotaId).getSilinmeZamani() == null || !grupEtkinligiRepository.findByRotaId(rotaId).isEmpty()) return;
        aktiviteRepository.silinenRotaninBaginiKopar(rotaId);
        rotaRepository.deleteById(rotaId);
    }

    private static boolean rotaSahibininMi(GrupEtkinligi e) {
        return e.organizatorMu(e.getRota().getKullanici());
    }

    private static boolean baskasiVarMi(GrupEtkinligi e, Kullanici kullanici) {
        return e.getKatilimcilar().stream().anyMatch(k -> !kullanici.getId().equals(k.getKullaniciId()));
    }

    /** Yönetici, şikayet edilen etkinliği sohbetiyle birlikte siler. */
    @Transactional
    public void etkinlikKaldir(GrupEtkinligi etkinlik) {
        // Süren bir etkinlik silinseydi katılımcılar aktivitelerini kaydedemezdi
        if (etkinlik.getDurum() == EtkinlikDurumu.ACTIVE) {
            throw new HataliIstekException("Bu etkinlik şu an sürüyor, bitince kaldırabilirsin. Acilse düzenleyenin hesabını askıya al.");
        }
        bildirimService.kaldirilacak(etkinlik, null);
        sohbetiyleSil(etkinlik.getId());
    }

    /**
     * Organizatör, başlamamış etkinliğin bilgilerini değiştirir. Rota değiştirilemez: katılanlar o rotaya göre karar verdi.
     * Değişiklik sohbete yazılır ve katılımcılara bildirilir.
     */
    @Transactional
    public GrupEtkinligi etkinligiDuzenle(Long etkinlikId, EtkinlikOlusturmaIstegi istek, Kullanici kullanici) {
        GrupEtkinligi e = organizatorunPlanlanani(etkinlikId, kullanici, "düzenleyebilir", "düzenlenemez");
        if (!bosDegil(istek.getBaslik()) || !bosDegil(istek.getBulusmaNoktasi()) || istek.getEtkinlikTarihi() == null || istek.getEtkinlikSaati() == null) {
            throw new HataliIstekException("Başlık, tarih, saat ve buluşma noktası gerekli.");
        }
        uzunluklariKontrolEt(istek);
        LocalDateTime yeniZaman = LocalDateTime.of(istek.getEtkinlikTarihi(), istek.getEtkinlikSaati());
        boolean zamanDegisti = !yeniZaman.equals(e.getBaslangicZamani());
        if (zamanDegisti) gecmisteOlmasin(yeniZaman);
        String baslik = istek.getBaslik().trim(), yer = istek.getBulusmaNoktasi().trim();
        String aciklama = bosDegil(istek.getUzunAciklama()) ? istek.getUzunAciklama().trim() : null;
        AktiviteTuru tur = istek.getAktiviteTuru() != null ? istek.getAktiviteTuru() : e.getAktiviteTuru();
        String zorluk = bosDegil(istek.getZorluk()) ? istek.getZorluk() : e.getZorluk();

        List<String> degisenler = new ArrayList<>();
        if (zamanDegisti) degisenler.add("Yeni zaman: " + yeniZaman.format(TARIH) + ".");
        if (!yer.equals(e.getBulusmaNoktasi())) degisenler.add("Yeni buluşma yeri: " + yer + ".");
        List<String> digerleri = new ArrayList<>();
        if (!baslik.equals(e.getBaslik())) digerleri.add("başlık");
        if (!Objects.equals(aciklama, bosDegil(e.getUzunAciklama()) ? e.getUzunAciklama().trim() : null)) digerleri.add("açıklama");
        if (tur != e.getAktiviteTuru()) digerleri.add("aktivite türü");
        if (!zorluk.equals(e.getZorluk())) digerleri.add("zorluk");
        if (!digerleri.isEmpty()) degisenler.add("Güncellenen: " + String.join(", ", digerleri) + ".");
        if (degisenler.isEmpty()) return e;

        e.setBaslik(baslik);
        e.setEtkinlikTarihi(istek.getEtkinlikTarihi());
        e.setEtkinlikSaati(istek.getEtkinlikSaati());
        e.setBulusmaNoktasi(yer);
        e.setUzunAciklama(aciklama);
        e.setAktiviteTuru(tur);
        e.setZorluk(zorluk);
        grupEtkinligiRepository.save(e);
        String ozet = String.join(" ", degisenler);
        chatService.sistemMesajiGonder(e, "✏️ Etkinlik değişti. " + ozet);
        bildirimService.degisti(etkinlikId, kullanici.getId(), ozet);
        return e;
    }

    /** Organizatör, başlamamış etkinliği iptal eder. Etkinlik ve sohbeti silinmez, katılımcılar konuşmaya devam edebilir. */
    @Transactional
    public GrupEtkinligi etkinligiIptalEt(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi e = organizatorunPlanlanani(etkinlikId, kullanici, "iptal edebilir", "iptal edilemez");
        e.iptalEt();
        grupEtkinligiRepository.save(e);
        chatService.sistemMesajiGonder(e, "❌ Organizatör etkinliği iptal etti.");
        durumuBildir(e);
        bildirimService.iptalEdildi(etkinlikId, kullanici.getId());
        return e;
    }

    /** Organizatörün iptal düğmesi dışında, kişi sayısı tamamlanmadan biten etkinlik */
    private void kisiBeklerkenIptalEt(GrupEtkinligi e, String neden) {
        e.iptalEt();
        grupEtkinligiRepository.save(e);
        durumuBildir(e);
        bildirimService.kisiToplanamadi(e.getId(), neden);
    }

    /** Düzenleme formu açılırken: yalnızca organizatör, etkinlik başlamadıysa */
    @Transactional
    public GrupEtkinligi getDuzenlenebilirEtkinlik(Long etkinlikId, Kullanici kullanici) {
        return organizatorunPlanlanani(etkinlikId, kullanici, "düzenleyebilir", "düzenlenemez");
    }

    private GrupEtkinligi organizatorunPlanlanani(Long etkinlikId, Kullanici kullanici, String yetki, String engel) {
        GrupEtkinligi e = kilitle(etkinlikId);
        if (!e.organizatorMu(kullanici)) throw new ErisimEngellendiException("Etkinliği yalnızca organizatör " + yetki + ".");
        switch (e.getDurum()) {
            case ACTIVE -> throw new HataliIstekException("Etkinlik başladı, artık " + engel + ".");
            case COMPLETED -> throw new HataliIstekException("Etkinlik tamamlandı, artık " + engel + ".");
            case CANCELLED -> throw new HataliIstekException("Bu etkinlik zaten iptal edildi.");
            case PLANNED -> { }
        }
        return e;
    }

    /** Organizatör etkinliği zamanından önce elle başlatabilir. */
    @Transactional
    public GrupEtkinligi etkinligiBaslat(Long etkinlikId, Kullanici kullanici) {
        GrupEtkinligi etkinlik = kilitle(etkinlikId);
        if (!etkinlik.organizatorMu(kullanici)) {
            throw new ErisimEngellendiException("Etkinliği yalnızca organizatör başlatabilir.");
        }
        if (etkinlik.kapandiMi()) {
            throw new HataliIstekException(etkinlik.getDurum() == EtkinlikDurumu.CANCELLED ? "Bu etkinlik iptal edildi." : "Bu etkinlik zaten tamamlandı.");
        }
        if (etkinlik.kisiBekleniyorMu()) {
            throw new HataliIstekException("Etkinlik " + etkinlik.getKisiSarti() + " kişi olunca başlayabilir. Şu an " + etkinlik.getKatilimciSayisi() + " kişi var.");
        }
        if (etkinlik.getDurum() == EtkinlikDurumu.PLANNED) aktiflestir(etkinlik, kullanici.getId());
        return etkinlik;
    }

    private void aktiflestir(GrupEtkinligi etkinlik, Long baslatanId) {
        etkinlik.setDurum(EtkinlikDurumu.ACTIVE);
        etkinlik.setBaslamaZamani(LocalDateTime.now());
        grupEtkinligiRepository.save(etkinlik);
        chatService.sistemMesajiGonder(etkinlik, "🚀 Aktivite başladı! Canlı takip ekranına geçebilirsiniz.");
        durumuBildir(etkinlik);
        bildirimService.basladi(etkinlik.getId(), baslatanId);
    }

    private void tamamla(GrupEtkinligi etkinlik) {
        etkinlik.setDurum(EtkinlikDurumu.COMPLETED);
        etkinlik.setTamamlanmaZamani(LocalDateTime.now());
        grupEtkinligiRepository.save(etkinlik);
        canliKonumService.etkinligiKaldir(etkinlik.getId());
        chatService.sistemMesajiGonder(etkinlik, "🏁 Aktivite tamamlandı! Herkesin aktivitesi geçmişine kaydedildi.");
        durumuBildir(etkinlik);
    }

    /**
     * Zamana göre durumu günceller: başlangıç saati geldiyse ACTIVE,
     * kişi sayısı tamamlanmadıysa bekler, süresinde tamamlanmazsa CANCELLED,
     * tüm katılımcılar bitirdiyse veya süre dolduysa COMPLETED.
     * Saat gelince herkesin ekranı aynı anda sorar; "başladı" haberi bir kez gitsin diye değişiklik kilit altında yapılır.
     */
    @Transactional
    public GrupEtkinligi durumuGuncelle(GrupEtkinligi etkinlik) {
        if (olmasiGerekenDurum(etkinlik) == etkinlik.getDurum()) return etkinlik;
        GrupEtkinligi guncel = kilitle(etkinlik.getId());
        EtkinlikDurumu yeni = olmasiGerekenDurum(guncel);
        if (yeni == guncel.getDurum()) return guncel;
        if (yeni == EtkinlikDurumu.ACTIVE) aktiflestir(guncel, null);
        else if (yeni == EtkinlikDurumu.CANCELLED) kisiBeklerkenIptalEt(guncel, "Yeterli kişi toplanmadığı için etkinlik iptal edildi.");
        else tamamla(guncel);
        return guncel;
    }

    private EtkinlikDurumu olmasiGerekenDurum(GrupEtkinligi etkinlik) {
        LocalDateTime baslangic = etkinlik.getBaslangicZamani();
        LocalDateTime simdi = LocalDateTime.now();
        if (baslangic == null || etkinlik.kapandiMi()) return etkinlik.getDurum();
        if (etkinlik.getDurum() == EtkinlikDurumu.PLANNED) {
            if (baslangic.isAfter(simdi)) return EtkinlikDurumu.PLANNED;
            if (etkinlik.kisiBekleniyorMu()) {
                return baslangic.plusHours(KISI_BEKLEME_SAATI).isBefore(simdi) ? EtkinlikDurumu.CANCELLED : EtkinlikDurumu.PLANNED;
            }
            return baslangic.plusHours(OTOMATIK_TAMAMLAMA_SAATI).isBefore(simdi) ? EtkinlikDurumu.COMPLETED : EtkinlikDurumu.ACTIVE;
        }
        LocalDateTime taban = etkinlik.getBaslamaZamani() != null ? etkinlik.getBaslamaZamani() : baslangic;
        boolean sureDoldu = taban.plusHours(OTOMATIK_TAMAMLAMA_SAATI).isBefore(simdi);
        return sureDoldu || tumKatilimcilarBitirdiMi(etkinlik) ? EtkinlikDurumu.COMPLETED : EtkinlikDurumu.ACTIVE;
    }

    /** Bitirip gruptan ayrılanlar sayılmaz, yoksa hâlâ yolda olan varken etkinlik kapanırdı. */
    public boolean tumKatilimcilarBitirdiMi(GrupEtkinligi etkinlik) {
        Set<Long> bitirenler = aktiviteRepository.bitirenIdler(etkinlik.getId());
        return etkinlik.getKatilimciSayisi() > 0
                && etkinlik.getKatilimcilar().stream().allMatch(k -> bitirenler.contains(k.getKullaniciId()));
    }

    public boolean bitirdiMi(GrupEtkinligi etkinlik, Kullanici kullanici) {
        return kullanici != null && aktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId(etkinlik.getId(), kullanici.getId());
    }

    private void durumuBildir(GrupEtkinligi etkinlik) {
        try {
            mesajSablonu.convertAndSend("/topic/event." + etkinlik.getId() + ".system",
                    (Object) Map.of("tur", etkinlik.getDurum().name(), "etkinlikId", etkinlik.getId()));
        } catch (Exception ignored) {
        }
    }

    // Hesap silinince bu bildirimler de aynı metinle bulunup silinir (HesapSilmeService)
    static String katildiMetni(String adSoyad) {
        return "👋 " + adSoyad + " gruba katıldı!";
    }

    static String ayrildiMetni(String adSoyad) {
        return adSoyad + " gruptan ayrıldı.";
    }

    static String devredildiMetni(String adSoyad) {
        return "Etkinliğin yeni organizatörü: " + adSoyad;
    }

    private static void gecmisteOlmasin(LocalDateTime zaman) {
        if (zaman.isBefore(LocalDateTime.now().minusMinutes(5))) throw new HataliIstekException("Etkinlik tarihi/saati geçmişte olamaz.");
    }

    private static void uzunluklariKontrolEt(EtkinlikOlusturmaIstegi istek) {
        if (istek.getBaslik() != null && istek.getBaslik().trim().length() > 120) throw new HataliIstekException("Başlık en fazla 120 karakter olabilir.");
        if (istek.getBulusmaNoktasi() != null && istek.getBulusmaNoktasi().trim().length() > 200) throw new HataliIstekException("Buluşma noktası en fazla 200 karakter olabilir.");
        if (istek.getUzunAciklama() != null && istek.getUzunAciklama().length() > 5000) throw new HataliIstekException("Açıklama en fazla 5000 karakter olabilir.");
        if (istek.getZorluk() != null && istek.getZorluk().length() > 20) throw new HataliIstekException("Zorluk geçersiz.");
    }

    private static boolean bosDegil(String s) {
        return s != null && !s.isBlank();
    }
}
