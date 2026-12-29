package com.ramazan.keepup.repository;

import java.util.Collection;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.Aktivite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface AktiviteRepository extends JpaRepository<Aktivite, Long> {

    List<Aktivite> findByKullaniciIdOrderByTamamlanmaZamaniDesc(Long kullaniciId);

    long countByKullaniciId(Long kullaniciId);

    Optional<Aktivite> findByPostId(Long postId);

    boolean existsByGrupEtkinligiIdAndKullaniciId(Long etkinlikId, Long kullaniciId);

    Optional<Aktivite> findFirstByGrupEtkinligiIdAndKullaniciId(Long etkinlikId, Long kullaniciId);

    @Query("SELECT DISTINCT a.kullanici.id FROM Aktivite a WHERE a.grupEtkinligi.id = :etkinlikId")
    Set<Long> bitirenIdler(@Param("etkinlikId") Long etkinlikId);

    @Query("SELECT COALESCE(SUM(a.mesafeKm), 0.0) FROM Aktivite a WHERE a.kullanici.id = :kullaniciId")
    Double sumMesafeByKullaniciId(@Param("kullaniciId") Long kullaniciId);

    @Query("SELECT COALESCE(SUM(a.sureDakika), 0) FROM Aktivite a WHERE a.kullanici.id = :kullaniciId")
    Long sumSureDakikaByKullaniciId(@Param("kullaniciId") Long kullaniciId);

    @Query("SELECT COALESCE(SUM(a.kalori), 0) FROM Aktivite a WHERE a.kullanici.id = :kullaniciId")
    Long sumKaloriByKullaniciId(@Param("kullaniciId") Long kullaniciId);

    @Query("SELECT COALESCE(SUM(a.adimSayisi), 0) FROM Aktivite a WHERE a.kullanici.id = :kullaniciId")
    Long sumAdimSayisiByKullaniciId(@Param("kullaniciId") Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Aktivite a WHERE a.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Aktivite a SET a.grupEtkinligi = null WHERE a.grupEtkinligi.id IN :etkinlikIdleri")
    void etkinlikBaginiKopar(@Param("etkinlikIdleri") Collection<Long> etkinlikIdleri);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Aktivite a SET a.rota = null WHERE a.rota.id IN (SELECT r.id FROM Rota r WHERE r.kullanici.id = :sahipId)")
    void rotaBaginiKopar(@Param("sahipId") Long sahipId);

    // Tek rota silme (GrupEtkinligiService.rotaSil)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Aktivite a SET a.rota = null WHERE a.rota.id = :rotaId")
    void silinenRotaninBaginiKopar(@Param("rotaId") Long rotaId);
}
