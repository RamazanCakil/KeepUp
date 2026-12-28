package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** anahtar: paylaşım bağlantısının # işaretinden sonrası */
public record KonumIzlemeIstegi(@NotBlank(message = "Bağlantı eksik.") @Size(max = 64, message = "Bağlantı geçersiz.") String anahtar) {
}
