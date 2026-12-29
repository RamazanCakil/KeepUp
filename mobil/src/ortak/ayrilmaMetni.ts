import type { EtkinlikDurumu } from '../api/tipler.ts';

/** Ayrılma onayında yazanlar. Sitedeki KeepUp.gruptanAyril ile aynı. */
export function ayrilmaMetni(durum: EtkinlikDurumu, organizatorMu: boolean, katilimciSayisi: number, kisiBekleniyor = false): string {
  const satirlar = ['Gruptan ve grup sohbetinden ayrılmak istediğine emin misin?'];
  if (katilimciSayisi <= 1) satirlar.push('Grupta senden başka kimse yok: etkinlik ve sohbeti kalıcı olarak silinir.');
  else if (durum === 'COMPLETED') satirlar.push('Etkinlik bittiği için gruba tekrar katılamazsın.');
  else if (durum === 'CANCELLED') satirlar.push('Etkinlik iptal edildiği için gruba tekrar katılamazsın.');
  else if (organizatorMu && kisiBekleniyor) satirlar.push('Kişi sayısı henüz tamamlanmadığı için etkinlik iptal olur.');
  else if (organizatorMu) satirlar.push('Etkinlik iptal olmaz, organizatörlük sıradaki katılımcıya geçer.');
  if (durum === 'ACTIVE') satirlar.push('Canlı takibin sürüyorsa durur ve kaydedilmez. Kaydetmek istiyorsan önce "Bitir"e bas.');
  else if (durum === 'COMPLETED') satirlar.push('Aktivite geçmişindeki kaydın silinmez.');
  return satirlar.join('\n\n');
}
