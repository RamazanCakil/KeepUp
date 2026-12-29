package com.ramazan.keepup.service;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Bir rotanın hangi ilde olduğunu koordinatlarından bulur (iller.txt). Dışarıdaki bir harita servisine sorulmaz.
 * Sınırlar yaklaşık 1 km hassastır: il sınırının hemen dibindeki bir nokta komşu ilde sayılabilir.
 */
@Service
@RequiredArgsConstructor
public class IlService {

    /** Çizilen kıyının dışında kalan sahil ve köprü noktaları bu uzaklığa kadar en yakın ile sayılır. */
    private static final double KIYI_PAYI_KM = 10;
    private static final double DERECE_KM = 111.32;

    public record Il(int plaka, String ad) { }

    /** halkalar: her biri [enlem, boylam] noktalarından oluşan kapalı çizgiler */
    private record Sinir(Il il, List<double[][]> halkalar) { }

    private static final List<Sinir> SINIRLAR = oku();
    private static final List<Il> ILLER = SINIRLAR.stream().map(Sinir::il)
            .sorted(Comparator.comparing(Il::ad, Collator.getInstance(Locale.forLanguageTag("tr")))).toList();

    private final KonumGizliligi konumGizliligi;

    /** Alfabetik il listesi */
    public List<Il> getIller() {
        return ILLER;
    }

    /** Rota bu ilde başlıyor ya da bitiyor mu? */
    public boolean ildeMi(String koordinatlarJson, int plaka) {
        List<double[]> noktalar = konumGizliligi.oku(koordinatlarJson);
        return !noktalar.isEmpty() && (plakaBul(noktalar.getFirst()) == plaka || plakaBul(noktalar.getLast()) == plaka);
    }

    /** Noktanın bulunduğu ilin plakası; Türkiye dışındaysa 0 */
    static int plakaBul(double[] nokta) {
        for (Sinir s : SINIRLAR) if (icindeMi(s, nokta)) return s.il().plaka();
        int enYakin = 0;
        double enAz = KIYI_PAYI_KM;
        for (Sinir s : SINIRLAR) {
            double km = uzaklikKm(s, nokta);
            if (km < enAz) { enAz = km; enYakin = s.il().plaka(); }
        }
        return enYakin;
    }

    /** Noktadan çıkan yatay bir ışın sınırı tek sayıda kesiyorsa nokta içeridedir. */
    private static boolean icindeMi(Sinir s, double[] n) {
        boolean icinde = false;
        for (double[][] h : s.halkalar()) {
            for (int i = 0, j = h.length - 1; i < h.length; j = i++) {
                if ((h[i][0] > n[0]) != (h[j][0] > n[0])
                        && n[1] < (h[j][1] - h[i][1]) * (n[0] - h[i][0]) / (h[j][0] - h[i][0]) + h[i][1]) icinde = !icinde;
            }
        }
        return icinde;
    }

    private static double uzaklikKm(Sinir s, double[] n) {
        double enAz = Double.MAX_VALUE, boylamKm = DERECE_KM * Math.cos(Math.toRadians(n[0]));
        for (double[][] h : s.halkalar()) {
            for (int i = 1; i < h.length; i++) {
                // Nokta merkezde olacak şekilde km cinsinden düzlem; kenarın merkeze en yakın yeri
                double ax = (h[i - 1][1] - n[1]) * boylamKm, ay = (h[i - 1][0] - n[0]) * DERECE_KM;
                double dx = (h[i][1] - n[1]) * boylamKm - ax, dy = (h[i][0] - n[0]) * DERECE_KM - ay;
                double boy = dx * dx + dy * dy;
                double t = boy == 0 ? 0 : Math.clamp(-(ax * dx + ay * dy) / boy, 0, 1);
                enAz = Math.min(enAz, Math.hypot(ax + t * dx, ay + t * dy));
            }
        }
        return enAz;
    }

    private static List<Sinir> oku() {
        try {
            List<Sinir> sinirlar = new ArrayList<>();
            for (String satir : new ClassPathResource("iller.txt").getContentAsString(StandardCharsets.UTF_8).split("\\R")) {
                if (satir.isBlank() || satir.startsWith("#")) continue;
                String[] p = satir.split(";");
                List<double[][]> halkalar = new ArrayList<>();
                for (String halka : p[2].split("\\|")) {
                    String[] noktalar = halka.split(" ");
                    double[][] h = new double[noktalar.length][];
                    for (int i = 0; i < h.length; i++) {
                        String[] n = noktalar[i].split(",");
                        h[i] = new double[]{Double.parseDouble(n[0]), Double.parseDouble(n[1])};
                    }
                    halkalar.add(h);
                }
                sinirlar.add(new Sinir(new Il(Integer.parseInt(p[0]), p[1]), halkalar));
            }
            return List.copyOf(sinirlar);
        } catch (IOException e) {
            throw new UncheckedIOException("iller.txt okunamadı", e);
        }
    }
}
