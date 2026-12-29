package com.serviscep.repository;

import com.serviscep.entity.PersonelAtamasi;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonelAtamasiRepository extends JpaRepository<PersonelAtamasi, Long> {

    Optional<PersonelAtamasi> findByServisTalebiIdAndAktifTrue(Long servisTalebiId);
}
