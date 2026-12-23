package com.ramazan.keepup.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.Yorum;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface YorumRepository extends JpaRepository<Yorum, Long> {
    List<Yorum> findByPostIdOrderByOlusturulmaZamaniAsc(Long postId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Yorum y WHERE y.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
