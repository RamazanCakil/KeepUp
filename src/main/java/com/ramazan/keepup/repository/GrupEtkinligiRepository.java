package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.GrupEtkinligi;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface GrupEtkinligiRepository extends JpaRepository<GrupEtkinligi, Long> {
    List<GrupEtkinligi> findAllByOrderByEtkinlikTarihiAscEtkinlikSaatiAsc();
    List<GrupEtkinligi> findByRotaId(Long rotaId);
    List<GrupEtkinligi> findByDurumIn(Collection<EtkinlikDurumu> durumlar);

    /** Katılma ve ayrılma aynı anda olursa biri diğerinin listesini ezmesin diye ikincisi bekler. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM GrupEtkinligi e WHERE e.id = :id")
    Optional<GrupEtkinligi> kilitleyerekBul(@Param("id") Long id);

    @Query("SELECT DISTINCT e FROM GrupEtkinligi e JOIN e.katilimcilar p WHERE p.kullaniciId = :kullaniciId ORDER BY e.etkinlikTarihi DESC, e.etkinlikSaati DESC")
    List<GrupEtkinligi> findByKatilimciKullaniciId(@Param("kullaniciId") Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    List<GrupEtkinligi> findByOrganizatorIdOrRotaKullaniciId(Long organizatorId, Long rotaSahibiId);
}
