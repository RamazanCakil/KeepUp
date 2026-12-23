/** Sunucudaki model ve data_transfer sınıflarının karşılıkları (yalnızca uygulamanın kullandığı alanlar) */
import type { profilTemalari } from '@/tema';

export type AktiviteTuru = 'RUNNING' | 'CYCLING' | 'HIKING' | 'WALKING';
export type EtkinlikDurumu = 'PLANNED' | 'ACTIVE' | 'COMPLETED';
export type ProfilTemasi = keyof typeof profilTemalari;

export type ApiYaniti<T> = { basarili: boolean; mesaj?: string; veri: T };

export type AuthYaniti = { token: string; kullaniciId: number; kullaniciAdi: string; adSoyad: string; avatarUrl: string | null };

export type Kullanici = {
  id: number; kullaniciAdi: string; adSoyad: string; avatarUrl: string | null;
  bio: string | null; konum: string | null; premiumMu: boolean;
};

export type Katilimci = { kullaniciId: number | null; adSoyad: string; kullaniciAdi: string; avatarUrl: string | null; etiket: string };

export type Rota = {
  id: number; baslik: string; aciklama: string | null; aktiviteTuru: AktiviteTuru; mesafeKm: number; tahminiDakika: number;
  yukseklikKazanci: number | null; baslangicKonumAdi: string | null; bitisKonumAdi: string | null; rotaKoordinatlariJson: string; zorluk: string;
};

export type Etkinlik = {
  id: number; rota: Rota; baslik: string; etkinlikTarihi: string; etkinlikSaati: string; baslangicZamani: string | null;
  bulusmaNoktasi: string | null; uzunAciklama: string | null; aktiviteTuru: AktiviteTuru; zorluk: string; durum: EtkinlikDurumu;
  organizator: Kullanici | null; organizatorAdSoyad: string; organizatorAvatarUrl: string | null;
  katilimcilar: Katilimci[]; katilimciSayisi: number;
};

export type EtkinlikDurumYaniti = { durum: EtkinlikDurumu; bitirdiMi: boolean; simulasyonAcik: boolean; katilimciSayisi: number };

export type Post = {
  id: number; kullaniciId: number | null; kullaniciAdSoyad: string; kullaniciEtiket: string; kullaniciAvatarUrl: string | null;
  kullaniciPremiumMu: boolean; aktiviteTuru: AktiviteTuru; baslik: string; konum: string | null; hikaye: string | null;
  gorselUrl: string | null; galeriGorselleri: string[]; katilimcilar: Katilimci[]; rotaKoordinatlariJson: string | null;
  mesafeKm: number | null; sureDakika: number | null; yukseklikKazanci: number | null; tempo: string | null; adimSayisi: number | null;
  ortHiz: string | null; maksHiz: string | null; kalori: number | null; begeniSayisi: number; benBegendim: boolean; yorumSayisi: number;
  olusturulmaZamani: string;
};

export type Yorum = {
  id: number; kullaniciId: number | null; kullaniciAdSoyad: string; kullaniciAvatarUrl: string | null; kullaniciPremiumMu: boolean;
  icerik: string; olusturulmaZamani: string;
};

export type Aktivite = {
  id: number; baslik: string; aktiviteTuru: AktiviteTuru; mesafeKm: number; sureMetni: string; tempo: string | null; ortHiz: string | null;
  kalori: number | null; rotaKoordinatlariJson: string; tamamlanmaZamani: string; postOlarakPaylasildi: boolean; postId: number | null;
  etkinlikId: number | null; rotaTamamlandi: boolean;
};

export type Profil = Kullanici & {
  tema: ProfilTemasi; takipciSayisi: number; takipEdilenSayisi: number; takipEdiliyorMu: boolean; engelledimMi: boolean;
  toplamAktivite: number; toplamMesafeKm: number; toplamSureDakika: number;
};

export type ChatMesaji = {
  id: number; gonderenId: number | null; gonderenAdSoyad: string | null; gonderenAvatarUrl: string | null;
  icerik: string; gonderilmeZamani: string; sistemMesajiMi: boolean;
};

export type CanliKonum = {
  kullaniciId: number; kullaniciAdi: string; adSoyad: string; lat: number; lng: number; mesafeKm: number | null; ilerlemeYuzdesi: number | null;
};

export type PremiumDurum = {
  fiyat: number; sureGun: number; odemeAcik: boolean; testModu: boolean; premiumMu: boolean; bitis: string | null; aktifTema: ProfilTemasi | null;
  odemeler: { zaman: string; tutar: number; test: boolean; inceleniyor: boolean }[];
};

export type OdemeDurumu = 'BEKLIYOR' | 'INCELENIYOR' | 'BASARILI' | 'BASARISIZ';

export type SikayetTuru = 'GONDERI' | 'YORUM' | 'MESAJ' | 'ETKINLIK' | 'KULLANICI';

export type Istatistik = {
  haftalar: { etiket: string; km: number; yuzde: number; etiketGoster: boolean }[];
  buAyKm: number; gecenAyKm: number; enUzunMesafeKm: number; enUzunSure: string; enYuksekOrtHiz: string;
};
