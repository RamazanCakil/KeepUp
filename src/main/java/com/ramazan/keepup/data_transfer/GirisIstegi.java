package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GirisIstegi {

    @NotBlank(message = "Kullanıcı adı veya e-posta boş bırakılamaz")
    private String kullaniciAdiVeyaEmail;

    @NotBlank(message = "Şifre boş bırakılamaz")
    private String sifre;

    /** İşaretlenmezse oturum tarayıcı kapanınca biter */
    private Boolean beniHatirla;
}
