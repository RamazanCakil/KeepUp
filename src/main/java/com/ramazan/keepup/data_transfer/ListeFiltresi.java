package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Set;

/**
 * Akış ve Rotalar listelerinin adresteki filtreleri. Seçilmeyen filtre null'dır (arkadaslar hiç null olmaz, false olur).
 * En yakına göre sıralamayı tarayıcı ve uygulama yapar: kişinin konumu sunucuya hiç gönderilmez.
 *
 * @param il         plaka numarası
 * @param arkadaslar yalnızca takip ettiklerim
 * @param kisi       rotalarda kişi sayısı şartı: "3".."6" ya da "yok" (şartı olmayanlar)
 * @param sirala     "yeni", "baslangic" ya da "bitis"
 */
public record ListeFiltresi(AktiviteTuru tur, Integer il, Boolean arkadaslar, String kisi, String sirala) {

    public static final String KISI_YOK = "yok", YENI = "yeni";
    private static final Set<String> KISILER = Set.of("3", "4", "5", "6", KISI_YOK), SIRALAMALAR = Set.of(YENI, "baslangic", "bitis");

    /** Adreste elle yazılmış geçersiz değer, seçilmemiş sayılır. */
    public ListeFiltresi {
        arkadaslar = Boolean.TRUE.equals(arkadaslar);
        if (il != null && (il < 1 || il > 81)) il = null;
        if (kisi != null && !KISILER.contains(kisi)) kisi = null;
        if (sirala != null && !SIRALAMALAR.contains(sirala)) sirala = null;
    }

    /** Tür düğmeleri dışında seçilmiş bir filtre var mı? */
    public boolean seciliMi() {
        return il != null || arkadaslar || kisi != null || sirala != null;
    }

    /** En yakına göre sıralamayı tarayıcı ve uygulama yapar; bunun için listenin tamamı gerekir. */
    public boolean yakinaGoreMi() {
        return "baslangic".equals(sirala) || "bitis".equals(sirala);
    }

    /** Diğer filtreler korunarak bu türün bağlantısı */
    public String turAdresi(String sayfa, AktiviteTuru yeniTur) {
        UriComponentsBuilder adres = UriComponentsBuilder.fromPath(sayfa);
        if (yeniTur != null) adres.queryParam("tur", yeniTur.name());
        if (il != null) adres.queryParam("il", il);
        if (arkadaslar) adres.queryParam("arkadaslar", true);
        if (kisi != null) adres.queryParam("kisi", kisi);
        if (sirala != null) adres.queryParam("sirala", sirala);
        return adres.toUriString();
    }
}
