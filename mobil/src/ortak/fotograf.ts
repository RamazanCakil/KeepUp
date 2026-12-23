import * as ImagePicker from 'expo-image-picker';

/** Galeriden fotoğraf seçtirir. Sıkıştırılmış JPEG olarak döner (iPhone'un HEIC biçimini sunucu kabul etmez). */
export async function fotografSec(enFazla: number): Promise<string[]> {
  const sonuc = await ImagePicker.launchImageLibraryAsync({
    mediaTypes: ['images'],
    allowsMultipleSelection: enFazla > 1,
    selectionLimit: enFazla,
    quality: 0.8,
    preferredAssetRepresentationMode: ImagePicker.UIImagePickerPreferredAssetRepresentationMode.Compatible,
  });
  return sonuc.canceled ? [] : sonuc.assets.slice(0, enFazla).map((a) => a.uri);
}
