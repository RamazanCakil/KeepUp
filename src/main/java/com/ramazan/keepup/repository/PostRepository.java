package com.ramazan.keepup.repository;

import java.util.Collection;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.model.Post;
import com.ramazan.keepup.model.Gorunurluk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllByOrderByOlusturulmaZamaniDesc();

    List<Post> findByAktiviteTuruOrderByOlusturulmaZamaniDesc(AktiviteTuru aktiviteTuru);

    List<Post> findByGorunurlukInOrderByOlusturulmaZamaniDesc(Collection<Gorunurluk> gorunurlukler);

    List<Post> findByGorunurlukInAndAktiviteTuruOrderByOlusturulmaZamaniDesc(Collection<Gorunurluk> gorunurlukler, AktiviteTuru aktiviteTuru);

    /** Akışın bir parçası: verilen andan (aynı andaysa numaradan) eskiler, en yeni üstte */
    @Query("SELECT p FROM Post p WHERE p.gorunurluk IN :gorunurlukler AND p.aktiviteTuru IN :turler "
            + "AND (p.olusturulmaZamani < :zaman OR (p.olusturulmaZamani = :zaman AND p.id < :id)) ORDER BY p.olusturulmaZamani DESC, p.id DESC")
    List<Post> akisParcasi(@Param("gorunurlukler") Collection<Gorunurluk> gorunurlukler, @Param("turler") Collection<AktiviteTuru> turler,
                           @Param("zaman") LocalDateTime zaman, @Param("id") Long id, Limit adet);

    Optional<Post> findFirstByIdLessThanOrderByIdDesc(Long id);

    List<Post> findByKullaniciIdOrderByOlusturulmaZamaniDesc(Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    @Query("SELECT DISTINCT p FROM Post p JOIN p.katilimcilar k WHERE k.kullaniciId = :kullaniciId")
    List<Post> findByKatilimciKullaniciId(@Param("kullaniciId") Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Post p SET p.begeniSayisi = p.begeniSayisi - 1 WHERE p.begeniSayisi > 0 AND p.id IN (SELECT b.post.id FROM PostBegeni b WHERE b.kullanici.id = :kullaniciId)")
    void begeniSayilariniDusur(@Param("kullaniciId") Long kullaniciId);
}
