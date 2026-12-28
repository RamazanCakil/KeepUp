package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EpostaDogrulamaIstegi(
        @NotBlank(message = "Bağlantı eksik") @Size(max = 200, message = "Bağlantı geçersiz") String token,
        @NotBlank(message = "Şifreni yaz.") @Size(max = 72, message = "Şifre hatalı.") String sifre) {}
