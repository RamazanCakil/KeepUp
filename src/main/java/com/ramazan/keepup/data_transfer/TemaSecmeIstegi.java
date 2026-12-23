package com.ramazan.keepup.data_transfer;

import com.ramazan.keepup.model.ProfilTemasi;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TemaSecmeIstegi {
    @NotNull(message = "Bir tema seçin.")
    private ProfilTemasi tema;
}
