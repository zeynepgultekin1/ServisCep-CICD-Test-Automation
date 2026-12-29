package com.serviscep.repository;

import com.serviscep.entity.ServisTalebi;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServisTalebiRepository extends JpaRepository<ServisTalebi, Long> {

    List<ServisTalebi> findAllByMusteriIdOrderByTalepTarihiDesc(Long musteriId);

    Optional<ServisTalebi> findByIdAndMusteriId(Long id, Long musteriId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select talep from ServisTalebi talep where talep.id = :id")
    Optional<ServisTalebi> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select atama.servisTalebi
            from PersonelAtamasi atama
            where atama.teknikPersonel.id = :teknikPersonelId
              and atama.aktif = true
            order by atama.servisTalebi.talepTarihi desc
            """)
    List<ServisTalebi> findAllAssignedToTechnician(@Param("teknikPersonelId") Long teknikPersonelId);

    @Query("""
            select talep
            from ServisTalebi talep
            where talep.id = :talepId
              and exists (
                  select atama.id
                  from PersonelAtamasi atama
                  where atama.servisTalebi = talep
                    and atama.teknikPersonel.id = :teknikPersonelId
                    and atama.aktif = true
              )
            """)
    Optional<ServisTalebi> findAssignedToTechnician(
            @Param("talepId") Long talepId,
            @Param("teknikPersonelId") Long teknikPersonelId);
}
