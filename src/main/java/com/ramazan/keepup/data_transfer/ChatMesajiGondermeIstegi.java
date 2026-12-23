package com.ramazan.keepup.data_transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMesajiGondermeIstegi {
    private String gonderenAdSoyad;
    private String gonderenEtiket;
    private String gonderenAvatarUrl;
    private String icerik;
}
