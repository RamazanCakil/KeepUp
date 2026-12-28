package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.Size;

/** Kurulumu başlatırken şifre (telefon değişiyorsa eski kodla birlikte), bitirirken yalnızca kod gönderilir. */
public record IkiAdimIstegi(@Size(max = 72, message = "Şifre hatalı.") String sifre, @Size(max = 10, message = "Kod 6 hanelidir.") String kod) {}
