package com.serviscep.repository;

import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.RolAdi;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolRepository extends JpaRepository<Rol, Long> {

    Optional<Rol> findByRolAdi(RolAdi rolAdi);
}
