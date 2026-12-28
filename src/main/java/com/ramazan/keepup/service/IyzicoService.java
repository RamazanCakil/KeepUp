package com.ramazan.keepup.service;

import com.iyzipay.Options;
import com.iyzipay.model.*;
import com.iyzipay.request.CreateCheckoutFormInitializeRequest;
import com.iyzipay.request.RetrieveCheckoutFormRequest;
import com.ramazan.keepup.data_transfer.OdemeBaslatmaIstegi;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.model.OdemeDurumu;
import com.ramazan.keepup.model.PremiumOdeme;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * iyzico Ödeme Formu (Checkout Form) ile konuşan tek sınıf.
 * Kart bilgisi iyzico'nun kendi sayfasında girilir, bize hiç gelmez.
 * Belge: https://docs.iyzico.com/odeme-metotlari/odeme-formu/cf-entegrasyonu
 */
@Service
@Slf4j
public class IyzicoService {

    public record OdemeSayfasi(String token, String url) {}

    /** durum BEKLIYOR ise iyzico'dan kesin bir sonuç alınamamıştır. */
    public record OdemeSonucu(OdemeDurumu durum, String odemeNo, String siparisNo, BigDecimal tutar, String paraBirimi) {
        static OdemeSonucu belirsiz() {
            return new OdemeSonucu(OdemeDurumu.BEKLIYOR, null, null, null, null);
        }
    }

    private final Options ayarlar = new Options();
    private static final String DONUS_YOLU = "/premium/odeme-sonucu";
    private final String siteUrl;

    /** API anahtarları girilmiş mi? Girilmediyse satın alma kapalıdır. */
    @Getter
    private final boolean hazir;
    @Getter
    private final boolean testModu;

    public IyzicoService(@Value("${keepup.iyzico.api-key:}") String apiKey,
                         @Value("${keepup.iyzico.secret-key:}") String secretKey,
                         @Value("${keepup.iyzico.base-url:https://sandbox-api.iyzipay.com}") String baseUrl,
                         @Value("${keepup.site-url:http://localhost:8080}") String siteUrl) {
        ayarlar.setApiKey(apiKey.trim());
        ayarlar.setSecretKey(secretKey.trim());
        ayarlar.setBaseUrl(baseUrl.trim().replaceAll("/+$", ""));
        this.siteUrl = siteUrl.trim().replaceAll("/+$", "");
        hazir = !apiKey.isBlank() && !secretKey.isBlank();
        testModu = ayarlar.getBaseUrl().contains("sandbox");
    }

    @PostConstruct
    void durumuYaz() {
        if (!hazir) log.warn("iyzico anahtarları girilmemiş: Premium satışı kapalı (gizli.properties)");
        else if (testModu) log.warn("iyzico TEST modunda: gerçek para çekilmez. Yayında keepup.iyzico.base-url=https://api.iyzipay.com olmalı");
        else log.info("iyzico canlı modda, dönüş adresi: {}", siteUrl + DONUS_YOLU);
    }

    /**
     * Yayında her zaman sitenin adresi. Bilgisayarda denerken ise isteğin geldiği adres: telefon, bilgisayardaki
     * sunucuya IP adresiyle bağlanır ve localhost'a dönemez.
     */
    String donusAdresi(String istekAdresi) {
        return (siteUrl.startsWith("https://") || istekAdresi == null ? siteUrl : istekAdresi) + DONUS_YOLU;
    }

