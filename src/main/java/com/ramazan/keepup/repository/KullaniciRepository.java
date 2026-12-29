package com.ramazan.keepup.repository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import java.time.LocalDateTime;
import com.ramazan.keepup.model.Kullanici;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KullaniciRepository extends JpaRepository<Kullanici, Long> {
    Optional<Kullanici> findByKullaniciAdi(String kullaniciAdi);
    Optional<Kullanici> findByEmail(String email);
    boolean existsByKullaniciAdi(String kullaniciAdi);

    @Query("SELECT DISTINCT k.avatarUrl FROM Kullanici k WHERE k.avatarUrl IS NOT NULL")
    List<String> findAvatarUrlleri();

    /** Üyelik süresi değiştirilirken aynı kullanıcı için ikinci bir işlem beklesin. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT k FROM Kullanici k WHERE k.id = :id")
    Optional<Kullanici> kilitleyerekBul(@Param("id") Long id);

    /** Kimseye gösterilmeyecek hesaplar: askıya alınanlar ve e-postasını henüz onaylamayanlar */
    @Query("SELECT k.id FROM Kullanici k WHERE k.askiyaAlinmaZamani IS NOT NULL OR k.epostaDogrulanmadi = true")
    List<Long> gorunmeyenIdler();

    /** Kişi aramasında bakılan alanlar; e-posta bilerek yoktur */
    interface AramaSatiri {
        Long getId();
        String getAdSoyad();
        String getKullaniciAdi();
    }

    @Query("SELECT k.id AS id, k.adSoyad AS adSoyad, k.kullaniciAdi AS kullaniciAdi FROM Kullanici k WHERE k.silinmeZamani IS NULL")
    List<AramaSatiri> aramaSatirlari();

    @Query("SELECT k.id FROM Kullanici k WHERE k.epostaDogrulanmadi = true AND k.olusturulmaZamani < :once")
    List<Long> dogrulanmamisIdler(@Param("once") LocalDateTime once);

    @Modifying
    @Transactional
    @Query("UPDATE Kullanici k SET k.kosullarSurumu = :surum, k.kosullarKabulZamani = :zaman, k.yasBeyanZamani = :zaman WHERE k.id = :id")
    void kosullariOnayla(@Param("id") Long id, @Param("surum") String surum, @Param("zaman") LocalDateTime zaman);

    /** Kodu kullanılmış olarak işaretler. Aynı ya da daha eski bir kod daha önce kabul edildiyse 0 döner. */
    @Modifying
    @Transactional
    @Query("UPDATE Kullanici k SET k.totpSonAdim = :adim WHERE k.id = :id AND (k.totpSonAdim IS NULL OR k.totpSonAdim < :adim)")
    int totpKodunuKullan(@Param("id") Long id, @Param("adim") long adim);
}
