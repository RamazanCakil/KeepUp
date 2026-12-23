package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.AktiviteTuru;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AktiviteBitirmeIstegi {

    private String baslik;

    private AktiviteTuru aktiviteTuru; // Boşsa etkinlik/rota türü kullanılır

    private Long rotaId; // Takip edilen bir rota varsa

    private Long etkinlikId; // Paylaşılan rota (grup etkinliği) sırasında yapıldıysa

    private Integer sureSaniye;

    @Builder.Default
    private Boolean rotaTamamlandi = false; // Bitiş noktasına ulaşıldı mı

    private Double mesafeKm;
    private Integer sureDakika;
    private Integer yukseklikKazanci;
    private Integer adimSayisi;
    private String ortHiz;
    private String maksHiz;
    private Integer kalori;
    private String tempo;

    private String rotaKoordinatlariJson; // Gerçekleşen GPS yolu

    @Builder.Default
    private Boolean postOlarakPaylas = false; // Bittiğinde doğrudan akışta post olarak paylaşılsın mı

    private String hikaye; // Post yapılacaksa ilham verici hikaye
    private String gorselUrl; // Kapak görseli
    
    @Builder.Default
    private List<String> galeriGorselleri = new ArrayList<>();
}
