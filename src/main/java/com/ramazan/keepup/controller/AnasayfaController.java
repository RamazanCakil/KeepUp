package com.ramazan.keepup.controller;

import com.ramazan.keepup.data_transfer.AktiviteOzetiYaniti;
import com.ramazan.keepup.data_transfer.EtkinlikYaniti;
import com.ramazan.keepup.data_transfer.ListeFiltresi;
import com.ramazan.keepup.exception.KaynakBulunamadiException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.AktiviteRepository;
import com.ramazan.keepup.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
@RequiredArgsConstructor
public class AnasayfaController {

    private final PostService postService;
    private final RotaService rotaService;
    private final GrupEtkinligiService grupEtkinligiService;
    private final AktiviteService aktiviteService;
    private final AuthService authService;
    private final KullaniciService kullaniciService;
    private final TakipService takipService;
    private final AktiviteRepository aktiviteRepository;
    private final PremiumService premiumService;
    private final EngellemeService engellemeService;
    private final ProfilGorunurlukService profilGorunurlukService;
    private final IlService ilService;

    /** Akış sayfasında bir seferde gösterilen gönderi */
    private static final int AKIS_PARCASI = 10;

    /** Akış: herkesin paylaştığı aktiviteler (giriş gerekmez). once: yalnızca bu numaralı gönderiden eskiler */
    @GetMapping({"/", "/feed"})
    public String akis(@ModelAttribute("filtre") ListeFiltresi filtre, @RequestParam(name = "once", required = false) Long once, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        List<Post> postlar;
        if (filtre.yakinaGoreMi()) {
            postlar = postService.getAkis(filtre, ben);
        } else {
            postlar = postService.getAkisParcasi(filtre, ben, once, AKIS_PARCASI + 1); // fazladan biri: devamı var mı?
            if (postlar.size() > AKIS_PARCASI) {
                postlar = postlar.subList(0, AKIS_PARCASI);
                model.addAttribute("sonrakiAdres", UriComponentsBuilder.fromUriString(filtre.turAdresi("/feed", filtre.tur()))
                        .queryParam("once", postlar.getLast().getId()).toUriString());
            }
        }
        model.addAttribute("postlar", postService.yanitlaraDonustur(postlar, ben));
        model.addAttribute("yorumSayilari", postService.getYorumSayilari(postlar, ben));
        model.addAttribute("begenilenIdler", postService.begenilenPostIdleri(ben));
        model.addAttribute("aktiviteTurleri", AktiviteTuru.values());
        model.addAttribute("iller", ilService.getIller());
        if (ben != null) {
            // "Aktiviteni paylaş" kutusu için henüz paylaşılmamış aktiviteler
            model.addAttribute("paylasilmamisAktiviteler", aktiviteService.getKullaniciAktiviteleri(ben.getId()).stream()
                    .filter(a -> !Boolean.TRUE.equals(a.getPostOlarakPaylasildi())).limit(5).toList());
        }
        model.addAttribute("aktifMenu", "feed");
        return "index";
    }

    /** Eski "Hikayeler" sayfası akışla birleştirildi */
    @GetMapping({"/stories", "/photos-stories"})
    public String hikayeler() {
        return "redirect:/feed";
    }

    @GetMapping("/posts/{id}")
    public String postDetay(@PathVariable Long id, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        Post post = postService.getPostById(id, ben);
        model.addAttribute("post", postService.yanitlaraDonustur(List.of(post), ben).getFirst());
        model.addAttribute("gorunurlukler", Gorunurluk.values());
        model.addAttribute("yorumlar", postService.getYorumlar(post, ben));
        model.addAttribute("begenildi", postService.begenilenPostIdleri(ben).contains(post.getId()));
        model.addAttribute("sahibiMi", ben != null && post.getKullanici() != null && Objects.equals(post.getKullanici().getId(), ben.getId()));
        model.addAttribute("aktifMenu", "feed");
        return "post-detay";
    }

    /** Giriş yapan kullanıcının kendi profili */
    @GetMapping("/profile")
    public String profilim(@RequestParam(name = "sekme", required = false) String sekme, Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        profiliDoldur(ben, ben, model);
        model.addAttribute("sekme", sekme != null ? sekme : "activities");
        model.addAttribute("aktifMenu", "profile");
        return "profil";
    }

    /** Üst menüdeki büyüteç. Aramayı ve listeleri sayfadaki JS okur (kisiler.html). */
    @GetMapping("/search")
    public String kisiAramaSayfasi(Model model) {
        return kisilerSayfasi("ara", model);
    }

