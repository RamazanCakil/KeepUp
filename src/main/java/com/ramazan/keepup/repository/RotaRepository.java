package com.ramazan.keepup.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.ramazan.keepup.model.Rota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RotaRepository extends JpaRepository<Rota, Long> {
    List<Rota> findByKullaniciIdAndSilinmeZamaniIsNullOrderByOlusturulmaZamaniDesc(Long kullaniciId);

    // Hesap silme (HesapSilmeService)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Rota r WHERE r.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
