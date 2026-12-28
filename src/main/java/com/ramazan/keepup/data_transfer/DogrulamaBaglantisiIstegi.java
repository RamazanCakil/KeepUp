package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DogrulamaBaglantisiIstegi(
        @NotBlank(message = "Kullanıcı adını ya da e-posta adresini yaz.") @Size(max = 150, message = "Adres çok uzun") String kullaniciAdiVeyaEmail) {}