    @GetMapping("/profile/followers")
    public String takipcilerimSayfasi(Model model) {
        return kisilerSayfasi("followers", model);
    }

    @GetMapping("/profile/following")
    public String takipEttiklerimSayfasi(Model model) {
        return kisilerSayfasi("following", model);
    }

    private String kisilerSayfasi(String liste, Model model) {
        model.addAttribute("liste", liste);
        model.addAttribute("aktifMenu", "ara".equals(liste) ? "" : "profile");
        return "kisiler";
    }

    /** Başka bir kullanıcının herkese açık profili */
    @GetMapping("/users/{kullaniciAdi}")
    public String kullaniciProfili(@PathVariable String kullaniciAdi, Model model) {
        Kullanici ben = authService.mevcutKullaniciVeyaNull();
        Kullanici kullanici = kullaniciService.getGorunurProfil(kullaniciService.getByKullaniciAdi(kullaniciAdi), ben);
        if (ben != null && Objects.equals(ben.getId(), kullanici.getId())) {
            return "redirect:/profile";
        }
        profiliDoldur(kullanici, ben, model);
        model.addAttribute("sekme", "postlar");
        model.addAttribute("aktifMenu", "");
        return "profil";
    }

    /** Profil fotoğraflarının bağlantısı: kullanıcı adı bilinmeden numarayla profile götürür. */
    @GetMapping("/users/id/{id}")
    public String numaraylaProfil(@PathVariable Long id, RedirectAttributes nitelikler) {
        Kullanici kullanici = kullaniciService.idIleBul(id).orElseThrow(() -> new KaynakBulunamadiException("Kullanıcı bulunamadı: " + id));
        nitelikler.addAttribute("ad", kullaniciService.getGorunurProfil(kullanici, authService.mevcutKullaniciVeyaNull()).getKullaniciAdi());
        return "redirect:/users/{ad}";
    }

    private void profiliDoldur(Kullanici kullanici, Kullanici ben, Model model) {
        boolean benMi = ben != null && Objects.equals(ben.getId(), kullanici.getId());
        List<AktiviteOzetiYaniti> aktiviteler = aktiviteService.getProfilAktiviteleri(kullanici, ben);
        // Engellediğim kişinin profili yalnızca engeli kaldırabilmem için açılır, içeriği gösterilmez
        boolean engelledimMi = engellemeService.engelledimMi(ben, kullanici.getId());
        List<GrupEtkinligi> etkinlikler = engelledimMi ? List.of() : grupEtkinligiService.getKullaniciEtkinlikleri(kullanici, ben);
        Double toplamKm = aktiviteRepository.sumMesafeByKullaniciId(kullanici.getId());
        Long toplamDakika = aktiviteRepository.sumSureDakikaByKullaniciId(kullanici.getId());

        model.addAttribute("profilKullanicisi", kullanici);
        model.addAttribute("benMi", benMi);
        model.addAttribute("istatistikler", premiumService.getProfilIstatistikleri(kullanici, ben));
        model.addAttribute("rotalarim", rotaService.getProfilRotalari(kullanici, ben));
        model.addAttribute("engelledimMi", engelledimMi);
        model.addAttribute("postlarim", engelledimMi ? List.of() : postService.yanitlaraDonustur(postService.getKullaniciPostlari(kullanici.getId(), ben), ben));
        List<EtkinlikYaniti> etkinlikYanitlari = grupEtkinligiService.yanitlaraDonustur(etkinlikler, ben);
        Map<String, List<EtkinlikYaniti>> gruplar = new LinkedHashMap<>();
        gruplar.put("Yaklaşan ve sürenler", etkinlikYanitlari.stream().filter(e -> e.getDurum() == EtkinlikDurumu.PLANNED || e.getDurum() == EtkinlikDurumu.ACTIVE).toList());
        gruplar.put("Tamamlananlar", etkinlikYanitlari.stream().filter(e -> e.getDurum() == EtkinlikDurumu.COMPLETED).toList());
        gruplar.put("İptal edilenler", etkinlikYanitlari.stream().filter(e -> e.getDurum() == EtkinlikDurumu.CANCELLED).toList());
        gruplar.values().removeIf(List::isEmpty);
        model.addAttribute("etkinlikGruplari", gruplar);
        // Sayfadaki 'ROUTES' gibi metinlerle karşılaştırılabilsin diye adlarıyla verilir
        model.addAttribute("acikBolumler", profilGorunurlukService.acikBolumler(kullanici, ben).stream().map(Enum::name).toList());
        Map<String, Gorunurluk> secimler = new HashMap<>();
        if (benMi) profilGorunurlukService.secimler(kullanici).forEach((bolum, g) -> secimler.put(bolum.name(), g));
        model.addAttribute("gorunurlukSecimleri", secimler);
        model.addAttribute("gorunurlukler", Gorunurluk.values());
        model.addAttribute("tamamlananlar", aktiviteler.stream().filter(a -> Boolean.TRUE.equals(a.getRotaTamamlandi())).toList());
        model.addAttribute("tamamlanmayanlar", aktiviteler.stream().filter(a -> !Boolean.TRUE.equals(a.getRotaTamamlandi())).toList());
        model.addAttribute("aktiviteSayisi", aktiviteRepository.countByKullaniciId(kullanici.getId()));
        model.addAttribute("toplamKm", toplamKm != null ? Math.round(toplamKm * 10) / 10.0 : 0.0);
        model.addAttribute("toplamSaat", toplamDakika != null ? Math.round(toplamDakika / 6.0) / 10.0 : 0.0);
        model.addAttribute("takipciSayisi", takipService.getTakipciSayisi(kullanici.getId()));
        model.addAttribute("takipEdilenSayisi", takipService.getTakipEdilenSayisi(kullanici.getId()));
        model.addAttribute("takipEdiliyorMu", ben != null && !benMi && takipService.takipEdiyorMu(ben.getId(), kullanici.getId()));
    }

