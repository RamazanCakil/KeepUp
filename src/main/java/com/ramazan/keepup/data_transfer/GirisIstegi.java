package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.Size;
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

    /** Yönetici hesabında telefondaki doğrulama kodu */
    @Size(max = 10, message = "Kod 6 hanelidir.")
    private String kod;

    /** Koşullar değiştiyse ya da üye 18 yaş beyanını hiç vermediyse girişte ikisi birden istenir */
    private Boolean kosullarKabul;
    private Boolean onSekizYasinda;

    /** İşaretlenmezse oturum tarayıcı kapanınca biter */
    private Boolean beniHatirla;
}
