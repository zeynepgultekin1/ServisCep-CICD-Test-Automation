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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "kullanicilar", uniqueConstraints = {
        @UniqueConstraint(name = "uk_kullanicilar_email", columnNames = "email")
})
public class Kullanici {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ad", nullable = false, length = 100)
    private String ad;

    @Column(name = "soyad", nullable = false, length = 100)
    private String soyad;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "sifre", nullable = false, length = 100)
    private String sifre;

    @Column(name = "telefon", length = 30)
    private String telefon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rol_id", nullable = false)
    private Rol rol;

    @Column(name = "aktif", nullable = false)
    private boolean aktif = true;

    @Column(name = "olusturma_tarihi", nullable = false, updatable = false)
    private LocalDateTime olusturmaTarihi;

    protected Kullanici() {
    }

    public Kullanici(String ad, String soyad, String email, String sifre, Rol rol) {
        this.ad = ad;
        this.soyad = soyad;
        this.email = email;
        this.sifre = sifre;
        this.rol = rol;
    }

    @PrePersist
    void olusturmaTarihiniAyarla() {
        if (olusturmaTarihi == null) {
            olusturmaTarihi = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getAd() {
        return ad;
    }

    public String getSoyad() {
        return soyad;
    }

    public String getEmail() {
        return email;
    }

    public String getSifre() {
        return sifre;
    }

    public String getTelefon() {
        return telefon;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean isAktif() {
        return aktif;
    }

    public LocalDateTime getOlusturmaTarihi() {
        return olusturmaTarihi;
    }

    public void setAd(String ad) {
        this.ad = ad;
    }

    public void setSoyad(String soyad) {
        this.soyad = soyad;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setSifre(String sifre) {
        this.sifre = sifre;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public void setAktif(boolean aktif) {
        this.aktif = aktif;
    }
}
