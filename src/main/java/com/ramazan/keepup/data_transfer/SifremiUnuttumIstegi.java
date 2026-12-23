package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SifremiUnuttumIstegi {

    @NotBlank(message = "E-posta adresini yaz.")
    @Email(message = "Geçerli bir e-posta adresi yaz.")
    @Size(max = 150, message = "E-posta adresi çok uzun.")
    private String email;
}
