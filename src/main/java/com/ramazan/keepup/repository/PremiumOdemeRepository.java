package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.OdemeDurumu;
import com.ramazan.keepup.model.PremiumOdeme;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PremiumOdemeRepository extends JpaRepository<PremiumOdeme, Long> {

    List<PremiumOdeme> findByKullaniciIdAndDurumInOrderByOlusturulmaZamaniDesc(Long kullaniciId, Collection<OdemeDurumu> durumlar);

    Optional<PremiumOdeme> findFirstByKullaniciIdAndTokenIsNotNullOrderByIdDesc(Long kullaniciId);

    boolean existsByToken(String token);

    List<PremiumOdeme> findByDurumInAndTokenIsNotNullAndOlusturulmaZamaniBefore(Collection<OdemeDurumu> durumlar, LocalDateTime zaman);

    /** Aynı ödemenin sonucu aynı anda iki yerden gelirse (dönüş sayfası + webhook) sırayla işlensin diye satırı kilitler. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PremiumOdeme o WHERE o.token = :token")
    Optional<PremiumOdeme> kilitleyerekBul(@Param("token") String token);

    // Hesap silme (HesapSilmeService)
    boolean existsByKullaniciId(Long kullaniciId);

    void deleteByKullaniciIdAndDurum(Long kullaniciId, OdemeDurumu durum);
}
