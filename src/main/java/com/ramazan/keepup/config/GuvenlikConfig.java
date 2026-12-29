package com.ramazan.keepup.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class GuvenlikConfig {

    /** Tarayıcı yalnızca buradaki adreslerden içerik yükler ve yalnızca buralara veri gönderir. */
    private static final String ICERIK_POLITIKASI = String.join("; ",
            "default-src 'self'",
            "script-src 'self' 'unsafe-inline'",
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data: https:",
            "connect-src 'self' https://routing.openstreetmap.de",
            "object-src 'none'", "base-uri 'self'", "form-action 'self'", "frame-ancestors 'self'");

    private final JwtKimlikDogrulamaFiltresi jwtKimlikDogrulamaFiltresi;

    @Bean
    public PasswordEncoder sifreKodlayici() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain guvenlikFiltreZinciri(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .headers(basliklar -> basliklar
                .frameOptions(cerceve -> cerceve.sameOrigin())
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(false))
                .contentSecurityPolicy(csp -> csp.policyDirectives(ICERIK_POLITIKASI))
                // OpenStreetMap harita sunucusu hangi siteden gelindiğini (Referer) görmek ister
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .permissionsPolicyHeader(izin -> izin.policy("geolocation=(self), camera=(), microphone=(), payment=()")))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .logout(logout -> logout.disable())
            .authorizeHttpRequests(auth -> auth
                // Giriş gerektiren sayfalar
                .requestMatchers(
                    "/profile", "/profile/edit", "/profile/followers", "/profile/following", "/search", "/iki-adim", "/bildirimler", "/events/*/edit", "/events/*/emergencies",
                    "/routes/create", "/routes/*/share", "/routes/*/gpx",
                    "/chat", "/chat/**",
                    "/live", "/live/**",
                    "/activity-history", "/activities/**"
                ).authenticated()

                // Yönetici araçları
                .requestMatchers("/api/database/**", "/api/admin/**", "/h2-console/**").hasRole("ADMIN")

                // Herkese açık okuma uç noktaları
                .requestMatchers(HttpMethod.GET,
                    "/api/posts/**", "/api/comments/**",
                    "/api/events", "/api/events/*", "/api/events/*/status",
                    "/api/users/*/profile", "/api/users/*/posts", "/api/users/*/events", "/api/users/*/activities", "/api/users/*/routes", "/api/users/*/statistics",
                    "/api/premium"
                ).permitAll()
                .requestMatchers("/api/auth/iki-adim/**").authenticated()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/premium/iyzico-webhook").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/shared-location").permitAll() // yakın üye olmayabilir; bağlantıdaki anahtar yeterli

                // Diğer tüm API çağrıları giriş ister (yorum, beğeni, katıl, mesaj, rota kaydet...)
                .requestMatchers("/api/**").authenticated()

                // Geri kalan sayfalar (akış, rotalar, gönderi/etkinlik detayı, login, statik dosyalar) açık
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex.authenticationEntryPoint(loginGirisNoktasi()))
            .addFilterBefore(jwtKimlikDogrulamaFiltresi, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Giriş yapmamış kullanıcı korumalı bir yere gelirse:
     *  - API çağrısıysa 401 JSON döner (sayfadaki JS login'e yönlendirir)
     *  - Sayfaysa /login?redirect=... adresine yönlendirilir
     */
    private AuthenticationEntryPoint loginGirisNoktasi() {
        return (istek, yanit, yetkiHatasi) -> {
            String uri = istek.getRequestURI();
            if (uri.startsWith("/api/")) {
                yanit.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                yanit.setContentType("application/json;charset=UTF-8");
                yanit.getWriter().write("{\"basarili\":false,\"durum\":401,\"mesaj\":\"Bu işlem için giriş yapmalısınız.\",\"girisGerekli\":true}");
                return;
            }
            String hedef = uri + (istek.getQueryString() != null ? "?" + istek.getQueryString() : "");
            yanit.sendRedirect("/login?redirect=" + URLEncoder.encode(hedef, StandardCharsets.UTF_8));
        };
    }
}
