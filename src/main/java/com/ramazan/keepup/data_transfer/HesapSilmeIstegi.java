package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class HesapSilmeIstegi {

    @NotBlank(message = "Şifreni yaz.")
    private String sifre;
}
