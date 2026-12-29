package com.ramazan.keepup.config;

import com.ramazan.keepup.service.DosyaDepolamaService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final DosyaDepolamaService dosyaDepolamaService;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry kayit) {
        // /uploads/** → keepup.upload-dir klasöründeki yüklenen fotoğraflar
        kayit.addResourceHandler("/uploads/**")
                .addResourceLocations(dosyaDepolamaService.getYuklemeKlasoru().toUri().toString())
                // Dosya adı her yüklemede yenidir, içerik değişmez. private: aradaki ortak önbellekler saklamasın
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate().immutable());
    }
}
