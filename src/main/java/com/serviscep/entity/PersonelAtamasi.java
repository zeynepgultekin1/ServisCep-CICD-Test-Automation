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
import java.time.LocalDateTime;

@Entity
@Table(name = "personel_atamalari")
public class PersonelAtamasi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servis_talebi_id", nullable = false)
    private ServisTalebi servisTalebi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teknik_personel_id", nullable = false)
    private Kullanici teknikPersonel;

    @Column(name = "atama_tarihi", nullable = false, updatable = false)
    private LocalDateTime atamaTarihi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atayan_yonetici_id", nullable = false)
    private Kullanici atayanYonetici;

    @Column(name = "aktif", nullable = false)
    private boolean aktif = true;

    protected PersonelAtamasi() {
    }

    public PersonelAtamasi(ServisTalebi servisTalebi, Kullanici teknikPersonel, Kullanici atayanYonetici) {
        this.servisTalebi = servisTalebi;
        this.teknikPersonel = teknikPersonel;
        this.atayanYonetici = atayanYonetici;
    }

    @PrePersist
    void atamaTarihiniAyarla() {
        if (atamaTarihi == null) {
            atamaTarihi = LocalDateTime.now();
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

    public LocalDateTime getAtamaTarihi() {
        return atamaTarihi;
    }

    public Kullanici getAtayanYonetici() {
        return atayanYonetici;
    }

    public boolean isAktif() {
        return aktif;
    }

    public void setAktif(boolean aktif) {
        this.aktif = aktif;
    }
}
