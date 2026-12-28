package com.ramazan.keepup.repository;

import java.util.Collection;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.AktiviteTuru;
import com.ramazan.keepup.model.Post;
import com.ramazan.keepup.model.Gorunurluk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllByOrderByOlusturulmaZamaniDesc();

    List<Post> findByAktiviteTuruOrderByOlusturulmaZamaniDesc(AktiviteTuru aktiviteTuru);

    List<Post> findByGorunurlukInOrderByOlusturulmaZamaniDesc(Collection<Gorunurluk> gorunurlukler);

    List<Post> findByGorunurlukInAndAktiviteTuruOrderByOlusturulmaZamaniDesc(Collection<Gorunurluk> gorunurlukler, AktiviteTuru aktiviteTuru);

    List<Post> findByKullaniciIdOrderByOlusturulmaZamaniDesc(Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    @Query("SELECT DISTINCT p FROM Post p JOIN p.katilimcilar k WHERE k.kullaniciId = :kullaniciId")
    List<Post> findByKatilimciKullaniciId(@Param("kullaniciId") Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Post p SET p.begeniSayisi = p.begeniSayisi - 1 WHERE p.begeniSayisi > 0 AND p.id IN (SELECT b.post.id FROM PostBegeni b WHERE b.kullanici.id = :kullaniciId)")
    void begeniSayilariniDusur(@Param("kullaniciId") Long kullaniciId);
}
