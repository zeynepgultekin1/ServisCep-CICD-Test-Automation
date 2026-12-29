package com.serviscep.entity;

import com.serviscep.entity.enums.CihazTuru;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "cihazlar", uniqueConstraints = {
        @UniqueConstraint(name = "uk_cihazlar_seri_numarasi", columnNames = "seri_numarasi")
})
public class Cihaz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "kullanici_id", nullable = false)
    private Kullanici kullanici;

    @Enumerated(EnumType.STRING)
    @Column(name = "cihaz_turu", nullable = false, length = 30)
    private CihazTuru cihazTuru;

    @Column(name = "marka", nullable = false, length = 100)
    private String marka;

    @Column(name = "model", nullable = false, length = 100)
    private String model;

    @Column(name = "seri_numarasi", length = 100)
    private String seriNumarasi;

    @Column(name = "aciklama", length = 1000)
    private String aciklama;

    @Column(name = "kayit_tarihi", nullable = false, updatable = false)
    private LocalDateTime kayitTarihi;

    protected Cihaz() {
    }

    public Cihaz(Kullanici kullanici, CihazTuru cihazTuru, String marka, String model) {
        this.kullanici = kullanici;
        this.cihazTuru = cihazTuru;
        this.marka = marka;
        this.model = model;
    }

    @PrePersist
    void kayitTarihiniAyarla() {
        if (kayitTarihi == null) {
            kayitTarihi = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Kullanici getKullanici() {
        return kullanici;
    }

    public CihazTuru getCihazTuru() {
        return cihazTuru;
    }

    public String getMarka() {
        return marka;
    }

    public String getModel() {
        return model;
    }

    public String getSeriNumarasi() {
        return seriNumarasi;
    }

    public String getAciklama() {
        return aciklama;
    }

    public LocalDateTime getKayitTarihi() {
        return kayitTarihi;
    }

    public void setSeriNumarasi(String seriNumarasi) {
        this.seriNumarasi = seriNumarasi;
    }

    public void setAciklama(String aciklama) {
        this.aciklama = aciklama;
    }
}
