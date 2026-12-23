package com.ramazan.keepup.repository;

import java.util.Collection;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.ChatMesaji;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMesajiRepository extends JpaRepository<ChatMesaji, Long> {
    List<ChatMesaji> findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc(Long etkinlikId);
    List<ChatMesaji> findByGrupEtkinligiIdAndIdGreaterThanOrderByIdAsc(Long etkinlikId, Long id);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ChatMesaji m WHERE m.gonderen.id = :kullaniciId")
    void gonderenleSil(@Param("kullaniciId") Long kullaniciId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ChatMesaji m WHERE m.sistemMesajiMi = true AND m.icerik IN :metinler")
    void sistemMesajlariniSil(@Param("metinler") Collection<String> metinler);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ChatMesaji m WHERE m.grupEtkinligi.id IN :etkinlikIdleri")
    void etkinliklerleSil(@Param("etkinlikIdleri") Collection<Long> etkinlikIdleri);
}
