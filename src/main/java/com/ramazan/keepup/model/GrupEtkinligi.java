package com.ramazan.keepup.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Paylaşılan rota = Grup etkinliği.
 * Kullanıcı kayıtlı rotalarından birini seçip başlık, yer, zaman ve açıklama ekleyerek paylaşır.
 * Katılan herkes aynı grup sohbetine alınır, zamanı gelince canlı takip başlar.
 */
@Entity
@Table(name = "group_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrupEtkinligi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "route_id", nullable = false)
    private Rota rota;

    @Column(name = "title", nullable = false)
    private String baslik;

    @Column(name = "event_date") private LocalDate etkinlikTarihi;
    @Column(name = "event_time") private LocalTime etkinlikSaati;

    // Aktivite başlangıç yeri / buluşma noktası
    @Column(name = "meeting_point") private String bulusmaNoktasi;

    @Column(name = "long_description", columnDefinition = "TEXT")
    private String uzunAciklama;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false)
    private AktiviteTuru aktiviteTuru;

    @Column(name = "difficulty") @Builder.Default
    private String zorluk = "Orta";

    @Column(name = "status") @Enumerated(EnumType.STRING)
    @Builder.Default
    private EtkinlikDurumu durum = EtkinlikDurumu.PLANNED;

    @Column(name = "started_at") private LocalDateTime baslamaZamani;
    @Column(name = "completed_at") private LocalDateTime tamamlanmaZamani;

    /**
     * Organizatör iptal ettiyse zamanı. status sütununa COMPLETED yazılır, getDurum() ise CANCELLED döner: eski veritabanlarında
     * status sütunu yalnızca ilk üç değeri kabul eder.
     */
    @Column(name = "cancelled_at") private LocalDateTime iptalZamani;

    /**
     * Organizatörün paylaşırken seçtiği kişi sayısı (organizatör dahil); null ise sınırsız, yani şart yok.
     * Bu sayıya ulaşılana kadar sohbet ve aktivite başlamaz, katılanların profilleri gizli kalır.
     */
    @Column(name = "min_participants") private Integer kisiSarti;

    /** Kişi sayısına ilk ulaşıldığı an. Sonradan ayrılan olsa da grup açık kalır: üyeler birbirini görmüş, konuşmuştur. */
    @Column(name = "group_ready_at") private LocalDateTime grupTamamlanmaZamani;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "organizer_id")
    private Kullanici organizator;

    @Column(name = "organizer_full_name") private String organizatorAdSoyad;
    @Column(name = "organizer_handle") private String organizatorEtiket;
    @Column(name = "organizer_avatar_url") private String organizatorAvatarUrl;

    // Gruba katılan kullanıcılar (organizatör dahil)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "event_participants", joinColumns = @JoinColumn(name = "event_id"))
    @Builder.Default
    private List<AktiviteKatilimcisi> katilimcilar = new ArrayList<>();

    @Column(name = "created_at") private LocalDateTime olusturulmaZamani;

    @PrePersist
    public void kaydetmedenOnce() {
        if (olusturulmaZamani == null) olusturulmaZamani = LocalDateTime.now();
        if (durum == null) durum = EtkinlikDurumu.PLANNED;
        if (zorluk == null) zorluk = "Orta";
        if (organizator != null) {
            if (organizatorAdSoyad == null) organizatorAdSoyad = organizator.getAdSoyad();
            if (organizatorEtiket == null) organizatorEtiket = "@" + organizator.getKullaniciAdi();
            if (organizatorAvatarUrl == null) organizatorAvatarUrl = organizator.getAvatarUrl();
        }
    }

    public EtkinlikDurumu getDurum() {
        if (iptalZamani != null) return EtkinlikDurumu.CANCELLED;
        return durum != null ? durum : EtkinlikDurumu.PLANNED;
    }

    public void iptalEt() {
        durum = EtkinlikDurumu.COMPLETED;
        iptalZamani = LocalDateTime.now();
    }

    /** Tamamlandı ya da iptal edildi: artık katılım alınmaz, organizatörü değişmez. */
    public boolean kapandiMi() {
        return getDurum() == EtkinlikDurumu.COMPLETED || getDurum() == EtkinlikDurumu.CANCELLED;
    }

    /** Şart konan kişi sayısına henüz ulaşılmadı: sohbet ve aktivite kapalı, profiller gizli. */
    public boolean kisiBekleniyorMu() {
        return kisiSarti != null && grupTamamlanmaZamani == null;
    }

    public String getOrganizatorAdSoyad() {
        return (organizator != null && organizator.getAdSoyad() != null) ? organizator.getAdSoyad() : organizatorAdSoyad;
    }

    public String getOrganizatorEtiket() {
        return (organizator != null && organizator.getKullaniciAdi() != null) ? ("@" + organizator.getKullaniciAdi()) : organizatorEtiket;
    }

    public String getOrganizatorAvatarUrl() {
        return (organizator != null && organizator.getAvatarUrl() != null) ? organizator.getAvatarUrl() : organizatorAvatarUrl;
    }

    /** Etkinliğin başlangıç anı (tarih + saat) */
    public LocalDateTime getBaslangicZamani() {
        if (etkinlikTarihi == null) return null;
        return LocalDateTime.of(etkinlikTarihi, etkinlikSaati != null ? etkinlikSaati : LocalTime.of(9, 0));
    }

    /** Düzenleyen değişince ekranda görünen adı da değişir. */
    public void organizatoruDegistir(Kullanici yeni) {
        organizator = yeni;
        organizatorAdSoyad = yeni.getAdSoyad();
        organizatorEtiket = "@" + yeni.getKullaniciAdi();
        organizatorAvatarUrl = yeni.getAvatarUrl();
    }

    public boolean organizatorMu(Kullanici kullanici) {
        return kullanici != null && organizator != null && Objects.equals(organizator.getId(), kullanici.getId());
    }

    public boolean katilimciMi(Kullanici kullanici) {
        if (kullanici == null || katilimcilar == null) return false;
        return katilimcilar.stream().anyMatch(p -> ayniKisiMi(p, kullanici));
    }

    private static boolean ayniKisiMi(AktiviteKatilimcisi p, Kullanici kullanici) {
        return Objects.equals(p.getKullaniciId(), kullanici.getId())
                || (p.getKullaniciId() == null && p.getKullaniciAdi() != null
                    && p.getKullaniciAdi().replace("@", "").equalsIgnoreCase(kullanici.getKullaniciAdi()));
    }

    public boolean katilimciCikar(Kullanici kullanici) {
        if (kullanici == null || katilimcilar == null) return false;
        return katilimcilar.removeIf(p -> ayniKisiMi(p, kullanici));
    }

    public int getKatilimciSayisi() {
        return katilimcilar != null ? katilimcilar.size() : 0;
    }
}
