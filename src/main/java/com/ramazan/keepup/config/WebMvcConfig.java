package com.ramazan.keepup.config;

import com.ramazan.keepup.service.DosyaDepolamaService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final DosyaDepolamaService dosyaDepolamaService;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry kayit) {
        // /uploads/** → keepup.upload-dir klasöründeki yüklenen fotoğraflar
        kayit.addResourceHandler("/uploads/**")
                .addResourceLocations(dosyaDepolamaService.getYuklemeKlasoru().toUri().toString());
    }
}
