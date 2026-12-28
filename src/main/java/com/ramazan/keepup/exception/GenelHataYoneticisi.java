package com.ramazan.keepup.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** Yalnızca REST (JSON) uç noktaları için hata yanıtları. Sayfa hataları templates/error.html ile gösterilir. */
@Slf4j
@RestControllerAdvice(annotations = RestController.class)
public class GenelHataYoneticisi {

    @ExceptionHandler(KaynakBulunamadiException.class)
    public ResponseEntity<Map<String, Object>> bulunamadiHatasi(KaynakBulunamadiException ex) {
        return hataYanitiOlustur(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(HataliIstekException.class)
    public ResponseEntity<Map<String, Object>> hataliIstekHatasi(HataliIstekException ex) {
        return hataYanitiOlustur(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(YetkisizException.class)
    public ResponseEntity<Map<String, Object>> yetkisizHatasi(YetkisizException ex) {
        return hataYanitiOlustur(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(CokFazlaIstekException.class)
    public ResponseEntity<Map<String, Object>> cokFazlaIstekHatasi(CokFazlaIstekException ex) {
        return hataYanitiOlustur(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
    }

    @ExceptionHandler(ErisimEngellendiException.class)
    public ResponseEntity<Map<String, Object>> erisimEngellendiHatasi(ErisimEngellendiException ex) {
        return hataYanitiOlustur(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(GirisEngeliException.class)
    public ResponseEntity<Map<String, Object>> girisEngeliHatasi(GirisEngeliException ex) {
        ResponseEntity<Map<String, Object>> yanit = hataYanitiOlustur(HttpStatus.FORBIDDEN, ex.getMessage());
        yanit.getBody().put("neden", ex.getNeden().name());
        return yanit;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> gecersizArgumanHatasi(IllegalArgumentException ex) {
        return hataYanitiOlustur(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> yuklemeBoyutuHatasi(MaxUploadSizeExceededException ex) {
        return hataYanitiOlustur(HttpStatus.PAYLOAD_TOO_LARGE, "Dosya çok büyük (en fazla 10 MB).");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> dogrulamaHatasi(MethodArgumentNotValidException ex) {
        Map<String, String> alanHatalari = new HashMap<>();
        for (FieldError hata : ex.getBindingResult().getFieldErrors()) {
            alanHatalari.put(hata.getField(), hata.getDefaultMessage());
        }

        Map<String, Object> govde = new HashMap<>();
        govde.put("basarili", false);
        govde.put("durum", HttpStatus.BAD_REQUEST.value());
        govde.put("mesaj", alanHatalari.isEmpty() ? "Validasyon hatası oluştu." : String.join(" ", alanHatalari.values()));
        govde.put("hatalar", alanHatalari);
        govde.put("zamanDamgasi", LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(govde);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> okunamayanIstekHatasi(HttpMessageNotReadableException ex) {
        return hataYanitiOlustur(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı. Gönderilen verileri kontrol edin.");
    }

    /** Spring'in kendi hataları (404, 405, 415 ...) kendi durum kodlarıyla dönsün. */
    @ExceptionHandler(ErrorResponseException.class)
    public ResponseEntity<Map<String, Object>> springHatasi(ErrorResponseException ex) {
        HttpStatus durum = HttpStatus.resolve(ex.getStatusCode().value());
        if (durum == null) durum = HttpStatus.BAD_REQUEST;
        return hataYanitiOlustur(durum, ex.getBody().getDetail() != null ? ex.getBody().getDetail() : durum.getReasonPhrase());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> genelHata(Exception ex) {
        if (ex instanceof ErrorResponse er) {
            HttpStatus durum = HttpStatus.resolve(er.getStatusCode().value());
            if (durum != null) return hataYanitiOlustur(durum, durum.getReasonPhrase());
        }
        log.error("Beklenmeyen hata", ex);
        return hataYanitiOlustur(HttpStatus.INTERNAL_SERVER_ERROR, "Sunucu tarafında beklenmeyen bir hata oluştu.");
    }

    private ResponseEntity<Map<String, Object>> hataYanitiOlustur(HttpStatus durum, String mesaj) {
        Map<String, Object> govde = new HashMap<>();
        govde.put("basarili", false);
        govde.put("durum", durum.value());
        govde.put("mesaj", mesaj);
        govde.put("zamanDamgasi", LocalDateTime.now());
        return ResponseEntity.status(durum).body(govde);
    }
}
