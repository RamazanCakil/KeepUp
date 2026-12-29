package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.AcilKisi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AcilKisiRepository extends JpaRepository<AcilKisi, Long> {

    List<AcilKisi> findByKullaniciIdOrderById(Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AcilKisi k WHERE k.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
