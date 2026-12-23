package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiYaniti<T> {

    @Builder.Default
    private boolean basarili = true;

    private String mesaj;
    private T veri;

    @Builder.Default
    private LocalDateTime zamanDamgasi = LocalDateTime.now();

    public static <T> ApiYaniti<T> ok(T veri) {
        return ApiYaniti.<T>builder().basarili(true).veri(veri).build();
    }

    public static <T> ApiYaniti<T> ok(String mesaj, T veri) {
        return ApiYaniti.<T>builder().basarili(true).mesaj(mesaj).veri(veri).build();
    }

    public static <T> ApiYaniti<T> hata(String mesaj) {
        return ApiYaniti.<T>builder().basarili(false).mesaj(mesaj).build();
    }
}
