package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.Gorunurluk;
import com.ramazan.keepup.model.ProfilBolumu;
import jakarta.validation.constraints.NotNull;

public record ProfilGorunurlukIstegi(@NotNull(message = "Profilinin hangi bölümü olduğunu seç.") ProfilBolumu bolum,
                               @NotNull(message = "Kimlerin göreceğini seç.") Gorunurluk gorunurluk) {}
