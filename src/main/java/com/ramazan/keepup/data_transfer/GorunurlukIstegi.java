package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Gorunurluk;
import jakarta.validation.constraints.NotNull;

public record GorunurlukIstegi(@NotNull(message = "Gönderiyi kimlerin göreceğini seç.") Gorunurluk gorunurluk) {}
