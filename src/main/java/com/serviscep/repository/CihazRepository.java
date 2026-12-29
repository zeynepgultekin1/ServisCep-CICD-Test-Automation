package com.serviscep.repository;

import com.serviscep.entity.Cihaz;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CihazRepository extends JpaRepository<Cihaz, Long> {

    List<Cihaz> findAllByKullaniciIdOrderByKayitTarihiDesc(Long kullaniciId);

    Optional<Cihaz> findByIdAndKullaniciId(Long id, Long kullaniciId);
}
