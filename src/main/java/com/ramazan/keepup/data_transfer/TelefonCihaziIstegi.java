package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record TelefonCihaziIstegi(
        @NotNull(message = "Cihaz adresi gerekli.")
        @Pattern(regexp = "Expo(nent)?PushToken\\[[A-Za-z0-9_:-]{8,160}]", message = "Cihaz adresi geçersiz.") String token) {
}
