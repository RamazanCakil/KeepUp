package com.ramazan.keepup.service;

import com.ramazan.keepup.model.Rota;
import org.springframework.stereotype.Service;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.ByteArrayOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Kayıtlı rotayı saat ve harita uygulamalarının (Garmin, Strava, Komoot...) açabildiği GPX dosyasına çevirir. */
@Service
public class GpxService {

    /** [[lat, lng], ...] metnindeki her bir nokta */
    private static final Pattern NOKTA = Pattern.compile("\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)");

    public byte[] rotadanGpx(Rota rota) {
        ByteArrayOutputStream cikti = new ByteArrayOutputStream();
        try {
            XMLStreamWriter xml = XMLOutputFactory.newInstance().createXMLStreamWriter(cikti, "UTF-8");
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("gpx");
            xml.writeDefaultNamespace("http://www.topografix.com/GPX/1/1");
            xml.writeAttribute("version", "1.1");
            xml.writeAttribute("creator", "KeepUp");
            xml.writeStartElement("trk");
            xml.writeStartElement("name");
            // XML 1.0'da yasak olan kontrol karakterleri dosyayı bozmasın
            xml.writeCharacters(rota.getBaslik().replaceAll("\\p{Cntrl}", " "));
            xml.writeEndElement();
            xml.writeStartElement("trkseg");
            String koordinatlar = rota.getRotaKoordinatlariJson();
            Matcher nokta = NOKTA.matcher(koordinatlar != null ? koordinatlar : "");
            while (nokta.find()) {
                xml.writeEmptyElement("trkpt");
                xml.writeAttribute("lat", nokta.group(1));
                xml.writeAttribute("lon", nokta.group(2));
            }
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
        } catch (XMLStreamException e) {
            throw new IllegalStateException("GPX dosyası oluşturulamadı", e);
        }
        return cikti.toByteArray();
    }
}
