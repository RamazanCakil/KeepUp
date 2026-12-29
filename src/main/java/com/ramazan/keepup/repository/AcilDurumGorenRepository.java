package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.AcilDurumGoren;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface AcilDurumGorenRepository extends JpaRepository<AcilDurumGoren, Long> {

    Optional<AcilDurumGoren> findByAcilDurumIdAndKullaniciId(Long acilDurumId, Long kullaniciId);

    @Query("SELECT g.acilDurum.id FROM AcilDurumGoren g WHERE g.kullanici.id = :kullaniciId AND g.gizlemeZamani IS NOT NULL AND g.acilDurum.id IN :idler")
    Set<Long> gizledikleri(@Param("kullaniciId") Long kullaniciId, @Param("idler") Collection<Long> idler);

    @Query("SELECT g FROM AcilDurumGoren g JOIN FETCH g.kullanici WHERE g.acilDurum.id IN :idler ORDER BY g.id")
    List<AcilDurumGoren> gorenler(@Param("idler") Collection<Long> idler);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AcilDurumGoren g WHERE g.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
