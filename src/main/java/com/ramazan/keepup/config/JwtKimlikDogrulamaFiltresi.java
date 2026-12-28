package com.ramazan.keepup.config;

import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Her istekte imzalı oturum token'ını okur (Authorization: Bearer ... veya keepup_token çerezi)
 * ve geçerliyse kullanıcıyı Spring Security context'ine koyar.
 */
@Component
@RequiredArgsConstructor
public class JwtKimlikDogrulamaFiltresi extends OncePerRequestFilter {

    private final KullaniciRepository kullaniciRepository;
    private final TokenService tokenService;

    public static final String YONETICI = "ROLE_ADMIN";

    /** Trafik kaydına (application-yayin.properties) üye numarasını yazan istek özelliği */
    public static final String TRAFIK_KULLANICI = "keepup.kullaniciId";

    private static final List<String> ATLANAN_YOLLAR = List.of(
            "/css/", "/js/", "/images/", "/uploads/", "/favicon.ico"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest istek) {
        String yol = istek.getRequestURI();
        return ATLANAN_YOLLAR.stream().anyMatch(yol::startsWith);
    }

    /** Hata sayfalarında da giriş yapan kullanıcı bilinsin (header doğru görünsün). */
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest istek,
                                    HttpServletResponse yanit,
                                    FilterChain filtreZinciri) throws ServletException, IOException {
        String token = tokenAyikla(istek);
        if (StringUtils.hasText(token)) {
            tokenService.dogrula(token)
                    .ifPresent(oturum -> kullaniciRepository.findById(oturum.kullaniciId())
                            .filter(kullanici -> kullanici.getSilinmeZamani() == null && kullanici.getAskiyaAlinmaZamani() == null
                                    && !kullanici.isDogrulamaBekliyor() && tokenService.oturumGecerliMi(oturum, kullanici))
                            .ifPresent(kullanici -> kimlikDogrula(kullanici, oturum, istek)));
        }
        filtreZinciri.doFilter(istek, yanit);
    }

    private void kimlikDogrula(Kullanici kullanici, TokenService.Oturum oturum, HttpServletRequest istek) {
        // Yönetici yetkisi yalnızca iki adımlı girişle açılan oturumda verilir; diğerleri normal üye gibi çalışır
        boolean yonetici = "ADMIN".equals(kullanici.getRol()) && oturum.ikiAdimli() && kullanici.getTotpAnahtari() != null;
        var yetkiler = List.of(new SimpleGrantedAuthority(yonetici ? YONETICI : "ROLE_USER"));
        istek.setAttribute(TRAFIK_KULLANICI, kullanici.getId());
        var kimlikDogrulama = new UsernamePasswordAuthenticationToken(kullanici, null, yetkiler);
        SecurityContextHolder.getContext().setAuthentication(kimlikDogrulama);
    }

    private String tokenAyikla(HttpServletRequest istek) {
        String baslikBilgisi = istek.getHeader("Authorization");
        if (StringUtils.hasText(baslikBilgisi) && baslikBilgisi.startsWith("Bearer ")) {
            return baslikBilgisi.substring(7).trim();
        }
        if (istek.getCookies() != null) {
            for (Cookie c : istek.getCookies()) {
                if (TokenService.CEREZ_ADI.equals(c.getName()) && StringUtils.hasText(c.getValue())) {
                    return c.getValue().trim();
                }
            }
        }
        return null;
    }
}
