package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.Sikayet;
import com.ramazan.keepup.model.SikayetDurumu;
import com.ramazan.keepup.model.SikayetTuru;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SikayetRepository extends JpaRepository<Sikayet, Long> {

    boolean existsBySikayetEdenIdAndTurAndHedefIdAndDurum(Long sikayetEdenId, SikayetTuru tur, Long hedefId, SikayetDurumu durum);

    @Query("SELECT s FROM Sikayet s JOIN FETCH s.sikayetEden JOIN FETCH s.sikayetEdilen WHERE s.durum = :durum ORDER BY s.olusturulmaZamani DESC")
    List<Sikayet> durumaGore(@Param("durum") SikayetDurumu durum, Limit sinir);

    /** Aynı içerik için açık olan bütün şikayetleri birlikte sonuçlandırır. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Sikayet s SET s.durum = :sonuc, s.sonuclanmaZamani = :zaman WHERE s.tur = :tur AND s.hedefId = :hedefId AND s.durum = com.ramazan.keepup.model.SikayetDurumu.ACIK")
    void sonuclandir(@Param("tur") SikayetTuru tur, @Param("hedefId") Long hedefId,
                     @Param("sonuc") SikayetDurumu sonuc, @Param("zaman") LocalDateTime zaman);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Sikayet s WHERE s.sikayetEden.id = :kullaniciId OR s.sikayetEdilen.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
