package com.ramazan.keepup.service;

import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class VeritabaniYedekService {

    private final KullaniciRepository kullaniciRepository;
    private final RotaRepository rotaRepository;
    private final PostRepository postRepository;
    private final AktiviteRepository aktiviteRepository;
    private final PostBegeniRepository postBegeniRepository;
    private final TakipRepository takipRepository;
    private final GrupEtkinligiRepository grupEtkinligiRepository;
    private final ChatMesajiRepository chatMesajiRepository;
    private final YorumRepository yorumRepository;
    private final PremiumOdemeRepository premiumOdemeRepository;
    private final EngellemeRepository engellemeRepository;
    private final SikayetRepository sikayetRepository;

    private static final DateTimeFormatter TARIH_SAAT_BICIMI = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter TARIH_BICIMI = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter SAAT_BICIMI = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * Tüm aktif verileri (Kullanıcılar, Rotalar, Postlar, Aktiviteler, Takipleşmeler, Sohbetler)
     * tam ilişkisel MySQL SQL dump formatında üretir.
     */
    public String sqlDokumuUret() {
        StringBuilder sb = new StringBuilder();

        sb.append("-- ==============================================================================\n");
        sb.append("-- KeepUp - Canlı İlişkisel MySQL Veritabanı Yedeği & Aktarım Scripti\n");
        sb.append("-- Üretilme Tarihi: ").append(java.time.LocalDateTime.now().format(TARIH_SAAT_BICIMI)).append("\n");
        sb.append("-- ==============================================================================\n\n");

        sb.append("CREATE DATABASE IF NOT EXISTS `keepup_db`\n");
        sb.append("  DEFAULT CHARACTER SET utf8mb4\n");
        sb.append("  DEFAULT COLLATE utf8mb4_unicode_ci;\n\n");
        sb.append("USE `keepup_db`;\n\n");

        sb.append("SET NAMES utf8mb4;\n");
        sb.append("SET FOREIGN_KEY_CHECKS = 0;\n\n");

        // 1. Tabloların oluşturulması
        tabloTanimlariniEkle(sb);

        // 2. Kullanıcılar (users)
        List<Kullanici> kullanicilar = kullaniciRepository.findAll();
        if (!kullanicilar.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 1. Kullanıcılar (users)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            // İki adımlı girişin anahtarı (totp_secret) bilerek yazılmaz: yedeği ele geçiren kod üretemesin
            for (Kullanici u : kullanicilar) {
                sb.append("INSERT INTO `users` (`id`, `username`, `full_name`, `email`, `password`, `avatar_url`, `bio`, `location`, `role`, `created_at`, `premium_until`, `profile_theme`, `suspended_at`, `email_unverified`, `terms_accepted_at`, `terms_version`, `activity_visibility`, `planned_events_visibility`, `completed_events_visibility`, `routes_visibility`, `statistics_visibility`) VALUES (")
                        .append(u.getId()).append(", ")
                        .append(sqlMetni(u.getKullaniciAdi())).append(", ")
                        .append(sqlMetni(u.getAdSoyad())).append(", ")
                        .append(sqlMetni(u.getEmail())).append(", ")
                        .append(sqlMetni(u.getSifre())).append(", ")
                        .append(sqlMetni(u.getAvatarUrl())).append(", ")
                        .append(sqlMetni(u.getBio())).append(", ")
                        .append(sqlMetni(u.getKonum())).append(", ")
                        .append(sqlMetni(u.getRol() != null ? u.getRol() : "USER")).append(", ")
                        .append(u.getOlusturulmaZamani() != null ? "'" + u.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()").append(", ")
                        .append(u.getPremiumBitis() != null ? "'" + u.getPremiumBitis().format(TARIH_SAAT_BICIMI) + "'" : "NULL").append(", ")
                        .append(sqlMetni(u.getProfilTemasi() != null ? u.getProfilTemasi().name() : null)).append(", ")
                        .append(u.getAskiyaAlinmaZamani() != null ? "'" + u.getAskiyaAlinmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NULL").append(", ")
                        .append(u.isDogrulamaBekliyor() ? "1" : "0").append(", ")
                        .append(u.getKosullarKabulZamani() != null ? "'" + u.getKosullarKabulZamani().format(TARIH_SAAT_BICIMI) + "'" : "NULL").append(", ")
                        .append(sqlMetni(u.getKosullarSurumu())).append(", ")
                        .append(Arrays.stream(ProfilBolumu.values()).map(b -> sqlMetni(u.gorunurluk(b).name())).collect(Collectors.joining(", ")))
                        .append(") ON DUPLICATE KEY UPDATE `full_name`=VALUES(`full_name`);\n");
            }
        }

        // Premium ödemeleri (premium_orders)
        List<PremiumOdeme> odemeler = premiumOdemeRepository.findAll();
        if (!odemeler.isEmpty()) {
            sb.append("\n-- Premium ödemeleri (premium_orders)\n");
            for (PremiumOdeme o : odemeler) {
                sb.append("INSERT INTO `premium_orders` (`id`, `user_id`, `order_no`, `iyzico_token`, `iyzico_payment_id`, `amount`, `status`, `is_test`, `created_at`, `paid_at`, `valid_until`) VALUES (")
                        .append(o.getId()).append(", ")
                        .append(o.getKullanici().getId()).append(", ")
                        .append(sqlMetni(o.getSiparisNo())).append(", ")
                        .append(sqlMetni(o.getToken())).append(", ")
                        .append(sqlMetni(o.getIyzicoOdemeNo())).append(", ")
                        .append(o.getTutar().toPlainString()).append(", ")
                        .append(sqlMetni(o.getDurum().name())).append(", ")
                        .append(o.isTest() ? 1 : 0).append(", ")
                        .append(sqlMetni(o.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI))).append(", ")
                        .append(sqlMetni(o.getOdemeZamani() != null ? o.getOdemeZamani().format(TARIH_SAAT_BICIMI) : null)).append(", ")
                        .append(sqlMetni(o.getGecerlilikBitisi() != null ? o.getGecerlilikBitisi().format(TARIH_SAAT_BICIMI) : null))
                        .append(") ON DUPLICATE KEY UPDATE `status`=VALUES(`status`);\n");
            }
        }

        // 3. Rotalar (routes)
        List<Rota> rotalar = rotaRepository.findAll();
        if (!rotalar.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 2. Rotalar (routes)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (Rota r : rotalar) {
                Long kullaniciId = r.getKullanici() != null ? r.getKullanici().getId() : 1L;
                sb.append("INSERT INTO `routes` (`id`, `user_id`, `title`, `description`, `activity_type`, `distance_km`, `estimated_minutes`, `elevation_gain`, `start_location_name`, `end_location_name`, `start_lat`, `start_lng`, `end_lat`, `end_lng`, `route_coordinates_json`, `difficulty`, `creator_full_name`, `creator_handle`, `creator_avatar_url`, `created_at`, `deleted_at`) VALUES (")
                        .append(r.getId()).append(", ")
                        .append(kullaniciId).append(", ")
                        .append(sqlMetni(r.getBaslik())).append(", ")
                        .append(sqlMetni(r.getAciklama())).append(", ")
                        .append(sqlMetni(r.getAktiviteTuru() != null ? r.getAktiviteTuru().name() : "RUNNING")).append(", ")
                        .append(r.getMesafeKm() != null ? r.getMesafeKm() : "NULL").append(", ")
                        .append(r.getTahminiDakika() != null ? r.getTahminiDakika() : "NULL").append(", ")
                        .append(r.getYukseklikKazanci() != null ? r.getYukseklikKazanci() : "NULL").append(", ")
                        .append(sqlMetni(r.getBaslangicKonumAdi())).append(", ")
                        .append(sqlMetni(r.getBitisKonumAdi())).append(", ")
                        .append(r.getBaslangicLat() != null ? r.getBaslangicLat() : "NULL").append(", ")
                        .append(r.getBaslangicLng() != null ? r.getBaslangicLng() : "NULL").append(", ")
                        .append(r.getBitisLat() != null ? r.getBitisLat() : "NULL").append(", ")
                        .append(r.getBitisLng() != null ? r.getBitisLng() : "NULL").append(", ")
                        .append(sqlMetni(r.getRotaKoordinatlariJson())).append(", ")
                        .append(sqlMetni(r.getZorluk())).append(", ")
                        .append(sqlMetni(r.getOlusturanAdSoyad())).append(", ")
                        .append(sqlMetni(r.getOlusturanEtiket())).append(", ")
                        .append(sqlMetni(r.getOlusturanAvatarUrl())).append(", ")
                        .append(r.getOlusturulmaZamani() != null ? "'" + r.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()").append(", ")
                        .append(sqlMetni(r.getSilinmeZamani() != null ? r.getSilinmeZamani().format(TARIH_SAAT_BICIMI) : null))
                        .append(") ON DUPLICATE KEY UPDATE `title`=VALUES(`title`);\n");
            }
        }

        // 4. Postlar & Hikayeler (posts)
        List<Post> posts = postRepository.findAll();
        if (!posts.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 3. Gönderiler & Hikayeler (posts)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (Post p : posts) {
                Long kullaniciId = p.getKullanici() != null ? p.getKullanici().getId() : 1L;
                sb.append("INSERT INTO `posts` (`id`, `user_id`, `visibility`, `user_full_name`, `user_handle`, `user_avatar_url`, `activity_type`, `title`, `location`, `description`, `story`, `image_url`, `route_coordinates_json`, `distance_km`, `duration_minutes`, `elevation_gain`, `pace`, `step_count`, `avg_speed`, `max_speed`, `calories`, `like_count`, `liked_by_me`, `saved_count`, `saved_by_me`, `created_at`) VALUES (")
                        .append(p.getId()).append(", ")
                        .append(kullaniciId).append(", ")
                        .append(sqlMetni(p.getGorunurluk() != null ? p.getGorunurluk().name() : "PUBLIC")).append(", ")
                        .append(sqlMetni(p.getKullaniciAdSoyad())).append(", ")
                        .append(sqlMetni(p.getKullaniciEtiket())).append(", ")
                        .append(sqlMetni(p.getKullaniciAvatarUrl())).append(", ")
                        .append(sqlMetni(p.getAktiviteTuru() != null ? p.getAktiviteTuru().name() : "RUNNING")).append(", ")
                        .append(sqlMetni(p.getBaslik())).append(", ")
                        .append(sqlMetni(p.getKonum())).append(", ")
                        .append(sqlMetni(p.getAciklama())).append(", ")
                        .append(sqlMetni(p.getHikaye())).append(", ")
                        .append(sqlMetni(p.getGorselUrl())).append(", ")
                        .append(sqlMetni(p.getRotaKoordinatlariJson())).append(", ")
                        .append(p.getMesafeKm() != null ? p.getMesafeKm() : "NULL").append(", ")
                        .append(p.getSureDakika() != null ? p.getSureDakika() : "NULL").append(", ")
                        .append(p.getYukseklikKazanci() != null ? p.getYukseklikKazanci() : "NULL").append(", ")
                        .append(sqlMetni(p.getTempo())).append(", ")
                        .append(p.getAdimSayisi() != null ? p.getAdimSayisi() : "NULL").append(", ")
                        .append(sqlMetni(p.getOrtHiz())).append(", ")
                        .append(sqlMetni(p.getMaksHiz())).append(", ")
                        .append(p.getKalori() != null ? p.getKalori() : "NULL").append(", ")
                        .append(p.getBegeniSayisi() != null ? p.getBegeniSayisi() : 0).append(", ")
                        .append(Boolean.TRUE.equals(p.getBenBegendim()) ? 1 : 0).append(", ")
                        .append(p.getKaydedilmeSayisi() != null ? p.getKaydedilmeSayisi() : 0).append(", ")
                        .append(Boolean.TRUE.equals(p.getBenKaydettim()) ? 1 : 0).append(", ")
                        .append(p.getOlusturulmaZamani() != null ? "'" + p.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()")
                        .append(") ON DUPLICATE KEY UPDATE `title`=VALUES(`title`);\n");

                // Galeri resimleri
                if (p.getGaleriGorselleri() != null && !p.getGaleriGorselleri().isEmpty()) {
                    for (String gorsel : p.getGaleriGorselleri()) {
                        sb.append("INSERT INTO `post_gallery_images` (`post_id`, `image_url`) VALUES (")
                                .append(p.getId()).append(", ")
                                .append(sqlMetni(gorsel))
                                .append(");\n");
                    }
                }

                // Post katılımcıları
                if (p.getKatilimcilar() != null && !p.getKatilimcilar().isEmpty()) {
                    for (AktiviteKatilimcisi parca : p.getKatilimcilar()) {
                        sb.append("INSERT INTO `post_participants` (`post_id`, `full_name`, `username`, `avatar_url`) VALUES (")
                                .append(p.getId()).append(", ")
                                .append(sqlMetni(parca.getAdSoyad())).append(", ")
                                .append(sqlMetni(parca.getKullaniciAdi())).append(", ")
                                .append(sqlMetni(parca.getAvatarUrl()))
                                .append(");\n");
                    }
                }
            }
        }

        // 5. Tamamlanmış Aktiviteler (activities)
        List<Aktivite> aktiviteler = aktiviteRepository.findAll();
        if (!aktiviteler.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 4. Tamamlanmış Spor Aktiviteleri (activities)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (Aktivite a : aktiviteler) {
                Long kullaniciId = a.getKullanici() != null ? a.getKullanici().getId() : 1L;
                String rotaIdDegeri = a.getRota() != null ? a.getRota().getId().toString() : "NULL";
                String postIdDegeri = a.getPost() != null ? a.getPost().getId().toString() : "NULL";

                sb.append("INSERT INTO `activities` (`id`, `user_id`, `route_id`, `post_id`, `title`, `activity_type`, `distance_km`, `duration_minutes`, `duration_seconds`, `elevation_gain`, `pace`, `avg_speed`, `max_speed`, `calories`, `step_count`, `route_coordinates_json`, `started_at`, `completed_at`, `is_shared_as_post`, `created_at`) VALUES (")
                        .append(a.getId()).append(", ")
                        .append(kullaniciId).append(", ")
                        .append(rotaIdDegeri).append(", ")
                        .append(postIdDegeri).append(", ")
                        .append(sqlMetni(a.getBaslik())).append(", ")
                        .append(sqlMetni(a.getAktiviteTuru() != null ? a.getAktiviteTuru().name() : "RUNNING")).append(", ")
                        .append(a.getMesafeKm() != null ? a.getMesafeKm() : "NULL").append(", ")
                        .append(a.getSureDakika() != null ? a.getSureDakika() : "NULL").append(", ")
                        .append(a.getSureSaniye() != null ? a.getSureSaniye() : "NULL").append(", ")
                        .append(a.getYukseklikKazanci() != null ? a.getYukseklikKazanci() : "NULL").append(", ")
                        .append(sqlMetni(a.getTempo())).append(", ")
                        .append(sqlMetni(a.getOrtHiz())).append(", ")
                        .append(sqlMetni(a.getMaksHiz())).append(", ")
                        .append(a.getKalori() != null ? a.getKalori() : "NULL").append(", ")
                        .append(a.getAdimSayisi() != null ? a.getAdimSayisi() : "NULL").append(", ")
                        .append(sqlMetni(a.getRotaKoordinatlariJson())).append(", ")
                        .append(a.getBaslamaZamani() != null ? "'" + a.getBaslamaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()").append(", ")
                        .append(a.getTamamlanmaZamani() != null ? "'" + a.getTamamlanmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()").append(", ")
                        .append(Boolean.TRUE.equals(a.getPostOlarakPaylasildi()) ? 1 : 0).append(", ")
                        .append(a.getOlusturulmaZamani() != null ? "'" + a.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()")
                        .append(") ON DUPLICATE KEY UPDATE `title`=VALUES(`title`);\n");
            }
        }

        // 6. Takip İlişkileri (follows)
        List<Takip> takipler = takipRepository.findAll();
        if (!takipler.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 5. Takipçi İlişkileri (follows)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (Takip f : takipler) {
                sb.append("INSERT INTO `follows` (`id`, `follower_id`, `following_id`, `created_at`) VALUES (")
                        .append(f.getId()).append(", ")
                        .append(f.getTakipci().getId()).append(", ")
                        .append(f.getTakipEdilen().getId()).append(", ")
                        .append(f.getOlusturulmaZamani() != null ? "'" + f.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()")
                        .append(") ON DUPLICATE KEY UPDATE `follower_id`=VALUES(`follower_id`);\n");
            }
        }

        for (Engelleme e : engellemeRepository.findAll()) {
            sb.append("INSERT INTO `user_blocks` (`id`, `blocker_id`, `blocked_id`, `created_at`) VALUES (")
                    .append(e.getId()).append(", ").append(e.getEngelleyen().getId()).append(", ").append(e.getEngellenen().getId())
                    .append(", '").append(e.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI)).append("');\n");
        }
        for (Sikayet s : sikayetRepository.findAll()) {
            sb.append("INSERT INTO `reports` (`id`, `reporter_id`, `reported_user_id`, `target_type`, `target_id`, `reason`, `description`, `content_snapshot`, `status`, `created_at`, `resolved_at`) VALUES (")
                    .append(s.getId()).append(", ").append(s.getSikayetEden().getId()).append(", ").append(s.getSikayetEdilen().getId())
                    .append(", '").append(s.getTur()).append("', ").append(s.getHedefId()).append(", '").append(s.getNeden()).append("', ")
                    .append(sqlMetni(s.getAciklama())).append(", ").append(sqlMetni(s.getIcerikMetni())).append(", '").append(s.getDurum())
                    .append("', '").append(s.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI)).append("', ")
                    .append(s.getSonuclanmaZamani() != null ? "'" + s.getSonuclanmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NULL").append(");\n");
        }

        // 7. Yorumlar (comments)
        List<Yorum> yorumlar = yorumRepository.findAll();
        if (!yorumlar.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 6. Yorumlar (comments)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (Yorum c : yorumlar) {
                Long postId = c.getPost() != null ? c.getPost().getId() : 1L;
                Long kullaniciId = c.getKullanici() != null ? c.getKullanici().getId() : 1L;
                sb.append("INSERT INTO `comments` (`id`, `post_id`, `user_id`, `user_full_name`, `user_avatar_url`, `content`, `created_at`) VALUES (")
                        .append(c.getId()).append(", ")
                        .append(postId).append(", ")
                        .append(kullaniciId).append(", ")
                        .append(sqlMetni(c.getKullaniciAdSoyad())).append(", ")
                        .append(sqlMetni(c.getKullaniciAvatarUrl())).append(", ")
                        .append(sqlMetni(c.getIcerik())).append(", ")
                        .append(c.getOlusturulmaZamani() != null ? "'" + c.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()")
                        .append(") ON DUPLICATE KEY UPDATE `content`=VALUES(`content`);\n");
            }
        }

        // 8. Grup Etkinlikleri (group_events)
        List<GrupEtkinligi> etkinlikler = grupEtkinligiRepository.findAll();
        if (!etkinlikler.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 7. Grup Etkinlikleri (group_events)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (GrupEtkinligi e : etkinlikler) {
                Long rotaId = e.getRota() != null ? e.getRota().getId() : 1L;
                Long organizatorId = e.getOrganizator() != null ? e.getOrganizator().getId() : 1L;
                sb.append("INSERT INTO `group_events` (`id`, `route_id`, `organizer_id`, `title`, `event_date`, `event_time`, `meeting_point`, `long_description`, `activity_type`, `difficulty`, `organizer_full_name`, `organizer_handle`, `organizer_avatar_url`, `min_participants`, `group_ready_at`, `created_at`) VALUES (")
                        .append(e.getId()).append(", ")
                        .append(rotaId).append(", ")
                        .append(organizatorId).append(", ")
                        .append(sqlMetni(e.getBaslik())).append(", ")
                        .append(e.getEtkinlikTarihi() != null ? "'" + e.getEtkinlikTarihi().format(TARIH_BICIMI) + "'" : "CURDATE()").append(", ")
                        .append(e.getEtkinlikSaati() != null ? "'" + e.getEtkinlikSaati().format(SAAT_BICIMI) + "'" : "'09:00:00'").append(", ")
                        .append(sqlMetni(e.getBulusmaNoktasi())).append(", ")
                        .append(sqlMetni(e.getUzunAciklama())).append(", ")
                        .append(sqlMetni(e.getAktiviteTuru() != null ? e.getAktiviteTuru().name() : "RUNNING")).append(", ")
                        .append(sqlMetni(e.getZorluk())).append(", ")
                        .append(sqlMetni(e.getOrganizatorAdSoyad())).append(", ")
                        .append(sqlMetni(e.getOrganizatorEtiket())).append(", ")
                        .append(sqlMetni(e.getOrganizatorAvatarUrl())).append(", ")
                        .append(e.getKisiSarti() != null ? e.getKisiSarti() : "NULL").append(", ")
                        .append(e.getGrupTamamlanmaZamani() != null ? "'" + e.getGrupTamamlanmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NULL").append(", ")
                        .append(e.getOlusturulmaZamani() != null ? "'" + e.getOlusturulmaZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()")
                        .append(") ON DUPLICATE KEY UPDATE `title`=VALUES(`title`);\n");

                // Etkinlik katılımcıları
                if (e.getKatilimcilar() != null && !e.getKatilimcilar().isEmpty()) {
                    for (AktiviteKatilimcisi ep : e.getKatilimcilar()) {
                        sb.append("INSERT INTO `event_participants` (`event_id`, `full_name`, `username`, `avatar_url`) VALUES (")
                                .append(e.getId()).append(", ")
                                .append(sqlMetni(ep.getAdSoyad())).append(", ")
                                .append(sqlMetni(ep.getKullaniciAdi())).append(", ")
                                .append(sqlMetni(ep.getAvatarUrl()))
                                .append(");\n");
                    }
                }
            }
        }

        // 9. Sohbet Mesajları (chat_messages)
        List<ChatMesaji> chatMesajlari = chatMesajiRepository.findAll();
        if (!chatMesajlari.isEmpty()) {
            sb.append("\n-- ------------------------------------------------------------------------------\n");
            sb.append("-- 8. Grup Sohbet Mesajları (chat_messages)\n");
            sb.append("-- ------------------------------------------------------------------------------\n");
            for (ChatMesaji cm : chatMesajlari) {
                Long etkinlikId = cm.getGrupEtkinligi() != null ? cm.getGrupEtkinligi().getId() : 1L;
                Long gonderenId = cm.getGonderen() != null ? cm.getGonderen().getId() : 1L;
                sb.append("INSERT INTO `chat_messages` (`id`, `event_id`, `sender_id`, `sender_full_name`, `sender_handle`, `sender_avatar_url`, `content`, `sent_at`, `is_system_message`) VALUES (")
                        .append(cm.getId()).append(", ")
                        .append(etkinlikId).append(", ")
                        .append(gonderenId).append(", ")
                        .append(sqlMetni(cm.getGonderenAdSoyad())).append(", ")
                        .append(sqlMetni(cm.getGonderenEtiket())).append(", ")
                        .append(sqlMetni(cm.getGonderenAvatarUrl())).append(", ")
                        .append(sqlMetni(cm.getIcerik())).append(", ")
                        .append(cm.getGonderilmeZamani() != null ? "'" + cm.getGonderilmeZamani().format(TARIH_SAAT_BICIMI) + "'" : "NOW()").append(", ")
                        .append(Boolean.TRUE.equals(cm.getSistemMesajiMi()) ? 1 : 0)
                        .append(") ON DUPLICATE KEY UPDATE `content`=VALUES(`content`);\n");
            }
        }

        sb.append("\nSET FOREIGN_KEY_CHECKS = 1;\n");
        sb.append("-- ==============================================================================\n");
        sb.append("-- Aktarım Tamamlandı!\n");
        sb.append("-- ==============================================================================\n");

        return sb.toString();
    }

    public void dokumuDosyayaKaydet(String dosyaYolu) {
        String sql = sqlDokumuUret();
        try {
            Path yol = Paths.get(dosyaYolu);
            Files.writeString(yol, sql);
            log.info("MySQL dump başarıyla kaydedildi: {}", dosyaYolu);
        } catch (IOException ex) {
            log.error("MySQL dump kaydedilirken hata:", ex);
        }
    }

    private String sqlMetni(String deger) {
        if (deger == null) return "NULL";
        return "'" + deger.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    private void tabloTanimlariniEkle(StringBuilder sb) {
        sb.append("-- Tabloların Hazırlanması\n");
        sb.append("DROP TABLE IF EXISTS `chat_messages`;\n");
        sb.append("DROP TABLE IF EXISTS `event_participants`;\n");
        sb.append("DROP TABLE IF EXISTS `group_events`;\n");
        sb.append("DROP TABLE IF EXISTS `comments`;\n");
        sb.append("DROP TABLE IF EXISTS `follows`;\n");
        sb.append("DROP TABLE IF EXISTS `user_blocks`;\n");
        sb.append("DROP TABLE IF EXISTS `reports`;\n");
        sb.append("DROP TABLE IF EXISTS `post_likes`;\n");
        sb.append("DROP TABLE IF EXISTS `activities`;\n");
        sb.append("DROP TABLE IF EXISTS `post_participants`;\n");
        sb.append("DROP TABLE IF EXISTS `post_gallery_images`;\n");
        sb.append("DROP TABLE IF EXISTS `posts`;\n");
        sb.append("DROP TABLE IF EXISTS `routes`;\n");
        sb.append("DROP TABLE IF EXISTS `premium_payments`;\n");
        sb.append("DROP TABLE IF EXISTS `premium_orders`;\n");
        sb.append("DROP TABLE IF EXISTS `users`;\n\n");

        // users
        sb.append("CREATE TABLE `users` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `username` VARCHAR(100) NOT NULL UNIQUE,\n")
                .append("  `full_name` VARCHAR(150) NOT NULL,\n")
                .append("  `email` VARCHAR(150) UNIQUE,\n")
                .append("  `password` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `bio` TEXT,\n")
                .append("  `location` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `role` VARCHAR(50) DEFAULT 'USER',\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  `premium_until` DATETIME DEFAULT NULL,\n")
                .append("  `profile_theme` VARCHAR(30) DEFAULT NULL,\n")
                .append("  `suspended_at` DATETIME DEFAULT NULL,\n")
                .append("  `email_unverified` BIT(1) DEFAULT NULL,\n")
                .append("  `terms_accepted_at` DATETIME DEFAULT NULL,\n")
                .append("  `terms_version` VARCHAR(20) DEFAULT NULL,\n")
                .append("  `activity_visibility` VARCHAR(30) DEFAULT NULL,\n")
                .append("  `planned_events_visibility` VARCHAR(30) DEFAULT NULL,\n")
                .append("  `completed_events_visibility` VARCHAR(30) DEFAULT NULL,\n")
                .append("  `routes_visibility` VARCHAR(30) DEFAULT NULL,\n")
                .append("  `statistics_visibility` VARCHAR(30) DEFAULT NULL,\n")
                .append("  PRIMARY KEY (`id`)\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // premium_orders
        sb.append("CREATE TABLE `premium_orders` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `user_id` BIGINT NOT NULL,\n")
                .append("  `order_no` VARCHAR(36) NOT NULL UNIQUE,\n")
                .append("  `iyzico_token` VARCHAR(255) UNIQUE,\n")
                .append("  `iyzico_payment_id` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `amount` DECIMAL(10,2) NOT NULL,\n")
                .append("  `status` VARCHAR(20) NOT NULL,\n")
                .append("  `is_test` BIT(1) NOT NULL,\n")
                .append("  `created_at` DATETIME NOT NULL,\n")
                .append("  `paid_at` DATETIME DEFAULT NULL,\n")
                .append("  `valid_until` DATETIME DEFAULT NULL,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  CONSTRAINT `fk_premium_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // routes
        sb.append("CREATE TABLE `routes` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `user_id` BIGINT DEFAULT NULL,\n")
                .append("  `title` VARCHAR(255) NOT NULL,\n")
                .append("  `description` TEXT,\n")
                .append("  `activity_type` VARCHAR(50) NOT NULL,\n")
                .append("  `distance_km` DOUBLE DEFAULT NULL,\n")
                .append("  `estimated_minutes` INT DEFAULT NULL,\n")
                .append("  `elevation_gain` INT DEFAULT NULL,\n")
                .append("  `start_location_name` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `end_location_name` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `start_lat` DOUBLE DEFAULT NULL,\n")
                .append("  `start_lng` DOUBLE DEFAULT NULL,\n")
                .append("  `end_lat` DOUBLE DEFAULT NULL,\n")
                .append("  `end_lng` DOUBLE DEFAULT NULL,\n")
                .append("  `route_coordinates_json` MEDIUMTEXT,\n")
                .append("  `difficulty` VARCHAR(50) DEFAULT 'Orta',\n")
                .append("  `creator_full_name` VARCHAR(150) DEFAULT 'Ramazan',\n")
                .append("  `creator_handle` VARCHAR(100) DEFAULT '@ramazan',\n")
                .append("  `creator_avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  `deleted_at` DATETIME DEFAULT NULL,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_route_user` (`user_id`),\n")
                .append("  CONSTRAINT `fk_route_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // posts
        sb.append("CREATE TABLE `posts` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `user_id` BIGINT DEFAULT NULL,\n")
                .append("  `visibility` VARCHAR(50) DEFAULT 'PUBLIC',\n")
                .append("  `user_full_name` VARCHAR(150) NOT NULL,\n")
                .append("  `user_handle` VARCHAR(100) DEFAULT NULL,\n")
                .append("  `user_avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `activity_type` VARCHAR(50) NOT NULL,\n")
                .append("  `title` VARCHAR(255) NOT NULL,\n")
                .append("  `location` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `description` TEXT,\n")
                .append("  `story` TEXT,\n")
                .append("  `image_url` TEXT,\n")
                .append("  `route_coordinates_json` MEDIUMTEXT,\n")
                .append("  `distance_km` DOUBLE DEFAULT NULL,\n")
                .append("  `duration_minutes` INT DEFAULT NULL,\n")
                .append("  `elevation_gain` INT DEFAULT NULL,\n")
                .append("  `pace` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `step_count` INT DEFAULT NULL,\n")
                .append("  `avg_speed` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `max_speed` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `calories` INT DEFAULT NULL,\n")
                .append("  `like_count` INT DEFAULT 0,\n")
                .append("  `liked_by_me` BOOLEAN DEFAULT FALSE,\n")
                .append("  `saved_count` INT DEFAULT 0,\n")
                .append("  `saved_by_me` BOOLEAN DEFAULT FALSE,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_post_user` (`user_id`),\n")
                .append("  CONSTRAINT `fk_post_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // post_gallery_images
        sb.append("CREATE TABLE `post_gallery_images` (\n")
                .append("  `post_id` BIGINT NOT NULL,\n")
                .append("  `image_url` TEXT NOT NULL,\n")
                .append("  KEY `fk_post_gallery` (`post_id`),\n")
                .append("  CONSTRAINT `fk_post_gallery` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // post_participants
        sb.append("CREATE TABLE `post_participants` (\n")
                .append("  `post_id` BIGINT NOT NULL,\n")
                .append("  `full_name` VARCHAR(150) DEFAULT NULL,\n")
                .append("  `username` VARCHAR(100) DEFAULT NULL,\n")
                .append("  `avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  KEY `fk_post_participants` (`post_id`),\n")
                .append("  CONSTRAINT `fk_post_participants` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // activities
        sb.append("CREATE TABLE `activities` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `user_id` BIGINT NOT NULL,\n")
                .append("  `route_id` BIGINT DEFAULT NULL,\n")
                .append("  `post_id` BIGINT DEFAULT NULL,\n")
                .append("  `title` VARCHAR(255) NOT NULL,\n")
                .append("  `activity_type` VARCHAR(50) NOT NULL,\n")
                .append("  `distance_km` DOUBLE DEFAULT NULL,\n")
                .append("  `duration_minutes` INT DEFAULT NULL,\n")
                .append("  `duration_seconds` INT DEFAULT NULL,\n")
                .append("  `elevation_gain` INT DEFAULT NULL,\n")
                .append("  `pace` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `avg_speed` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `max_speed` VARCHAR(50) DEFAULT NULL,\n")
                .append("  `calories` INT DEFAULT NULL,\n")
                .append("  `step_count` INT DEFAULT NULL,\n")
                .append("  `route_coordinates_json` MEDIUMTEXT,\n")
                .append("  `started_at` DATETIME DEFAULT NULL,\n")
                .append("  `completed_at` DATETIME DEFAULT NULL,\n")
                .append("  `is_shared_as_post` BOOLEAN DEFAULT FALSE,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_act_user` (`user_id`),\n")
                .append("  KEY `fk_act_route` (`route_id`),\n")
                .append("  KEY `fk_act_post` (`post_id`),\n")
                .append("  CONSTRAINT `fk_act_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_act_route` FOREIGN KEY (`route_id`) REFERENCES `routes` (`id`) ON DELETE SET NULL,\n")
                .append("  CONSTRAINT `fk_act_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE SET NULL\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // post_likes
        sb.append("CREATE TABLE `post_likes` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `user_id` BIGINT NOT NULL,\n")
                .append("  `post_id` BIGINT NOT NULL,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  UNIQUE KEY `uk_user_post_like` (`user_id`, `post_id`),\n")
                .append("  KEY `fk_like_user` (`user_id`),\n")
                .append("  KEY `fk_like_post` (`post_id`),\n")
                .append("  CONSTRAINT `fk_like_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_like_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // follows
        sb.append("CREATE TABLE `follows` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `follower_id` BIGINT NOT NULL,\n")
                .append("  `following_id` BIGINT NOT NULL,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  UNIQUE KEY `uk_follower_following` (`follower_id`, `following_id`),\n")
                .append("  KEY `fk_follow_follower` (`follower_id`),\n")
                .append("  KEY `fk_follow_following` (`following_id`),\n")
                .append("  CONSTRAINT `fk_follow_follower` FOREIGN KEY (`follower_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_follow_following` FOREIGN KEY (`following_id`) REFERENCES `users` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // user_blocks
        sb.append("CREATE TABLE `user_blocks` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `blocker_id` BIGINT NOT NULL,\n")
                .append("  `blocked_id` BIGINT NOT NULL,\n")
                .append("  `created_at` DATETIME NOT NULL,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  UNIQUE KEY `uk_blocker_blocked` (`blocker_id`, `blocked_id`),\n")
                .append("  CONSTRAINT `fk_block_blocker` FOREIGN KEY (`blocker_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_block_blocked` FOREIGN KEY (`blocked_id`) REFERENCES `users` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // reports
        sb.append("CREATE TABLE `reports` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `reporter_id` BIGINT NOT NULL,\n")
                .append("  `reported_user_id` BIGINT NOT NULL,\n")
                .append("  `target_type` VARCHAR(20) NOT NULL,\n")
                .append("  `target_id` BIGINT NOT NULL,\n")
                .append("  `reason` VARCHAR(20) NOT NULL,\n")
                .append("  `description` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `content_snapshot` TEXT,\n")
                .append("  `status` VARCHAR(20) NOT NULL,\n")
                .append("  `created_at` DATETIME NOT NULL,\n")
                .append("  `resolved_at` DATETIME DEFAULT NULL,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `idx_reports_status` (`status`, `created_at`),\n")
                .append("  KEY `idx_reports_target` (`target_type`, `target_id`),\n")
                .append("  CONSTRAINT `fk_report_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_report_reported` FOREIGN KEY (`reported_user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // comments
        sb.append("CREATE TABLE `comments` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `post_id` BIGINT NOT NULL,\n")
                .append("  `user_id` BIGINT DEFAULT NULL,\n")
                .append("  `user_full_name` VARCHAR(150) NOT NULL,\n")
                .append("  `user_avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `content` VARCHAR(1000) NOT NULL,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_comment_post` (`post_id`),\n")
                .append("  KEY `fk_comment_user` (`user_id`),\n")
                .append("  CONSTRAINT `fk_comment_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_comment_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // group_events
        sb.append("CREATE TABLE `group_events` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `route_id` BIGINT NOT NULL,\n")
                .append("  `organizer_id` BIGINT DEFAULT NULL,\n")
                .append("  `title` VARCHAR(255) NOT NULL,\n")
                .append("  `event_date` DATE DEFAULT NULL,\n")
                .append("  `event_time` TIME DEFAULT NULL,\n")
                .append("  `meeting_point` VARCHAR(255) DEFAULT NULL,\n")
                .append("  `long_description` TEXT,\n")
                .append("  `activity_type` VARCHAR(50) NOT NULL,\n")
                .append("  `difficulty` VARCHAR(50) DEFAULT 'Orta',\n")
                .append("  `organizer_full_name` VARCHAR(150) DEFAULT 'Ramazan',\n")
                .append("  `organizer_handle` VARCHAR(100) DEFAULT '@ramazan',\n")
                .append("  `organizer_avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `min_participants` INT DEFAULT NULL,\n")
                .append("  `group_ready_at` DATETIME DEFAULT NULL,\n")
                .append("  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_event_route` (`route_id`),\n")
                .append("  KEY `fk_event_organizer` (`organizer_id`),\n")
                .append("  CONSTRAINT `fk_event_route` FOREIGN KEY (`route_id`) REFERENCES `routes` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_event_organizer` FOREIGN KEY (`organizer_id`) REFERENCES `users` (`id`) ON DELETE SET NULL\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // event_participants
        sb.append("CREATE TABLE `event_participants` (\n")
                .append("  `event_id` BIGINT NOT NULL,\n")
                .append("  `full_name` VARCHAR(150) DEFAULT NULL,\n")
                .append("  `username` VARCHAR(100) DEFAULT NULL,\n")
                .append("  `avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  KEY `fk_event_participants` (`event_id`),\n")
                .append("  CONSTRAINT `fk_event_participants` FOREIGN KEY (`event_id`) REFERENCES `group_events` (`id`) ON DELETE CASCADE\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");

        // chat_messages
        sb.append("CREATE TABLE `chat_messages` (\n")
                .append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n")
                .append("  `event_id` BIGINT NOT NULL,\n")
                .append("  `sender_id` BIGINT DEFAULT NULL,\n")
                .append("  `sender_full_name` VARCHAR(150) NOT NULL,\n")
                .append("  `sender_handle` VARCHAR(100) DEFAULT NULL,\n")
                .append("  `sender_avatar_url` VARCHAR(500) DEFAULT NULL,\n")
                .append("  `content` TEXT NOT NULL,\n")
                .append("  `sent_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n")
                .append("  `is_system_message` BOOLEAN DEFAULT FALSE,\n")
                .append("  PRIMARY KEY (`id`),\n")
                .append("  KEY `fk_chat_event` (`event_id`),\n")
                .append("  KEY `fk_chat_sender` (`sender_id`),\n")
                .append("  CONSTRAINT `fk_chat_event` FOREIGN KEY (`event_id`) REFERENCES `group_events` (`id`) ON DELETE CASCADE,\n")
                .append("  CONSTRAINT `fk_chat_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE SET NULL\n")
                .append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;\n\n");
    }
}
