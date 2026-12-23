package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SifreYenilemeIstegi {

    @NotBlank(message = "Bağlantı eksik. E-postadaki bağlantıyı yeniden aç.")
    private String token;

    @NotBlank(message = "Yeni şifreni yaz.")
    @Size(min = 8, max = 72, message = "Şifre 8 ile 72 karakter arasında olmalı.")
    private String yeniSifre;
}
