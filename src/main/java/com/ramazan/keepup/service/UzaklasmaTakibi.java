package com.ramazan.keepup.service;

import com.ramazan.keepup.model.AktiviteTuru;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Canlı takipte gruptan uzaklaşanları bulur. Birbirine aktivite türüne göre belirlenen mesafeden yakın olanlar
 * zincirleme aynı küme sayılır; en kalabalık küme "grup"tur, dışında kalanlar uzaklaşmıştır.
 * Kısa süreli ayrılıklar ve GPS sıçramaları uyarı vermesin diye ayrılık bir süre sürmelidir.
 */
@Component
public class UzaklasmaTakibi {

    public record Kisi(Long id, double lat, double lng) {}

    private final long beklemeMs;
    /** etkinlikId -> bakan kişi -> (uzakta görülen kişi -> ilk görüldüğü an). Engellemeler yüzünden herkes farklı kişileri görür. */
    private final Map<Long, Map<Long, Map<Long, Long>>> uzaktaOlanlar = new ConcurrentHashMap<>();

    public UzaklasmaTakibi(@Value("${keepup.uzaklasma.bekleme-saniye:60}") long beklemeSaniye) {
        this.beklemeMs = beklemeSaniye * 1000;
    }

    /** Grupta herkesin arasında olabilecek en büyük boşluk (metre) */
    static int esikMetre(AktiviteTuru tur) {
        return switch (tur) {
            case WALKING, HIKING -> 400;
            case RUNNING -> 600;
            case CYCLING -> 1500;
        };
    }

    /** Uyarı süresini doldurmuş olanlar ve gruba uzaklıkları (metre). kisiler: bakanın konumunu görebildikleri */
    public Map<Long, Integer> uzaklasanlar(Long etkinlikId, Long bakanId, AktiviteTuru tur, Long organizatorId, List<Kisi> kisiler) {
        Map<Long, Integer> uzaklar = gruptanUzaklar(kisiler, organizatorId, esikMetre(tur));
        Map<Long, Long> ilkGorulme = uzaktaOlanlar.computeIfAbsent(etkinlikId, id -> new ConcurrentHashMap<>())
                .computeIfAbsent(bakanId, id -> new ConcurrentHashMap<>());
        long simdi = System.currentTimeMillis();
        ilkGorulme.keySet().retainAll(uzaklar.keySet());
        uzaklar.keySet().forEach(id -> ilkGorulme.putIfAbsent(id, simdi));
        uzaklar.keySet().removeIf(id -> simdi - ilkGorulme.getOrDefault(id, simdi) < beklemeMs);
        return uzaklar;
    }

    public void etkinligiKaldir(Long etkinlikId) {
        uzaktaOlanlar.remove(etkinlikId);
    }

    /** Grubun dışında kalanların, gruptaki en yakın kişiye uzaklığı. Eşit kalabalıkta grup, organizatörün yanındakilerdir. */
    static Map<Long, Integer> gruptanUzaklar(List<Kisi> kisiler, Long organizatorId, int esikM) {
        List<Set<Kisi>> kumeler = new ArrayList<>();
        Set<Kisi> kalan = new LinkedHashSet<>(kisiler);
        while (!kalan.isEmpty()) {
            Set<Kisi> kume = new LinkedHashSet<>();
            Deque<Kisi> sira = new ArrayDeque<>(List.of(kalan.iterator().next()));
            while (!sira.isEmpty()) {
                Kisi k = sira.pop();
                if (!kalan.remove(k)) continue;
                kume.add(k);
                kalan.stream().filter(d -> metre(k, d) <= esikM).forEach(sira::push);
            }
            kumeler.add(kume);
        }
        Map<Long, Integer> uzaklar = new HashMap<>();
        if (kumeler.size() < 2) return uzaklar;
        Set<Kisi> grup = kumeler.stream().max(Comparator.<Set<Kisi>>comparingInt(Set::size)
                .thenComparing(k -> k.stream().anyMatch(x -> x.id().equals(organizatorId)))
                .thenComparing(k -> -k.stream().mapToLong(Kisi::id).min().orElse(0))).orElseThrow();
        kumeler.stream().filter(k -> k != grup).flatMap(Set::stream).forEach(k ->
                uzaklar.put(k.id(), (int) Math.round(grup.stream().mapToDouble(g -> metre(k, g)).min().orElse(0))));
        return uzaklar;
    }

    static double metre(Kisi a, Kisi b) {
        double dLat = Math.toRadians(b.lat() - a.lat()), dLng = Math.toRadians(b.lng() - a.lng());
        double x = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(a.lat())) * Math.cos(Math.toRadians(b.lat())) * Math.pow(Math.sin(dLng / 2), 2);
        return 6_371_000 * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
    }
}
