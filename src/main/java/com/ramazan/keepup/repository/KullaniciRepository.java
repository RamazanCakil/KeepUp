package com.ramazan.keepup.repository;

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

    /** Üyelik süresi değiştirilirken aynı kullanıcı için ikinci bir işlem beklesin. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT k FROM Kullanici k WHERE k.id = :id")
    Optional<Kullanici> kilitleyerekBul(@Param("id") Long id);

    @Query("SELECT k.id FROM Kullanici k WHERE k.askiyaAlinmaZamani IS NOT NULL")
    List<Long> askidakiIdler();
}
