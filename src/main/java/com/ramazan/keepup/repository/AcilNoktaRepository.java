package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.AcilNokta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AcilNoktaRepository extends JpaRepository<AcilNokta, Long> {

    boolean existsByEtkinlikIdAndKullaniciIdAndKapanmaZamaniIsNull(Long etkinlikId, Long kullaniciId);

    /** Bakanın kendi listesinden silmediği kayıtlar, yeniden eskiye */
    @Query("SELECT n FROM AcilNokta n JOIN FETCH n.kullanici WHERE n.etkinlik.id = :etkinlikId"
            + " AND NOT EXISTS (SELECT 1 FROM AcilNoktaGizleyen g WHERE g.nokta.id = n.id AND g.kullanici.id = :bakanId) ORDER BY n.zaman DESC, n.id DESC")
    List<AcilNokta> gorunenler(@Param("etkinlikId") Long etkinlikId, @Param("bakanId") Long bakanId);

    /** Uyarı konumsuz verildiyse ilk bulunan konumu yazar; konumu olan kayda dokunmaz. */
    @Modifying
    @Query("UPDATE AcilNokta n SET n.lat = :lat, n.lng = :lng WHERE n.etkinlik.id = :etkinlikId AND n.kullanici.id = :kullaniciId"
            + " AND n.kapanmaZamani IS NULL AND n.lat IS NULL")
    void konumuTamamla(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId, @Param("lat") Double lat, @Param("lng") Double lng);

    @Modifying
    @Query("UPDATE AcilNokta n SET n.kapanmaZamani = :zaman WHERE n.etkinlik.id = :etkinlikId AND n.kullanici.id = :kullaniciId AND n.kapanmaZamani IS NULL")
    void kapat(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId, @Param("zaman") LocalDateTime zaman);

    /** 24 saatte kapatılmadığı için kendiliğinden biten uyarılar */
    @Modifying
    @Query("UPDATE AcilNokta n SET n.kapanmaZamani = :zaman WHERE n.kapanmaZamani IS NULL AND n.zaman < :sinir")
    void eskileriKapat(@Param("sinir") LocalDateTime sinir, @Param("zaman") LocalDateTime zaman);

    @Modifying
    @Query("DELETE FROM AcilNokta n WHERE n.zaman < :sinir")
    int eskileriSil(@Param("sinir") LocalDateTime sinir);

    @Modifying
    @Query("DELETE FROM AcilNokta n WHERE n.etkinlik.id = :etkinlikId AND n.kullanici.id = :kullaniciId")
    void ayrilaninkiniSil(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AcilNokta n WHERE n.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
