package com.ramazan.keepup.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Şifre doğru ama girişten önce bir adım daha gerekiyor. Giriş ekranı hangisi olduğunu "neden" alanından anlar. */
@Getter
@ResponseStatus(HttpStatus.FORBIDDEN)
public class GirisEngeliException extends RuntimeException {

    public enum Neden { EPOSTA_DOGRULANMADI, KOSULLAR_ONAYLANMADI, IKI_ADIM }

    private final Neden neden;

    public GirisEngeliException(Neden neden, String mesaj) {
        super(mesaj);
        this.neden = neden;
    }
}