    /** iyzico'da ödeme sayfası açar. Başarısız olursa IllegalStateException fırlatır. */
    public OdemeSayfasi odemeSayfasiAc(PremiumOdeme odeme, Kullanici kullanici, OdemeBaslatmaIstegi bilgi, String ip, String istekAdresi) {
        String adSoyad = bilgi.getAd().trim() + " " + bilgi.getSoyad().trim();

        Buyer alici = new Buyer();
        alici.setId(String.valueOf(kullanici.getId()));
        alici.setName(bilgi.getAd().trim());
        alici.setSurname(bilgi.getSoyad().trim());
        alici.setIdentityNumber(bilgi.getTcKimlikNo());
        alici.setEmail(kullanici.getEmail());
        alici.setGsmNumber(telefonuDuzenle(bilgi.getTelefon()));
        alici.setRegistrationAddress(bilgi.getAdres().trim());
        alici.setCity(bilgi.getSehir().trim());
        alici.setCountry("Turkey");
        alici.setIp(ip);

        Address adres = new Address();
        adres.setContactName(adSoyad);
        adres.setAddress(bilgi.getAdres().trim());
        adres.setCity(bilgi.getSehir().trim());
        adres.setCountry("Turkey");

        BasketItem urun = new BasketItem();
        urun.setId("PREMIUM");
        urun.setName("KeepUp Premium");
        urun.setCategory1("Dijital üyelik");
        urun.setItemType(BasketItemType.VIRTUAL.name());
        urun.setPrice(odeme.getTutar());

        CreateCheckoutFormInitializeRequest istek = new CreateCheckoutFormInitializeRequest();
        istek.setLocale(Locale.TR.getValue());
        istek.setConversationId(odeme.getSiparisNo());
        istek.setBasketId(odeme.getSiparisNo());
        istek.setPrice(odeme.getTutar());
        istek.setPaidPrice(odeme.getTutar());
        istek.setCurrency(Currency.TRY.name());
        istek.setPaymentGroup(PaymentGroup.PRODUCT.name());
        istek.setEnabledInstallments(List.of(1)); // tek çekim
        istek.setCallbackUrl(donusAdresi(istekAdresi));
        istek.setBuyer(alici);
        istek.setShippingAddress(adres);
        istek.setBillingAddress(adres);
        istek.setBasketItems(List.of(urun));

        CheckoutFormInitialize yanit = CheckoutFormInitialize.create(istek, ayarlar);
        if (yanit == null || !Status.SUCCESS.getValue().equals(yanit.getStatus())) {
            throw new IllegalStateException("iyzico ödeme sayfası açılamadı: "
                    + (yanit == null ? "boş yanıt" : yanit.getErrorCode() + " " + yanit.getErrorMessage()));
        }
        if (!yanit.verifySignature(ayarlar.getSecretKey())) {
            throw new IllegalStateException("iyzico yanıtının imzası geçersiz");
        }
        return new OdemeSayfasi(yanit.getToken(), yanit.getPaymentPageUrl());
    }

    /** Ödemenin gerçek sonucunu iyzico'ya sorar. Tarayıcıdan gelen bilgiye asla güvenilmez. */
    public OdemeSonucu sonucuSorgula(String token) {
        RetrieveCheckoutFormRequest istek = new RetrieveCheckoutFormRequest();
        istek.setLocale(Locale.TR.getValue());
        istek.setToken(token);
        return yorumla(CheckoutForm.retrieve(istek, ayarlar), ayarlar.getSecretKey());
    }

    static OdemeSonucu yorumla(CheckoutForm yanit, String secretKey) {
        if (yanit == null || !Status.SUCCESS.getValue().equals(yanit.getStatus())) {
            log.info("iyzico sonuç vermedi: {}", yanit == null ? "boş yanıt" : yanit.getErrorCode() + " " + yanit.getErrorMessage());
            // 3D Secure'dan sonra reddedilen kart da hata olarak gelir ve bu yanıtın imzası doğrulanmaz.
            // Ret üyelik açmadığı için imzasız kabul edilebilir; diğer hatalarda sonuç hâlâ belirsizdir.
            return yanit != null && "FAILURE".equals(yanit.getPaymentStatus())
                    ? new OdemeSonucu(OdemeDurumu.BASARISIZ, yanit.getPaymentId(), null, null, null)
                    : OdemeSonucu.belirsiz();
        }
        if (!yanit.verifySignature(secretKey)) {
            log.error("iyzico sonuç yanıtının imzası geçersiz, ödeme no: {}", yanit.getPaymentId());
            return OdemeSonucu.belirsiz();
        }
        OdemeDurumu durum = switch (String.valueOf(yanit.getPaymentStatus())) {
            case "SUCCESS" -> riskDurumu(yanit.getFraudStatus());
            case "FAILURE" -> OdemeDurumu.BASARISIZ;
            default -> OdemeDurumu.BEKLIYOR;
        };
        return new OdemeSonucu(durum, yanit.getPaymentId(), yanit.getBasketId(), yanit.getPaidPrice(), yanit.getCurrency());
    }

    /** iyzico: 1 onaylı, 0 incelemede, -1 reddedildi. Ürün yalnızca 1'de teslim edilir. */
    private static OdemeDurumu riskDurumu(Integer fraudStatus) {
        if (fraudStatus != null && fraudStatus == 1) return OdemeDurumu.BASARILI;
        if (fraudStatus != null && fraudStatus == -1) return OdemeDurumu.BASARISIZ;
        return OdemeDurumu.INCELENIYOR;
    }

    /** 05321234567, 5321234567, 905321234567 → +905321234567 */
    static String telefonuDuzenle(String telefon) {
        return "+90" + telefon.substring(telefon.length() - 10);
    }
}
