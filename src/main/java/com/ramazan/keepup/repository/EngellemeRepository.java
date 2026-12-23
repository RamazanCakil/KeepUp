package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.Engelleme;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EngellemeRepository extends JpaRepository<Engelleme, Long> {

    boolean existsByEngelleyenIdAndEngellenenId(Long engelleyenId, Long engellenenId);

    void deleteByEngelleyenIdAndEngellenenId(Long engelleyenId, Long engellenenId);

    @Query("SELECT e FROM Engelleme e JOIN FETCH e.engellenen WHERE e.engelleyen.id = :kullaniciId ORDER BY e.olusturulmaZamani DESC")
    List<Engelleme> engellediklerim(@Param("kullaniciId") Long kullaniciId);

    @Query("SELECT e.engellenen.id FROM Engelleme e WHERE e.engelleyen.id = :kullaniciId")
    List<Long> engellediklerininIdleri(@Param("kullaniciId") Long kullaniciId);

    @Query("SELECT e.engelleyen.id FROM Engelleme e WHERE e.engellenen.id = :kullaniciId")
    List<Long> engelleyenlerinIdleri(@Param("kullaniciId") Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Engelleme e WHERE e.engelleyen.id = :kullaniciId OR e.engellenen.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
