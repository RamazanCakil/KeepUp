package com.ramazan.keepup.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.PostBegeni;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostBegeniRepository extends JpaRepository<PostBegeni, Long> {

    boolean existsByKullaniciIdAndPostId(Long kullaniciId, Long postId);

    Optional<PostBegeni> findByKullaniciIdAndPostId(Long kullaniciId, Long postId);

    long countByPostId(Long postId);

    void deleteByPostId(Long postId);

    @Query("SELECT pl.post.id FROM PostBegeni pl WHERE pl.kullanici.id = :kullaniciId")
    List<Long> findBegenilenPostIdleri(@Param("kullaniciId") Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    /** Kendi beğenileri ve gönderilerine gelen beğeniler */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PostBegeni b WHERE b.kullanici.id = :kullaniciId OR b.post.id IN (SELECT p.id FROM Post p WHERE p.kullanici.id = :kullaniciId)")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
