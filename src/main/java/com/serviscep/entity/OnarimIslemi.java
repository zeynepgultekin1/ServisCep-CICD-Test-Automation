package com.serviscep.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "onarim_islemleri")
public class OnarimIslemi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servis_talebi_id", nullable = false)
    private ServisTalebi servisTalebi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teknik_personel_id", nullable = false)
    private Kullanici teknikPersonel;

    @Column(name = "ariza_tespit", nullable = false, length = 2000)
    private String arizaTespit;

    @Column(name = "yapilan_islem", nullable = false, length = 2000)
    private String yapilanIslem;

    @Column(name = "maliyet", nullable = false, precision = 12, scale = 2)
    private BigDecimal maliyet;

    @Column(name = "islem_tarihi", nullable = false, updatable = false)
    private LocalDateTime islemTarihi;

    protected OnarimIslemi() {
    }

    public OnarimIslemi(ServisTalebi servisTalebi, Kullanici teknikPersonel,
                        String arizaTespit, String yapilanIslem, BigDecimal maliyet) {
        this.servisTalebi = servisTalebi;
        this.teknikPersonel = teknikPersonel;
        this.arizaTespit = arizaTespit;
        this.yapilanIslem = yapilanIslem;
        this.maliyet = maliyet;
    }

    @PrePersist
    void islemTarihiniAyarla() {
        if (islemTarihi == null) {
            islemTarihi = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public ServisTalebi getServisTalebi() {
        return servisTalebi;
    }

    public Kullanici getTeknikPersonel() {
        return teknikPersonel;
    }

    public String getArizaTespit() {
        return arizaTespit;
    }

    public String getYapilanIslem() {
        return yapilanIslem;
    }

    public BigDecimal getMaliyet() {
        return maliyet;
    }

    public LocalDateTime getIslemTarihi() {
        return islemTarihi;
    }
}
