package com.ramazan.keepup.service;

import com.ramazan.keepup.data_transfer.AcilKisiBilgisi;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.AcilKisi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.AcilKisiRepository;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Profildeki "Acil Durum Numaralarım". Mesajı KeepUp göndermez; üyenin telefonundaki mesaj uygulaması bu numaralarla açılır. */
@Service
@RequiredArgsConstructor
public class AcilKisiService {

    public static final int EN_COK = 5;

    private final AcilKisiRepository acilKisiRepository;
    private final KullaniciRepository kullaniciRepository;

    public List<AcilKisiBilgisi> getKisiler(Kullanici ben) {
        return acilKisiRepository.findByKullaniciIdOrderById(ben.getId()).stream().map(AcilKisiBilgisi::of).toList();
    }

    /** Listenin tamamını değiştirir. */
    @Transactional
    public List<AcilKisiBilgisi> kaydet(Kullanici ben, List<AcilKisiBilgisi> kisiler) {
        if (kisiler.size() > EN_COK) throw new HataliIstekException("En çok " + EN_COK + " numara kaydedebilirsin.");
        List<AcilKisiBilgisi> temiz = new ArrayList<>();
        for (AcilKisiBilgisi k : kisiler) {
            String ad = k == null || k.ad() == null ? "" : k.ad().trim();
            if (ad.isEmpty() || ad.length() > 60) throw new HataliIstekException("Her numara için bir ad yaz (en çok 60 harf).");
            String telefon = telefonuDuzelt(k.telefon());
            if (temiz.stream().anyMatch(t -> t.telefon().equals(telefon))) throw new HataliIstekException("Aynı numarayı iki kez yazdın: " + ad);
            temiz.add(new AcilKisiBilgisi(ad, telefon));
        }
        kullaniciRepository.kilitleyerekBul(ben.getId()); // iki cihazdan aynı anda kaydedilirse listeler karışmasın
        acilKisiRepository.kullaniciylaSil(ben.getId());
        acilKisiRepository.saveAll(temiz.stream().map(k -> AcilKisi.builder().kullanici(kullaniciRepository.getReferenceById(ben.getId()))
                .ad(k.ad()).telefon(k.telefon()).build()).toList());
        return temiz;
    }

    /** 0532 123 45 67, 532..., 90532..., 0090532... ve +90532... aynı numaradır; başka ülkeler + ya da 00 ile yazılır. */
    static String telefonuDuzelt(String yazilan) {
        String t = yazilan == null ? "" : yazilan.replaceAll("[\\s().-]", "");
        if (t.startsWith("00")) t = "+" + t.substring(2);
        else if (t.matches("0[2-5]\\d{9}")) t = "+9" + t;
        else if (t.matches("5\\d{9}")) t = "+90" + t;
        else if (t.matches("90[2-5]\\d{9}")) t = "+" + t;
        boolean gecerli = t.startsWith("+90") ? t.matches("\\+90[2-5]\\d{9}") : t.matches("\\+[1-9]\\d{7,14}");
        if (!gecerli) throw new HataliIstekException("Telefon numarası geçersiz. Örnek: 0532 123 45 67");
        return t;
    }
}
