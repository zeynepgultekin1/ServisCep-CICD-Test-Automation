package com.serviscep.entity;

import com.serviscep.entity.enums.RolAdi;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "roller", uniqueConstraints = {
        @UniqueConstraint(name = "uk_roller_rol_adi", columnNames = "rol_adi")
})
public class Rol {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol_adi", nullable = false, length = 30)
    private RolAdi rolAdi;

    protected Rol() {
    }

    public Rol(RolAdi rolAdi) {
        this.rolAdi = rolAdi;
    }

    public Long getId() {
        return id;
    }

    public RolAdi getRolAdi() {
        return rolAdi;
    }
}
