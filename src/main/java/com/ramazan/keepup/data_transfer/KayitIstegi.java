package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KayitIstegi {

    @NotBlank(message = "Kullanıcı adı boş bırakılamaz")
    @Size(min = 3, max = 50, message = "Kullanıcı adı 3 ile 50 karakter arasında olmalıdır")
    private String kullaniciAdi;

    @NotBlank(message = "Ad Soyad boş bırakılamaz")
    @Size(max = 150, message = "Ad Soyad çok uzun")
    private String adSoyad;

    @NotBlank(message = "E-posta adresi boş bırakılamaz")
    @Email(message = "Geçerli bir e-posta adresi giriniz")
    private String email;

    @NotBlank(message = "Şifre boş bırakılamaz")
    @Size(min = 8, max = 72, message = "Şifre 8 ile 72 karakter arasında olmalıdır")
    private String sifre;

    @Size(max = 1000, message = "Biyografi çok uzun")
    private String bio;
    @Size(max = 255, message = "Konum çok uzun")
    private String konum;

    /** KVKK aydınlatma metnini okuduğunun beyanı (onay ya da açık rıza değildir) */
    @AssertTrue(message = "Devam etmek için aydınlatma metnini okuduğunu işaretle.")
    private boolean aydinlatmaOkundu;

    /** Üyelik sözleşmesi niteliğindeki kullanım koşullarının kabulü; aydınlatma metninden ayrı işaretlenir */
    @NotNull(message = "Devam etmek için kullanım koşullarını kabul et.")
    @AssertTrue(message = "Devam etmek için kullanım koşullarını kabul et.")
    private Boolean kosullarKabul;

    /** 18 yaşını doldurduğunun beyanı. KeepUp yalnızca yetişkinlere açıktır. */
    @NotNull(message = "KeepUp'a yalnızca 18 yaşını doldurmuş kişiler üye olabilir.")
    @AssertTrue(message = "KeepUp'a yalnızca 18 yaşını doldurmuş kişiler üye olabilir.")
    private Boolean onSekizYasinda;

    /** Kayıt davetle açıksa (keepup.kayit.davet-kodu) gerekir */
    @Size(max = 100, message = "Davet kodu çok uzun")
    private String davetKodu;
}
