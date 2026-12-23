package com.ramazan.keepup.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class ErisimEngellendiException extends RuntimeException {
    public ErisimEngellendiException(String mesaj) {
        super(mesaj);
    }
}
