package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class YorumOlusturmaIstegi {
    private String kullaniciAdSoyad;
    private String kullaniciAvatarUrl;
    private String icerik;
}