    @GetMapping("/login")
    public String loginSayfasi() {
        return authService.mevcutKullaniciVeyaNull() != null ? "redirect:/" : "login";
    }

    @GetMapping("/sifremi-unuttum")
    public String sifremiUnuttumSayfasi() {
        return "sifremi-unuttum";
    }

    /** Bağlantıdaki anahtar # işaretinden sonradır: sunucuya ve kayıtlarına gitmez, sayfadaki JS okur. */
    /** E-postadaki bağlantı: #'ten sonraki anahtar sunucu kayıtlarına düşmez */
    @GetMapping("/eposta-dogrula")
    public String epostaDogrulamaSayfasi() {
        return "eposta-dogrula";
    }

    /** Yönetici hesabının iki adımlı giriş kurulumu */
    @GetMapping("/iki-adim")
    public String ikiAdimSayfasi(Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        if (!"ADMIN".equals(ben.getRol())) return "redirect:/profile";
        model.addAttribute("kurulu", ben.getTotpAnahtari() != null);
        return "iki-adim";
    }

    /** Yakınıyla konumunu paylaşan üyenin bağlantısı: giriş gerekmez, #'ten sonraki anahtarı sayfadaki JS okur */
    @GetMapping("/konum")
    public String paylasilanKonumSayfasi() {
        return "paylasilan-konum";
    }

    @GetMapping("/sifre-yenile")
    public String sifreYenileSayfasi() {
        return "sifre-yenile";
    }

    @GetMapping("/register")
    public String kayitSayfasi(Model model) {
        model.addAttribute("davetli", authService.davetGerekliMi());
        return authService.mevcutKullaniciVeyaNull() != null ? "redirect:/" : "kayit";
    }

    /** Aktivite geçmişi profil sayfasının bir sekmesidir */
    @GetMapping("/activity-history")
    public String aktiviteGecmisi() {
        return "redirect:/profile?sekme=activities";
    }

    /** Tamamlanan bir aktiviteyi fotoğraf + rota ile akışta paylaşma sayfası */
    @GetMapping("/activities/{id}/share")
    public String aktivitePaylasSayfasi(@PathVariable Long id, Model model) {
        Kullanici ben = authService.kullaniciGerekli();
        Aktivite aktivite = aktiviteService.getSahipOlunanAktivite(id, ben);
        if (Boolean.TRUE.equals(aktivite.getPostOlarakPaylasildi()) && aktivite.getPost() != null) {
            return "redirect:/posts/" + aktivite.getPost().getId();
        }
        model.addAttribute("aktivite", aktiviteService.ozeteDonustur(aktivite));
        model.addAttribute("gorunurlukler", Gorunurluk.values());
        model.addAttribute("aktifMenu", "profile");
        return "aktivite-paylas";
    }
}
