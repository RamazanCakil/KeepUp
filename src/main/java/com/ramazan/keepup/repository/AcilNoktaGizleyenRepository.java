package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.AcilNoktaGizleyen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AcilNoktaGizleyenRepository extends JpaRepository<AcilNoktaGizleyen, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AcilNoktaGizleyen g WHERE g.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
