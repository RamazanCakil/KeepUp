import { Directory, File, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';
import { SITE } from '@/api/adres';
import { yetkiBasligi } from '@/api/istemci';

/** Rotayı GPX dosyası olarak indirir ve telefonun paylaşma penceresini açar (Dosyalar, Garmin Connect, WhatsApp...). */
export async function gpxIndir(rotaId: number) {
  const klasor = new Directory(Paths.cache, 'gpx');
  klasor.create({ idempotent: true, intermediates: true });
  const dosya = await File.downloadFileAsync(`${SITE}/routes/${rotaId}/gpx`, new File(klasor, `keepup-rota-${rotaId}.gpx`), { headers: yetkiBasligi(), idempotent: true });
  await Sharing.shareAsync(dosya.uri, { mimeType: 'application/gpx+xml', UTI: 'com.topografix.gpx', dialogTitle: 'GPX dosyasını kaydet veya paylaş' });
}
