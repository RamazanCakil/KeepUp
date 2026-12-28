package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.AcilDurum;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AcilDurumRepository extends JpaRepository<AcilDurum, Long> {

    Optional<AcilDurum> findByEtkinlikIdAndKullaniciId(Long etkinlikId, Long kullaniciId);

    boolean existsByEtkinlikIdAndKullaniciIdAndZamanAfter(Long etkinlikId, Long kullaniciId, LocalDateTime sinir);

    @Query("SELECT a FROM AcilDurum a JOIN FETCH a.kullanici WHERE a.etkinlik.id = :etkinlikId AND a.zaman > :sinir ORDER BY a.zaman")
    List<AcilDurum> etkinliktekiler(@Param("etkinlikId") Long etkinlikId, @Param("sinir") LocalDateTime sinir);

    /** Üyenin katıldığı bütün etkinliklerdeki açık uyarılar (kendisininki dahil) */
    @Query("SELECT a FROM AcilDurum a JOIN FETCH a.kullanici JOIN FETCH a.etkinlik e WHERE a.zaman > :sinir"
            + " AND EXISTS (SELECT 1 FROM GrupEtkinligi g JOIN g.katilimcilar k WHERE g.id = e.id AND k.kullaniciId = :kullaniciId) ORDER BY a.zaman")
    List<AcilDurum> gruplarindakiler(@Param("kullaniciId") Long kullaniciId, @Param("sinir") LocalDateTime sinir);

    /** Uyarısı açık olanın konumunu yeniler; açık uyarısı yoksa ya da az önce yenilendiyse hiçbir şey yapmaz. */
    @Transactional
    @Modifying
    @Query("UPDATE AcilDurum a SET a.lat = :lat, a.lng = :lng, a.konumZamani = :simdi,"
            + " a.ilkLat = COALESCE(a.ilkLat, :lat), a.ilkLng = COALESCE(a.ilkLng, :lng) WHERE a.etkinlik.id = :etkinlikId AND a.kullanici.id = :kullaniciId"
            + " AND (a.konumZamani IS NULL OR a.konumZamani < :sinir)")
    void konumuTazele(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId, @Param("lat") Double lat, @Param("lng") Double lng,
                      @Param("simdi") LocalDateTime simdi, @Param("sinir") LocalDateTime sinir);

    @Modifying
    @Query("DELETE FROM AcilDurum a WHERE a.etkinlik.id = :etkinlikId AND a.kullanici.id = :kullaniciId")
    int kapat(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId);

    @Modifying
    @Query("DELETE FROM AcilDurum a WHERE a.zaman < :sinir")
    int eskileriSil(@Param("sinir") LocalDateTime sinir);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AcilDurum a WHERE a.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
