-- ==============================================================================
-- KeepUp - MySQL İlişkisel Veritabanı Kurulum ve Veri Aktarım Scripti (UTF-8)
-- Oluşturulma: 2026-11-21
-- Mimari: Strava / Komoot Tipi İlişkisel Tablo Modeli (12 Tablo, Foreign Keys & Object Storage)
-- ==============================================================================

CREATE DATABASE IF NOT EXISTS `keepup_db`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE `keepup_db`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ------------------------------------------------------------------------------
-- 1. TABLO: users (Kullanıcılar & Sporcu Hesapları)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `users`;
CREATE TABLE `users` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(100) NOT NULL UNIQUE,
  `full_name` VARCHAR(150) NOT NULL,
  `email` VARCHAR(150) NOT NULL UNIQUE,
  `password` VARCHAR(255) NOT NULL,
  `avatar_url` VARCHAR(500) DEFAULT NULL,
  `bio` TEXT DEFAULT NULL,
  `location` VARCHAR(150) DEFAULT NULL,
  `role` VARCHAR(50) DEFAULT 'USER',
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_username` (`username`),
  KEY `idx_user_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 2. TABLO: routes (Planlanan & Kayıtlı Rotalar)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `routes`;
CREATE TABLE `routes` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT DEFAULT NULL,
  `title` VARCHAR(255) NOT NULL,
  `description` TEXT,
  `activity_type` VARCHAR(50) NOT NULL,
  `distance_km` DOUBLE DEFAULT NULL,
  `estimated_minutes` INT DEFAULT NULL,
  `elevation_gain` INT DEFAULT NULL,
  `start_location_name` VARCHAR(255) DEFAULT NULL,
  `end_location_name` VARCHAR(255) DEFAULT NULL,
  `start_lat` DOUBLE DEFAULT NULL,
  `start_lng` DOUBLE DEFAULT NULL,
  `end_lat` DOUBLE DEFAULT NULL,
  `end_lng` DOUBLE DEFAULT NULL,
  `route_coordinates_json` TEXT,
  `difficulty` VARCHAR(50) DEFAULT 'Orta',
  `creator_full_name` VARCHAR(150) DEFAULT 'Ramazan',
  `creator_handle` VARCHAR(100) DEFAULT '@ramazan',
  `creator_avatar_url` VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_route_user` (`user_id`),
  CONSTRAINT `fk_route_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 3. TABLO: posts (Sosyal Akış Gönderileri & Fotoğraflı Hikayeler)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `posts`;
CREATE TABLE `posts` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT DEFAULT NULL,
  `visibility` VARCHAR(30) DEFAULT 'PUBLIC',
  `activity_type` VARCHAR(50) NOT NULL,
  `title` VARCHAR(255) NOT NULL,
  `location` VARCHAR(255) DEFAULT NULL,
  `description` TEXT,
  `story` TEXT,
  `image_url` TEXT,
  `route_coordinates_json` TEXT,
  `distance_km` DOUBLE DEFAULT NULL,
  `duration_minutes` INT DEFAULT NULL,
  `elevation_gain` INT DEFAULT NULL,
  `pace` VARCHAR(50) DEFAULT NULL,
  `step_count` INT DEFAULT NULL,
  `avg_speed` VARCHAR(50) DEFAULT NULL,
  `max_speed` VARCHAR(50) DEFAULT NULL,
  `calories` INT DEFAULT NULL,
  `like_count` INT DEFAULT 0,
  `liked_by_me` BOOLEAN DEFAULT FALSE,
  `saved_count` INT DEFAULT 0,
  `saved_by_me` BOOLEAN DEFAULT FALSE,
  `user_full_name` VARCHAR(150) DEFAULT NULL,
  `user_handle` VARCHAR(100) DEFAULT NULL,
  `user_avatar_url` VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_post_user` (`user_id`),
  KEY `idx_post_visibility` (`visibility`),
  CONSTRAINT `fk_post_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 4. TABLO: post_gallery_images (Object Storage / Uploads Görsel Linkleri)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `post_gallery_images`;
