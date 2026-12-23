package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.SikayetNedeni;
import com.ramazan.keepup.model.SikayetTuru;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SikayetIstegi(
        @NotNull(message = "Neyi şikayet ettiğin belirtilmemiş.") SikayetTuru tur,
        @NotNull(message = "Neyi şikayet ettiğin belirtilmemiş.") Long hedefId,
        @NotNull(message = "Bir neden seçmelisin.") SikayetNedeni neden,
        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir.") String aciklama) {
}
