package com.serviscep.entity;

import com.serviscep.entity.enums.ServisDurumu;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "servis_talepleri", uniqueConstraints = {
        @UniqueConstraint(name = "uk_servis_talepleri_talep_no", columnNames = "talep_no")
})
public class ServisTalebi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "talep_no", nullable = false, length = 40)
    private String talepNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "musteri_id", nullable = false)
    private Kullanici musteri;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cihaz_id", nullable = false)
    private Cihaz cihaz;

    @Column(name = "ariza_aciklamasi", nullable = false, length = 2000)
    private String arizaAciklamasi;

    @Enumerated(EnumType.STRING)
    @Column(name = "durum", nullable = false, length = 30)
    private ServisDurumu durum = ServisDurumu.BEKLEMEDE;

    @Column(name = "talep_tarihi", nullable = false, updatable = false)
    private LocalDateTime talepTarihi;

    @Column(name = "son_guncelleme_tarihi", nullable = false)
    private LocalDateTime sonGuncellemeTarihi;

    protected ServisTalebi() {
    }

    public ServisTalebi(String talepNo, Kullanici musteri, Cihaz cihaz, String arizaAciklamasi) {
        this.talepNo = talepNo;
        this.musteri = musteri;
        this.cihaz = cihaz;
        this.arizaAciklamasi = arizaAciklamasi;
    }

    @PrePersist
    void tarihleriAyarla() {
        LocalDateTime simdi = LocalDateTime.now();
        if (talepTarihi == null) {
            talepTarihi = simdi;
        }
        if (sonGuncellemeTarihi == null) {
            sonGuncellemeTarihi = simdi;
        }
    }

    @PreUpdate
    void sonGuncellemeTarihiniAyarla() {
        sonGuncellemeTarihi = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getTalepNo() {
        return talepNo;
    }

    public Kullanici getMusteri() {
        return musteri;
    }

    public Cihaz getCihaz() {
        return cihaz;
    }

    public String getArizaAciklamasi() {
        return arizaAciklamasi;
    }

    public ServisDurumu getDurum() {
        return durum;
    }

    public LocalDateTime getTalepTarihi() {
        return talepTarihi;
    }

    public LocalDateTime getSonGuncellemeTarihi() {
        return sonGuncellemeTarihi;
    }

    public void setArizaAciklamasi(String arizaAciklamasi) {
        this.arizaAciklamasi = arizaAciklamasi;
    }

    public void setDurum(ServisDurumu durum) {
        this.durum = durum;
    }
}
