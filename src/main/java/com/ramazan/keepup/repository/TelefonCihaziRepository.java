package com.ramazan.keepup.repository;

import com.ramazan.keepup.model.TelefonCihazi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TelefonCihaziRepository extends JpaRepository<TelefonCihazi, Long> {

    Optional<TelefonCihazi> findByToken(String token);

    @Query("SELECT c.token FROM TelefonCihazi c WHERE c.kullanici.id IN :kullaniciIdleri")
    List<String> tokenlar(@Param("kullaniciIdleri") Collection<Long> kullaniciIdleri);

    @Transactional
    @Modifying
    @Query("DELETE FROM TelefonCihazi c WHERE c.token IN :tokenlar")
    void tokenlariSil(@Param("tokenlar") Collection<String> tokenlar);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM TelefonCihazi c WHERE c.kullanici.id = :kullaniciId")
    void kullaniciylaSil(@Param("kullaniciId") Long kullaniciId);
}