CREATE TABLE `post_gallery_images` (
  `post_id` BIGINT NOT NULL,
  `image_url` TEXT NOT NULL,
  KEY `fk_post_gallery` (`post_id`),
  CONSTRAINT `fk_post_gallery` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 5. TABLO: post_participants (Aktiviteyi Birlikte Tamamlayan Kişiler)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `post_participants`;
CREATE TABLE `post_participants` (
  `post_id` BIGINT NOT NULL,
  `full_name` VARCHAR(150) DEFAULT NULL,
  `username` VARCHAR(100) DEFAULT NULL,
  `avatar_url` VARCHAR(500) DEFAULT NULL,
  KEY `fk_post_participants` (`post_id`),
  CONSTRAINT `fk_post_participants` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 6. TABLO: activities (Biten Gerçek Antrenman / Telemetri Kayıtları)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `activities`;
CREATE TABLE `activities` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `route_id` BIGINT DEFAULT NULL,
  `post_id` BIGINT DEFAULT NULL,
  `title` VARCHAR(255) NOT NULL,
  `activity_type` VARCHAR(50) NOT NULL,
  `distance_km` DOUBLE DEFAULT 0,
  `duration_minutes` INT DEFAULT 0,
  `elevation_gain` INT DEFAULT 0,
  `step_count` INT DEFAULT 0,
  `pace` VARCHAR(50) DEFAULT NULL,
  `avg_speed` VARCHAR(50) DEFAULT NULL,
  `max_speed` VARCHAR(50) DEFAULT NULL,
  `calories` INT DEFAULT 0,
  `recorded_track_json` TEXT,
  `completed_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_activity_user` (`user_id`),
  KEY `fk_activity_route` (`route_id`),
  KEY `fk_activity_post` (`post_id`),
  CONSTRAINT `fk_activity_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_activity_route` FOREIGN KEY (`route_id`) REFERENCES `routes` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_activity_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 7. TABLO: post_likes (Kullanıcı - Post Beğeni İlişki Tablosu)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `post_likes`;
CREATE TABLE `post_likes` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `post_id` BIGINT NOT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_post_like` (`user_id`, `post_id`),
  KEY `fk_like_user` (`user_id`),
  KEY `fk_like_post` (`post_id`),
  CONSTRAINT `fk_like_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_like_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 8. TABLO: follows (Kullanıcı Takipleşme Tablosu)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `follows`;
CREATE TABLE `follows` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `follower_id` BIGINT NOT NULL,
  `following_id` BIGINT NOT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_follower_following` (`follower_id`, `following_id`),
  KEY `fk_follow_follower` (`follower_id`),
  KEY `fk_follow_following` (`following_id`),
  CONSTRAINT `fk_follow_follower` FOREIGN KEY (`follower_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_follow_following` FOREIGN KEY (`following_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 9. TABLO: comments (Post Yorumları)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `comments`;
CREATE TABLE `comments` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `post_id` BIGINT NOT NULL,
  `user_id` BIGINT DEFAULT NULL,
  `user_full_name` VARCHAR(150) NOT NULL,
  `user_avatar_url` VARCHAR(500) DEFAULT NULL,
  `content` VARCHAR(1000) NOT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_comment_post` (`post_id`),
  KEY `fk_comment_user` (`user_id`),
  CONSTRAINT `fk_comment_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_comment_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 10. TABLO: group_events (Topluluk Etkinlikleri & Paylaşılan Rotalar)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `group_events`;
CREATE TABLE `group_events` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `route_id` BIGINT NOT NULL,
  `organizer_id` BIGINT DEFAULT NULL,
  `title` VARCHAR(255) NOT NULL,
  `event_date` DATE DEFAULT NULL,
  `event_time` TIME DEFAULT NULL,
  `meeting_point` VARCHAR(255) DEFAULT NULL,
  `long_description` TEXT,
  `activity_type` VARCHAR(50) NOT NULL,
  `difficulty` VARCHAR(50) DEFAULT 'Orta',
  `organizer_full_name` VARCHAR(150) DEFAULT 'Ramazan',
  `organizer_handle` VARCHAR(100) DEFAULT '@ramazan',
  `organizer_avatar_url` VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_event_route` (`route_id`),
  KEY `fk_event_organizer` (`organizer_id`),
  CONSTRAINT `fk_event_route` FOREIGN KEY (`route_id`) REFERENCES `routes` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_event_organizer` FOREIGN KEY (`organizer_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 11. TABLO: event_participants (Etkinlik Katılımcıları)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `event_participants`;
CREATE TABLE `event_participants` (
  `event_id` BIGINT NOT NULL,
  `full_name` VARCHAR(150) DEFAULT NULL,
  `username` VARCHAR(100) DEFAULT NULL,
  `avatar_url` VARCHAR(500) DEFAULT NULL,
  KEY `fk_event_participants` (`event_id`),
  CONSTRAINT `fk_event_participants` FOREIGN KEY (`event_id`) REFERENCES `group_events` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ------------------------------------------------------------------------------
-- 12. TABLO: chat_messages (Grup Sohbet Mesajları)
-- ------------------------------------------------------------------------------
DROP TABLE IF EXISTS `chat_messages`;
CREATE TABLE `chat_messages` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `event_id` BIGINT NOT NULL,
  `sender_id` BIGINT DEFAULT NULL,
  `sender_full_name` VARCHAR(150) NOT NULL,
  `sender_handle` VARCHAR(100) DEFAULT NULL,
  `sender_avatar_url` VARCHAR(500) DEFAULT NULL,
  `content` TEXT NOT NULL,
  `sent_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `is_system_message` BOOLEAN DEFAULT FALSE,
  PRIMARY KEY (`id`),
  KEY `fk_chat_event` (`event_id`),
  KEY `fk_chat_sender` (`sender_id`),
  CONSTRAINT `fk_chat_event` FOREIGN KEY (`event_id`) REFERENCES `group_events` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chat_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;


-- ==============================================================================
-- ÖRNEK VERİ AKTARIMI (Relational Mock Data)
-- ==============================================================================

-- 1. Kullanıcılar
INSERT INTO `users` (`id`, `username`, `full_name`, `email`, `password`, `avatar_url`, `bio`, `location`, `role`, `created_at`) VALUES
(1, 'ramazan', 'Ramazan', 'ramazan@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', 'Doğa tutkunu patika koşucusu ve bisikletçi 🌲🏃‍♂️🚲', 'İstanbul, Türkiye', 'USER', NOW() - INTERVAL 30 DAY),
(2, 'kanor_dogada', 'Kanor Nonitia', 'kanor@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150&auto=format&fit=crop&q=80', 'Dağ bisikleti aşığı. Zirveleri keşfediyorum 🚵‍♀️⛰️', 'İstanbul, Türkiye', 'USER', NOW() - INTERVAL 25 DAY),
(3, 'buraky', 'Burak Yıldız', 'burak@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80', 'Trekking, kampçılık ve doğa fotoğrafçılığı 📸🏕️', 'Bursa, Türkiye', 'USER', NOW() - INTERVAL 20 DAY),
(4, 'selin_runs', 'Selin Kaya', 'selin@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&auto=format&fit=crop&q=80', 'Yarı maraton hazırlığı ve sabah koşuları 👟⏱️', 'İzmir, Türkiye', 'USER', NOW() - INTERVAL 15 DAY),
(5, 'mertc', 'Mert Çelik', 'mert@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150&auto=format&fit=crop&q=80', 'Hafta sonu yürüyüşçüsü ve doğa kaşifi 🌲', 'İstanbul, Türkiye', 'USER', NOW() - INTERVAL 10 DAY),
(6, 'gizem_k', 'Gizem Karaca', 'gizem@keepup.local', '$2a$10$w0u3r8i9q0e8y7t6r5e4w3q2a1s0d9f8g7h6j5k4l3z2x1c0v9b8n', 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150&auto=format&fit=crop&q=80', 'Grup koşuları ve kardiyo seansları ✨🏃‍♀️', 'Ankara, Türkiye', 'USER', NOW() - INTERVAL 5 DAY);

-- 2. Rotalar
INSERT INTO `routes` (`id`, `user_id`, `title`, `description`, `activity_type`, `distance_km`, `estimated_minutes`, `elevation_gain`, `start_location_name`, `end_location_name`, `start_lat`, `start_lng`, `end_lat`, `end_lng`, `route_coordinates_json`, `difficulty`, `creator_full_name`, `creator_handle`, `creator_avatar_url`, `created_at`) VALUES
(1, 1, 'Hafta Sonu Belgrad Ormanı Koşusu', 'Belgrad Ormanı Neşet Suyu etrafında gölet manzaralı dairesel 12K patika rotası.', 'RUNNING', 12.4, 65, 185, 'Neşet Suyu Otoparkı', 'Neşet Suyu Otoparkı', 41.1850, 28.9850, 41.1850, 28.9850, '[[41.1850, 28.9850], [41.1910, 28.9890], [41.1960, 28.9950], [41.1980, 29.0020], [41.1920, 29.0080], [41.1860, 29.0050], [41.1820, 28.9920], [41.1850, 28.9850]]', 'Orta', 'Ramazan', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 2 DAY),
(2, 2, 'Aydos Zirve Tırmanış Parkuru', 'Kartal Yakacık tan başlayıp Aydos Zirvesi ne çıkan zorlu ve manzaralı dağ bisikleti rotası.', 'CYCLING', 32.8, 110, 520, 'Yakacık Meydan', 'Aydos Kalesi', 40.9412, 29.2458, 40.9412, 29.2458, '[[40.9412, 29.2458], [40.9455, 29.2492], [40.9510, 29.2550], [40.9578, 29.2520], [40.9620, 29.2580], [40.9540, 29.2620], [40.9460, 29.2530], [40.9412, 29.2458]]', 'Zor', 'Kanor Nonitia', '@kanor_dogada', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 3 DAY),
(3, 1, 'Caddebostan Sahil Hızlı Koşu & Gezinti', 'Caddebostan sahil boyunca deniz havası eşliğinde düz ayak tempolu koşu parkuru.', 'RUNNING', 8.5, 45, 15, 'Caddebostan İskele', 'Fenerbahçe Parkı', 40.9650, 29.0600, 40.9720, 29.0380, '[[40.9650, 29.0600], [40.9670, 29.0550], [40.9690, 29.0480], [40.9710, 29.0420], [40.9720, 29.0380]]', 'Kolay', 'Ramazan', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 5 DAY),
(4, 5, 'Polonezköy Tabiat Parkı Yürüyüşü', 'Ormanın derinliklerinde bol oksijenli huzurlu doğa yürüyüşü rotası.', 'HIKING', 6.2, 80, 110, 'Köy Meydanı', 'Köy Meydanı', 41.1180, 29.2080, 41.1180, 29.2080, '[[41.1180, 29.2080], [41.1220, 29.2140], [41.1250, 29.2190], [41.1210, 29.2220], [41.1150, 29.2150], [41.1180, 29.2080]]', 'Kolay', 'Mert Çelik', '@mertc', 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 7 DAY);

-- 3. Postlar & Hikayeler
INSERT INTO `posts` (`id`, `user_id`, `visibility`, `activity_type`, `title`, `location`, `description`, `story`, `image_url`, `route_coordinates_json`, `distance_km`, `duration_minutes`, `elevation_gain`, `pace`, `step_count`, `avg_speed`, `max_speed`, `calories`, `like_count`, `liked_by_me`, `saved_count`, `saved_by_me`, `user_full_name`, `user_handle`, `user_avatar_url`, `created_at`) VALUES
(1, 2, 'PUBLIC', 'CYCLING', 'Harika bir hafta sonu dağ bisikleti turu!', 'Aydos Ormanı, İstanbul', '32K tempolu dağ bisikleti turumuz bitti. Hava harikaydı, zorlu tırmanışlara değdi!', 'Sabahın ilk ışıklarıyla saat 06:30 da pedallara bastık. Parkurun ilk 8 kilometresi oldukça dik bir orman tırmanışıydı. Çam kokuları eşliğinde zirveye vardığımızda güneş sisi dağıtıyordu. İnişte ise teknik taşlık zemin adrenalini tavana çıkardı! Ekip arkadaşlarımızla beraber müthiş bir dayanışma sergiledik. Doğada olmak her zaman yeniliyor insanı.', 'https://images.unsplash.com/photo-1544197150-b99a580bb7a8?w=1200&auto=format&fit=crop&q=80', '[[40.9412, 29.2458], [40.9455, 29.2492], [40.9510, 29.2550], [40.9578, 29.2520], [40.9620, 29.2580], [40.9540, 29.2620], [40.9460, 29.2530], [40.9412, 29.2458]]', 32.8, 115, 520, '3:30 /km', 8400, '17.1 km/s', '38.4 km/s', 890, 48, 1, 14, 0, 'Kanor Nonitia', '@kanor_dogada', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 3 HOUR),
(2, 1, 'PUBLIC', 'RUNNING', 'Belgrad Ormanı Neşet Suyu Sabah Koşusu', 'Belgrad Ormanı, Sarıyer', '12K gölet çevresi tempolu patika koşusu. Bol oksijen ve temiz hava ile güne başladık.', 'Grup koşusu olarak başladığımız bu aktivitede tempo baştan sona harikaydı. 14.500 adımla hedefi aştık. Koşu boyunca canlı takip üzerinden birbirimizi izledik ve gruptan hiç kopma olmadı. Bitişte Neşet Suyu kenarında içtiğimiz kahve günün en keyifli anıydı.', 'https://images.unsplash.com/photo-1452626038306-9aae5e071dd3?w=1200&auto=format&fit=crop&q=80', '[[41.1850, 28.9850], [41.1910, 28.9890], [41.1960, 28.9950], [41.1980, 29.0020], [41.1920, 29.0080], [41.1860, 29.0050], [41.1820, 28.9920], [41.1850, 28.9850]]', 12.4, 65, 185, '5:14 /km', 14500, '11.4 km/s', '16.8 km/s', 740, 62, 1, 21, 1, 'Ramazan', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 1 DAY),
(3, 3, 'PUBLIC', 'HIKING', 'Uludağ Zirve Tırmanışı ve Doğa Fotoğrafları', 'Uludağ Göller Bölgesi, Bursa', 'Mükemmel bir zirve rotası. Manzara kelimelerle tarif edilemez.', '18 kilometrelik bu tırmanışta 3 mevsimi birden yaşadık. Zirvedeki buzul gölleri karşısında mola vermek tüm yorgunluğu unutturdu. Adım adım yükselirken karşılaştığımız yaban hayatı ve manzara tek kelimeyle ilham vericiydi.', 'https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=1200&auto=format&fit=crop&q=80', '[[40.1000, 29.1300], [40.1050, 29.1380], [40.1120, 29.1450], [40.1190, 29.1520], [40.1100, 29.1400], [40.1000, 29.1300]]', 18.2, 240, 890, '13:10 /km', 23100, '4.5 km/s', '6.8 km/s', 1450, 89, 0, 35, 1, 'Burak Yıldız', '@buraky', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 2 DAY);

-- 4. Post Galerileri
INSERT INTO `post_gallery_images` (`post_id`, `image_url`) VALUES
(1, 'https://images.unsplash.com/photo-1544197150-b99a580bb7a8?w=1200&auto=format&fit=crop&q=80'),
(1, 'https://images.unsplash.com/photo-1502680390469-be75c86b636f?w=1200&auto=format&fit=crop&q=80'),
(1, 'https://images.unsplash.com/photo-1517649763962-0c623266ddc0?w=1200&auto=format&fit=crop&q=80'),
(2, 'https://images.unsplash.com/photo-1452626038306-9aae5e071dd3?w=1200&auto=format&fit=crop&q=80'),
(2, 'https://images.unsplash.com/photo-1476480862126-209bfaa8edc8?w=1200&auto=format&fit=crop&q=80'),
(3, 'https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=1200&auto=format&fit=crop&q=80'),
(3, 'https://images.unsplash.com/photo-1519681393784-d120267933ba?w=1200&auto=format&fit=crop&q=80');

-- 5. Post Katılımcıları
INSERT INTO `post_participants` (`post_id`, `full_name`, `username`, `avatar_url`) VALUES
(1, 'Ramazan', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80'),
(1, 'Mert Çelik', '@mertc', 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150&auto=format&fit=crop&q=80'),
(1, 'Gizem Karaca', '@gizem_k', 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150&auto=format&fit=crop&q=80'),
(2, 'Selin Kaya', '@selin_runs', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&auto=format&fit=crop&q=80'),
(2, 'Burak Yıldız', '@buraky', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80'),
(3, 'Ahmet Korkmaz', '@ahmetk', 'https://images.unsplash.com/photo-1522075469751-3a6694fb2f61?w=150&auto=format&fit=crop&q=80');

-- 6. Tamamlanmış Antrenmanlar (activities)
INSERT INTO `activities` (`id`, `user_id`, `route_id`, `post_id`, `title`, `activity_type`, `distance_km`, `duration_minutes`, `elevation_gain`, `step_count`, `pace`, `avg_speed`, `max_speed`, `calories`, `recorded_track_json`, `completed_at`) VALUES
(1, 1, 1, 2, 'Belgrad Ormanı Neşet Suyu Sabah Koşusu', 'RUNNING', 12.4, 65, 185, 14500, '5:14 /km', '11.4 km/s', '16.8 km/s', 740, '[[41.1850, 28.9850], [41.1910, 28.9890], [41.1960, 28.9950], [41.1980, 29.0020], [41.1920, 29.0080], [41.1860, 29.0050], [41.1820, 28.9920], [41.1850, 28.9850]]', NOW() - INTERVAL 1 DAY),
(2, 2, 2, 1, 'Harika bir hafta sonu dağ bisikleti turu!', 'CYCLING', 32.8, 115, 520, 8400, '3:30 /km', '17.1 km/s', '38.4 km/s', 890, '[[40.9412, 29.2458], [40.9455, 29.2492], [40.9510, 29.2550], [40.9578, 29.2520], [40.9620, 29.2580], [40.9540, 29.2620], [40.9460, 29.2530], [40.9412, 29.2458]]', NOW() - INTERVAL 3 HOUR),
(3, 3, NULL, 3, 'Uludağ Zirve Tırmanışı ve Doğa Fotoğrafları', 'HIKING', 18.2, 240, 890, 23100, '13:10 /km', '4.5 km/s', '6.8 km/s', 1450, '[[40.1000, 29.1300], [40.1050, 29.1380], [40.1120, 29.1450], [40.1190, 29.1520], [40.1100, 29.1400], [40.1000, 29.1300]]', NOW() - INTERVAL 2 DAY);

-- 7. Post Beğenileri (post_likes)
INSERT INTO `post_likes` (`id`, `user_id`, `post_id`, `created_at`) VALUES
(1, 1, 1, NOW() - INTERVAL 2 HOUR),
(2, 1, 2, NOW() - INTERVAL 20 HOUR),
(3, 2, 2, NOW() - INTERVAL 18 HOUR),
(4, 4, 2, NOW() - INTERVAL 15 HOUR),
(5, 5, 1, NOW() - INTERVAL 1 HOUR);

-- 8. Takipleşmeler (follows)
INSERT INTO `follows` (`id`, `follower_id`, `following_id`, `created_at`) VALUES
(1, 1, 2, NOW() - INTERVAL 10 DAY),
(2, 1, 3, NOW() - INTERVAL 8 DAY),
(3, 1, 4, NOW() - INTERVAL 5 DAY),
(4, 2, 1, NOW() - INTERVAL 7 DAY),
(5, 3, 1, NOW() - INTERVAL 6 DAY),
(6, 4, 1, NOW() - INTERVAL 4 DAY),
(7, 5, 1, NOW() - INTERVAL 2 DAY);

-- 9. Yorumlar
INSERT INTO `comments` (`id`, `post_id`, `user_id`, `user_full_name`, `user_avatar_url`, `content`, `created_at`) VALUES
(1, 1, 1, 'Ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', 'Tırmanış temposu mükemmeldi! Bir sonraki hafta sonu rotasında görüşürüz.', NOW() - INTERVAL 2 HOUR),
(2, 1, 4, 'Selin Kaya', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&auto=format&fit=crop&q=80', 'Fotoğraflar harika görünüyor, tebrikler!', NOW() - INTERVAL 1 HOUR),
(3, 2, 3, 'Burak Yıldız', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80', '14.500 adım çok iyi tempo, ayaklarınıza sağlık.', NOW() - INTERVAL 18 HOUR);

-- 10. Grup Etkinlikleri
INSERT INTO `group_events` (`id`, `route_id`, `organizer_id`, `title`, `event_date`, `event_time`, `meeting_point`, `long_description`, `activity_type`, `difficulty`, `organizer_full_name`, `organizer_handle`, `organizer_avatar_url`, `created_at`) VALUES
(1, 1, 1, 'Hafta Sonu Belgrad Ormanı Koşusu', CURDATE() + INTERVAL 2 DAY, '09:00:00', 'Neşet Suyu Girişi Otoparkı', 'Hafta sonu Belgrad Ormanı Neşet Suyu patikasında 12K grup koşusu yapıyoruz. Sabah saat 08:45 te otoparkta buluşup ısınma hareketlerine başlayacağız. Yanınızda en az 500ml su ve patika ayakkabısı getirmeniz önerilir. Koşu esnasında canlı konum takibi ve grup sohbeti devrede olacaktır.', 'RUNNING', 'Orta', 'Ramazan', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 5 HOUR),
(2, 2, 2, 'Aydos Zirve Tırmanış ve İniş Turu', CURDATE() + INTERVAL 4 DAY, '10:00:00', 'Yakacık Meydanı Çeşme Önü', 'Dağ bisikleti tutkunları için 32 kilometrelik nefes kesici bir tırmanış ve iniş rotası. Kask ve tam koruyucu ekipman zorunludur. Tırmanış temposu orta-ileri seviyedir.', 'CYCLING', 'Zor', 'Kanor Nonitia', '@kanor_dogada', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150&auto=format&fit=crop&q=80', NOW() - INTERVAL 3 HOUR);

-- 11. Etkinlik Katılımcıları
INSERT INTO `event_participants` (`event_id`, `full_name`, `username`, `avatar_url`) VALUES
(1, 'Ramazan (Organizatör)', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80'),
(1, 'Selin Kaya', '@selin_runs', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&auto=format&fit=crop&q=80'),
(1, 'Burak Yıldız', '@buraky', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80'),
(1, 'Gizem Karaca', '@gizem_k', 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150&auto=format&fit=crop&q=80'),
(2, 'Kanor Nonitia', '@kanor_dogada', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150&auto=format&fit=crop&q=80'),
(2, 'Mert Çelik', '@mertc', 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150&auto=format&fit=crop&q=80');

-- 12. Grup Sohbet Mesajları
INSERT INTO `chat_messages` (`id`, `event_id`, `sender_id`, `sender_full_name`, `sender_handle`, `sender_avatar_url`, `content`, `sent_at`, `is_system_message`) VALUES
(1, 1, 3, 'Burak Demir', '@buraky', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150&auto=format&fit=crop&q=80', 'Yarın sabah orada olacağım', NOW() - INTERVAL 25 MINUTE, 0),
(2, 1, 1, 'Ramazan (Ben)', '@ramazan', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80', 'Ben de geliyorum!', NOW() - INTERVAL 18 MINUTE, 0),
(3, 1, 4, 'Selin Kaya', '@selin_runs', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&auto=format&fit=crop&q=80', 'Hazırlıklar tamam', NOW() - INTERVAL 10 MINUTE, 0);

-- ==============================================================================
-- Kurulum Tamamlandı! KeepUp Strava-standardı ilişkisel veritabanınız hazır.
-- ==============================================================================
