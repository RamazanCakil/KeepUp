package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.Bildirim;
import com.ramazan.keepup.model.Kullanici;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface BildirimRepository extends JpaRepository<Bildirim, Long> {

    /** Engellenen üyelerin yol açtığı ve artık üyesi olunmayan grupların bildirimleri görünmez. */
    String GORUNEN = " b.alici.id = :aliciId AND (y IS NULL OR y.id NOT IN :gizliler)"
            + " AND (e IS NULL OR EXISTS (SELECT 1 FROM GrupEtkinligi g JOIN g.katilimcilar k WHERE g.id = e.id AND k.kullaniciId = :aliciId))";

    @Query("SELECT b FROM Bildirim b LEFT JOIN FETCH b.yapan y LEFT JOIN FETCH b.etkinlik e WHERE" + GORUNEN + " ORDER BY b.zaman DESC, b.id DESC")
    List<Bildirim> gorunenler(@Param("aliciId") Long aliciId, @Param("gizliler") Collection<Long> gizliler, Limit sinir);

    @Query("SELECT COUNT(b) FROM Bildirim b LEFT JOIN b.yapan y LEFT JOIN b.etkinlik e WHERE b.okunmaZamani IS NULL AND" + GORUNEN)
    long okunmamisSayisi(@Param("aliciId") Long aliciId, @Param("gizliler") Collection<Long> gizliler);

    @Query("SELECT b.alici.id FROM Bildirim b WHERE b.etkinlik.id = :etkinlikId AND b.tur = :tur AND b.okunmaZamani IS NULL AND b.alici.id IN :alicilar")
    Set<Long> okumayanlar(@Param("etkinlikId") Long etkinlikId, @Param("tur") String tur, @Param("alicilar") Collection<Long> alicilar);

    @Modifying
    @Query("UPDATE Bildirim b SET b.adet = b.adet + 1, b.yapan = :yapan, b.zaman = :zaman WHERE b.etkinlik.id = :etkinlikId AND b.tur = :tur AND b.okunmaZamani IS NULL AND b.alici.id IN :alicilar")
    void okunmamisaEkle(@Param("etkinlikId") Long etkinlikId, @Param("tur") String tur, @Param("alicilar") Collection<Long> alicilar,
                        @Param("yapan") Kullanici yapan, @Param("zaman") LocalDateTime zaman);

    boolean existsByAliciIdAndYapanIdAndEtkinlikIdAndTurAndOkunmaZamaniIsNull(Long aliciId, Long yapanId, Long etkinlikId, String tur);

    boolean existsByAliciIdAndEtkinlikIdAndTurAndDetayAndOkunmaZamaniIsNull(Long aliciId, Long etkinlikId, String tur, String detay);

    @Modifying
    @Query("UPDATE Bildirim b SET b.okunmaZamani = :zaman WHERE b.alici.id = :aliciId AND b.id <= :sonId AND b.okunmaZamani IS NULL")
    void okundu(@Param("aliciId") Long aliciId, @Param("sonId") Long sonId, @Param("zaman") LocalDateTime zaman);

    @Modifying
    @Query("UPDATE Bildirim b SET b.okunmaZamani = :zaman WHERE b.alici.id = :aliciId AND b.etkinlik.id = :etkinlikId AND b.tur = :tur AND b.okunmaZamani IS NULL")
    void etkinliktekiOkundu(@Param("aliciId") Long aliciId, @Param("etkinlikId") Long etkinlikId, @Param("tur") String tur, @Param("zaman") LocalDateTime zaman);

    @Modifying
    @Query("DELETE FROM Bildirim b WHERE b.zaman < :sinir")
    int eskileriSil(@Param("sinir") LocalDateTime sinir);

    /** Acil durum kaydını silenin bildirimleri; aliciId null ise herkesinki */
    @Modifying
    @Query("DELETE FROM Bildirim b WHERE b.etkinlik.id = :etkinlikId AND b.yapan.id = :yapanId AND b.tur IN :turler AND (:aliciId IS NULL OR b.alici.id = :aliciId)")
    void yapaninkileriSil(@Param("etkinlikId") Long etkinlikId, @Param("yapanId") Long yapanId, @Param("turler") Collection<String> turler, @Param("aliciId") Long aliciId);

    // Hesap silme (HesapSilmeService): siparişi olan üyenin satırı kaldığı için ayrıca silinir
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Bildirim b WHERE b.alici.id = :kullaniciId OR b.yapan.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
