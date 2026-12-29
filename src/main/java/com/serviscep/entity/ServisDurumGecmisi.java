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
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "servis_durum_gecmisi")
public class ServisDurumGecmisi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servis_talebi_id", nullable = false)
    private ServisTalebi servisTalebi;

    @Enumerated(EnumType.STRING)
    @Column(name = "onceki_durum", length = 30)
    private ServisDurumu oncekiDurum;

    @Enumerated(EnumType.STRING)
    @Column(name = "yeni_durum", nullable = false, length = 30)
    private ServisDurumu yeniDurum;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "islem_yapan_id", nullable = false)
    private Kullanici islemYapan;

    @Column(name = "aciklama", length = 1000)
    private String aciklama;

    @Column(name = "degisiklik_tarihi", nullable = false, updatable = false)
    private LocalDateTime degisiklikTarihi;

    protected ServisDurumGecmisi() {
    }

    public ServisDurumGecmisi(ServisTalebi servisTalebi, ServisDurumu oncekiDurum,
                              ServisDurumu yeniDurum, Kullanici islemYapan, String aciklama) {
        this.servisTalebi = servisTalebi;
        this.oncekiDurum = oncekiDurum;
        this.yeniDurum = yeniDurum;
        this.islemYapan = islemYapan;
        this.aciklama = aciklama;
    }

    @PrePersist
    void degisiklikTarihiniAyarla() {
        if (degisiklikTarihi == null) {
            degisiklikTarihi = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public ServisTalebi getServisTalebi() {
        return servisTalebi;
    }

    public ServisDurumu getOncekiDurum() {
        return oncekiDurum;
    }

    public ServisDurumu getYeniDurum() {
        return yeniDurum;
    }

    public Kullanici getIslemYapan() {
        return islemYapan;
    }

    public String getAciklama() {
        return aciklama;
    }

    public LocalDateTime getDegisiklikTarihi() {
        return degisiklikTarihi;
    }
}
