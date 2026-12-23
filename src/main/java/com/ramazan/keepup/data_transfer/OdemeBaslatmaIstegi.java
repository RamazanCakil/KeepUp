package com.ramazan.keepup.data_transfer;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** iyzico'nun zorunlu tuttuğu alıcı/fatura bilgileri. Yalnızca iyzico'ya iletilir, veritabanına yazılmaz. */
@Data
public class OdemeBaslatmaIstegi {

    @NotBlank(message = "Adını yaz.") @Size(max = 75, message = "Ad çok uzun.")
    private String ad;

    @NotBlank(message = "Soyadını yaz.") @Size(max = 75, message = "Soyad çok uzun.")
    private String soyad;

    @NotBlank(message = "TC kimlik numaranı yaz.")
    @Pattern(regexp = "|[1-9][0-9]{10}", message = "TC kimlik numarası 11 haneli olmalı.")
    private String tcKimlikNo;

    @NotBlank(message = "Cep telefonunu yaz.")
    @Pattern(regexp = "|(\\+?90|0)?5[0-9]{9}", message = "Cep telefonunu 05XXXXXXXXX biçiminde yaz.")
    private String telefon;

    @NotBlank(message = "Adresini yaz.") @Size(max = 300, message = "Adres çok uzun.")
    private String adres;

    @NotBlank(message = "Şehrini yaz.") @Size(max = 60, message = "Şehir adı çok uzun.")
    private String sehir;

    @AssertTrue(message = "Devam etmek için sözleşmeyi onayla.")
    private boolean sozlesmeOnayi;

    public void setTelefon(String telefon) {
        this.telefon = telefon == null ? null : telefon.replaceAll("[\\s()-]", "");
    }

    public void setTcKimlikNo(String tcKimlikNo) {
        this.tcKimlikNo = tcKimlikNo == null ? null : tcKimlikNo.trim();
    }
}
