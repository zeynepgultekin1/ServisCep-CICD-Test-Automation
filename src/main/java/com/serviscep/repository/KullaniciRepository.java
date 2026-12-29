package com.serviscep.repository;

import com.serviscep.entity.Kullanici;
import com.serviscep.entity.enums.RolAdi;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KullaniciRepository extends JpaRepository<Kullanici, Long> {

    Optional<Kullanici> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Kullanici> findByIdAndRolRolAdi(Long id, RolAdi rolAdi);
}
