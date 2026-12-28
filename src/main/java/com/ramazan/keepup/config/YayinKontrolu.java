package com.ramazan.keepup.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Yalnızca yayında (yayin profili) çalışır: tehlikeli ya da eksik bir ayar varsa uygulama açılmaz ve nedenini yazar.
 * Örneğin iyzico test adresiyle yayına çıkılırsa herkes test kartıyla bedava Premium alabilirdi.
 * BeanFactoryPostProcessor olduğu için veritabanına bağlanmadan, her şeyden önce çalışır.
 */
@Component
@Profile("yayin")
public class YayinKontrolu implements BeanFactoryPostProcessor, EnvironmentAware {

    private static final List<String> YASAL_SAYFALAR = List.of("gizlilik", "kullanim-kosullari", "mesafeli-satis", "iade", "hakkimizda");

    private Environment ortam;

    @Override
    public void setEnvironment(Environment ortam) {
        this.ortam = ortam;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory fabrika) {
        List<String> sorunlar = sorunlar(ortam);
        for (String sayfa : YASAL_SAYFALAR) {
            if (cevapsizNotVar(sayfa)) sorunlar.add("templates/yasal/" + sayfa + ".html içinde cevaplanmamış [... SORULACAK] notu var");
        }
        if (!sorunlar.isEmpty()) {
            throw new IllegalStateException("Yayin ayarlari eksik, uygulama acilmadi (gizli.properties):\n - " + String.join("\n - ", sorunlar));
        }
    }

    static List<String> sorunlar(Environment o) {
        boolean satisAcik = !oku(o, "keepup.iyzico.api-key").isEmpty() && !oku(o, "keepup.iyzico.secret-key").isEmpty();
        List<String> sorunlar = new ArrayList<>();
        if (oku(o, "keepup.auth.secret").length() < 32) sorunlar.add("keepup.auth.secret en az 32 karakter olmalı");
        if (!oku(o, "keepup.site-url").startsWith("https://")) sorunlar.add("keepup.site-url https:// ile başlamalı");
        if (oku(o, "spring.datasource.password").length() < 12) sorunlar.add("keepup.db.sifre en az 12 karakter olmalı");
        if (satisAcik && !oku(o, "keepup.iyzico.base-url").equals("https://api.iyzipay.com")) {
            sorunlar.add("keepup.iyzico.base-url canlı adres olmalı: https://api.iyzipay.com (satışı kapalı tutmak için iyzico anahtarlarını boş bırak)");
        }
        for (String alan : List.of("sunucu", "kullanici", "sifre")) {
            if (oku(o, "keepup.posta." + alan).isEmpty()) sorunlar.add("keepup.posta." + alan + " boş (doğrulama ve \"Şifremi unuttum\" e-postaları için)");
        }
        if (oku(o, "keepup.eposta-dogrulama").equals("false")) sorunlar.add("keepup.eposta-dogrulama yayında kapatılamaz");
        List<String> zorunlu = new ArrayList<>(List.of("unvan", "adres", "eposta", "sunucu", "eposta-firmasi"));
        if (satisAcik) zorunlu.addAll(List.of("telefon", "kep"));
        for (String alan : zorunlu) {
            if (oku(o, "keepup.satici." + alan).isEmpty()) sorunlar.add("keepup.satici." + alan + " boş");
        }
        if (satisAcik && oku(o, "keepup.satici.vergi-no").isEmpty() && oku(o, "keepup.satici.mersis").isEmpty()) {
            sorunlar.add("keepup.satici.vergi-no ya da keepup.satici.mersis dolu olmalı");
        }
        if (!List.of("evet", "hayir").contains(oku(o, "keepup.satici.yurt-disi-aktarim"))) {
            sorunlar.add("keepup.satici.yurt-disi-aktarim evet ya da hayir olmalı: sunucu veya e-posta firması veriyi yurt dışında mı tutuyor?");
        }
        if (oku(o, "keepup.telefon-bildirimi.acik").equals("true") && !oku(o, "keepup.telefon-bildirimi.standart-sozlesme").equals("evet")) {
            sorunlar.add("keepup.telefon-bildirimi.acik=true için keepup.telefon-bildirimi.standart-sozlesme=evet olmalı: bildirimler ABD'deki sunuculardan geçer, KVKK m. 9 standart sözleşmesi gerekir");
        }
        // 5651 ek m. 4/7: sosyal ağlar yeni üyenin yaşını e-Devlet belirteciyle doğrulamak zorunda, bu henüz bağlı değil
        if (oku(o, "keepup.kayit.davet-kodu").length() < 8 && !oku(o, "keepup.kayit.herkese-acik").equals("true")) {
            sorunlar.add("keepup.kayit.davet-kodu en az 8 karakter olmalı: yaş doğrulaması bağlanana kadar kayıt yalnızca davetle açılır");
        }
        if (!oku(o, "keepup.yasal.metinler-onayli").equals("true")) {
            sorunlar.add("keepup.yasal.metinler-onayli=true değil: yasal metinler hâlâ taslak");
        }
        return sorunlar;
    }

    private static boolean cevapsizNotVar(String sayfa) {
        try {
            return new ClassPathResource("templates/yasal/" + sayfa + ".html").getContentAsString(StandardCharsets.UTF_8).contains("SORULACAK:");
        } catch (IOException e) {
            throw new IllegalStateException("Yasal sayfa okunamadı: " + sayfa, e);
        }
    }

    private static String oku(Environment ortam, String ad) {
        return ortam.getProperty(ad, "").trim();
    }
}
