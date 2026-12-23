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

    List<Takip> findByTakipciId(Long takipciId);

    List<Takip> findByTakipEdilenId(Long takipEdilenId);

    @Query("SELECT f.takipEdilen.id FROM Takip f WHERE f.takipci.id = :takipciId")
    List<Long> findTakipEdilenKullaniciIdleri(@Param("takipciId") Long takipciId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Takip t WHERE t.takipci.id = :kullaniciId OR t.takipEdilen.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
