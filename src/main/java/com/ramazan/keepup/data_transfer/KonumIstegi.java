package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

/** Acil durum uyarısıyla gelen konum; telefon konum bulamadıysa ikisi de null */
public record KonumIstegi(
        @DecimalMin(value = "-90", message = "Konum geçersiz.") @DecimalMax(value = "90", message = "Konum geçersiz.") Double lat,
        @DecimalMin(value = "-180", message = "Konum geçersiz.") @DecimalMax(value = "180", message = "Konum geçersiz.") Double lng) {
}
