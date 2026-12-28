package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.EtkinlikDurumu;
import com.ramazan.keepup.model.KonumPaylasimi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface KonumPaylasimiRepository extends JpaRepository<KonumPaylasimi, Long> {

    Optional<KonumPaylasimi> findByEtkinlikIdAndKullaniciId(Long etkinlikId, Long kullaniciId);

    @Query("SELECT p FROM KonumPaylasimi p JOIN FETCH p.kullanici JOIN FETCH p.etkinlik WHERE p.anahtar = :anahtar")
    Optional<KonumPaylasimi> anahtarlaBul(@Param("anahtar") String anahtar);

    @Modifying
    @Query("DELETE FROM KonumPaylasimi p WHERE p.etkinlik.id = :etkinlikId AND p.kullanici.id = :kullaniciId")
    int durdur(@Param("etkinlikId") Long etkinlikId, @Param("kullaniciId") Long kullaniciId);

    /** Etkinliği bitmiş ve açık acil durum uyarısı kalmamış paylaşımlar */
    @Modifying
    @Query("DELETE FROM KonumPaylasimi p WHERE p.etkinlik.id IN (SELECT e.id FROM GrupEtkinligi e WHERE e.durum <> :suren)"
            + " AND NOT EXISTS (SELECT 1 FROM AcilDurum a WHERE a.etkinlik.id = p.etkinlik.id AND a.kullanici.id = p.kullanici.id)")
    int bitenleriSil(@Param("suren") EtkinlikDurumu suren);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM KonumPaylasimi p WHERE p.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
