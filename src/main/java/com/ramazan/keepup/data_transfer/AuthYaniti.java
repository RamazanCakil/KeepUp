package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthYaniti {
    private String token;
    
    @Builder.Default
    private String tokenTuru = "Bearer";

    private Long kullaniciId;
    private String kullaniciAdi;
    private String adSoyad;
    private String email;
    private String avatarUrl;
    private String rol;
}
