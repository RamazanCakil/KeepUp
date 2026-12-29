package com.ramazan.keepup.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Başkasına gösterilen gönderilerin rotasından başlangıç ve bitiş çevresini çıkarır; orası çoğu zaman kişinin evidir.
 * Etkinlik olarak paylaşılan rotalar kırpılmaz, herkes tamamını görür. Kırpma sunucuda yapılır, gizlenen noktalar tarayıcıya hiç gitmez.
 *
 * Gizli bölge, merkezi gerçek noktadan 50-200 m kaydırılmış 400 m yarıçaplı bir dairedir: gerçek noktanın en az 200 m
 * çevresi her zaman gizlidir. Merkez kaydırılmasaydı, dairenin kenarında biten birkaç rotadan ev hesaplanabilirdi.
 * Kayma, noktanın bulunduğu bölgeye göre sabittir; aynı yerden başlayan bütün rotalar aynı daireyle kırpılır.
 */
@Component
@Slf4j
public class KonumGizliligi {

    static final double YARICAP_M = 400, EN_AZ_KAYMA_M = 50, EN_COK_KAYMA_M = 200;
    private static final double ORNEK_ARALIGI_M = 20;
    private static final double DERECE_M = 111_320;
    private static final String BOS = "[]";

    private final JsonMapper json = JsonMapper.builder().build();
    private final byte[] anahtar;

    public KonumGizliligi(@Value("${keepup.auth.secret:}") String gizliAnahtar) {
        if (gizliAnahtar.isBlank()) {
            anahtar = new byte[32];
            new SecureRandom().nextBytes(anahtar);
        } else {
            anahtar = gizliAnahtar.trim().getBytes(StandardCharsets.UTF_8);
        }
    }

    /** [[enlem, boylam], ...] metnini kırpar. Okunamayan ya da tamamı gizli bölgede kalan rota için "[]" döner. */
    public String kirp(String koordinatlarJson) {
        List<double[]> noktalar = oku(koordinatlarJson);
        if (noktalar.size() < 2) return BOS;
        double[] bas = daireMerkezi(noktalar.getFirst()), son = daireMerkezi(noktalar.getLast());

        List<double[]> kalan = new ArrayList<>();
        for (int i = 0; i < noktalar.size(); i++) {
            double[] nokta = noktalar.get(i);
            boolean gizli = gizliMi(nokta, bas, son);
            if (i > 0) {
                double[] onceki = noktalar.get(i - 1);
                // Uzun düz bir çizginin yalnızca gizli bölgedeki parçası kesilsin, tamamı kaybolmasın
                if (gizli || gizliMi(onceki, bas, son)) gorunenParcalariEkle(onceki, nokta, bas, son, kalan);
            }
            if (!gizli) kalan.add(nokta);
        }
        return kalan.size() < 2 ? BOS : yaz(kalan);
    }

    private static void gorunenParcalariEkle(double[] a, double[] b, double[] bas, double[] son, List<double[]> kalan) {
        int adet = (int) Math.min(5000, Math.ceil(metre(a, b) / ORNEK_ARALIGI_M));
        double[] oncekiGorunen = a;
        boolean parcaBasladi = !gizliMi(a, bas, son); // a görünüyorsa zaten eklendi
        for (int i = 1; i < adet; i++) {
            double oran = (double) i / adet;
            double[] ara = {a[0] + (b[0] - a[0]) * oran, a[1] + (b[1] - a[1]) * oran};
            if (gizliMi(ara, bas, son)) {
                if (parcaBasladi) kalan.add(oncekiGorunen);
                parcaBasladi = false;
            } else {
                if (!parcaBasladi) kalan.add(ara);
                parcaBasladi = true;
                oncekiGorunen = ara;
            }
        }
    }

    private static boolean gizliMi(double[] nokta, double[] bas, double[] son) {
        return metre(nokta, bas) < YARICAP_M || metre(nokta, son) < YARICAP_M;
    }

    private double[] daireMerkezi(double[] nokta) {
        // Yaklaşık 200 metrelik kareler: GPS her seferinde birkaç metre oynasa da çoğunlukla aynı daire çıkar
        byte[] ozet = ozet("gizli-bolge|" + Math.round(nokta[0] * 500) + "|" + Math.round(nokta[1] * 500));
        ByteBuffer b = ByteBuffer.wrap(ozet);
        double aci = (b.getInt() & 0xFFFFFFFFL) / 4294967296.0 * 2 * Math.PI;
        double kayma = EN_AZ_KAYMA_M + (b.getInt() & 0xFFFFFFFFL) / 4294967296.0 * (EN_COK_KAYMA_M - EN_AZ_KAYMA_M);
        return new double[]{
                nokta[0] + kayma * Math.cos(aci) / DERECE_M,
                nokta[1] + kayma * Math.sin(aci) / (DERECE_M * Math.max(0.01, Math.cos(Math.toRadians(nokta[0]))))};
    }

    private byte[] ozet(String veri) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(anahtar, "HmacSHA256"));
            return mac.doFinal(veri.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Gizli bölge hesaplanamadı", e);
        }
    }

    static double metre(double[] a, double[] b) {
        double dLat = Math.toRadians(b[0] - a[0]), dLng = Math.toRadians(b[1] - a[1]);
        double x = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.pow(Math.sin(dLng / 2), 2);
        return 6_371_000 * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
    }

    /** Okunamazsa boş liste döner. */
    List<double[]> oku(String metin) {
        if (metin == null || metin.isBlank()) return List.of();
        try {
            List<double[]> noktalar = new ArrayList<>();
            for (double[] n : json.readValue(metin, double[][].class)) {
                if (n == null || n.length < 2 || !Double.isFinite(n[0]) || !Double.isFinite(n[1])) return List.of();
                noktalar.add(new double[]{n[0], n[1]}); // varsa yükseklik ya da saat bilgisi başkasına gitmesin
            }
            return noktalar;
        } catch (Exception e) {
            log.warn("Rota koordinatları okunamadı, başkalarına gösterilmeyecek");
            return List.of();
        }
    }

    private static String yaz(List<double[]> noktalar) {
        StringBuilder sb = new StringBuilder("[");
        for (double[] n : noktalar) {
            if (sb.length() > 1) sb.append(',');
            sb.append('[').append(yuvarla(n[0])).append(',').append(yuvarla(n[1])).append(']');
        }
        return sb.append(']').toString();
    }

    private static double yuvarla(double d) {
        return Math.round(d * 1e6) / 1e6;
    }
}
