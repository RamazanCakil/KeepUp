package com.ramazan.keepup.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.Takip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TakipRepository extends JpaRepository<Takip, Long> {

    boolean existsByTakipciIdAndTakipEdilenId(Long takipciId, Long takipEdilenId);

    Optional<Takip> findByTakipciIdAndTakipEdilenId(Long takipciId, Long takipEdilenId);

    void deleteByTakipciIdAndTakipEdilenId(Long takipciId, Long takipEdilenId);

    long countByTakipciId(Long takipciId); // Takip edilen kişi sayısı

    long countByTakipEdilenId(Long takipEdilenId); // Takipçi sayısı

    // Profildeki sayılar: açılan listeyle aynı olsun diye askıdaki ve e-postası onaylanmamış hesaplar sayılmaz
    @Query("SELECT COUNT(t) FROM Takip t WHERE t.takipEdilen.id = :id AND t.takipci.askiyaAlinmaZamani IS NULL AND (t.takipci.epostaDogrulanmadi IS NULL OR t.takipci.epostaDogrulanmadi = false)")
    long gorunenTakipciSayisi(@Param("id") Long id);

    @Query("SELECT COUNT(t) FROM Takip t WHERE t.takipci.id = :id AND t.takipEdilen.askiyaAlinmaZamani IS NULL AND (t.takipEdilen.epostaDogrulanmadi IS NULL OR t.takipEdilen.epostaDogrulanmadi = false)")
    long gorunenTakipEdilenSayisi(@Param("id") Long id);

    // En son takip edilen üstte
    List<Takip> findByTakipciIdOrderByIdDesc(Long takipciId);

    List<Takip> findByTakipEdilenIdOrderByIdDesc(Long takipEdilenId);

    @Query("SELECT f.takipEdilen.id FROM Takip f WHERE f.takipci.id = :takipciId")
    List<Long> findTakipEdilenKullaniciIdleri(@Param("takipciId") Long takipciId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Takip t WHERE t.takipci.id = :kullaniciId OR t.takipEdilen.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
