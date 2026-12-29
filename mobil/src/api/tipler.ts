/** Sunucudaki model ve data_transfer sınıflarının karşılıkları (yalnızca uygulamanın kullandığı alanlar) */
import type { profilTemalari } from '@/tema';

export type AktiviteTuru = 'RUNNING' | 'CYCLING' | 'HIKING' | 'WALKING';
export type EtkinlikDurumu = 'PLANNED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';
export type ProfilTemasi = keyof typeof profilTemalari;

export type ApiYaniti<T> = { basarili: boolean; mesaj?: string; veri: T };

export type AuthYaniti = { token: string; kullaniciId: number; kullaniciAdi: string; adSoyad: string; avatarUrl: string | null };

export type Kullanici = {
  id: number; kullaniciAdi: string; adSoyad: string; avatarUrl: string | null;
  bio: string | null; konum: string | null; premiumMu: boolean;
};

/** Kişi araması ve takip listelerindeki bir satır */
export type Kisi = { id: number; kullaniciAdi: string; adSoyad: string; avatarUrl: string | null; premiumMu: boolean; takipEdiliyorMu: boolean };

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
  /** Sohbetin ve aktivitenin başlaması için gereken kişi sayısı (organizatör dahil); null: şart yok */
  kisiSarti: number | null;
  /** Bu sayıya henüz ulaşılmadı: sohbet kapalı, katilimcilar yalnızca organizatör ve kendin */
  kisiBekleniyor: boolean;
  /** Buluşma yeri, açıklama ve katılımcılar giriş yapılmadığı için boş */
  girisGerekli: boolean;
};

/** Bir gönderiyi kimlerin görebileceği (sunucudaki Gorunurluk) */
export type Gorunurluk = 'PUBLIC' | 'FOLLOWERS' | 'PRIVATE';
/** Profilde kimlerin göreceği ayrı ayrı seçilen bölümler */
export type ProfilBolumu = 'ACTIVITIES' | 'PLANNED_EVENTS' | 'COMPLETED_EVENTS' | 'ROUTES' | 'STATISTICS';
/** Profildeki kayıtlı rota. Başkasınınsa rotanın iki ucu gelmez */
export type ProfilRotasi = Pick<Rota, 'id' | 'baslik' | 'aktiviteTuru' | 'mesafeKm' | 'tahminiDakika' | 'zorluk' | 'rotaKoordinatlariJson'> & { uclariGizli: boolean };

export type EtkinlikDurumYaniti = { durum: EtkinlikDurumu; bitirdiMi: boolean; katilimciMi: boolean; simulasyonAcik: boolean; katilimciSayisi: number };

export type Post = {
  id: number; kullaniciId: number | null; kullaniciAdSoyad: string; kullaniciEtiket: string; kullaniciAvatarUrl: string | null;
  kullaniciPremiumMu: boolean; aktiviteTuru: AktiviteTuru; baslik: string; konum: string | null; hikaye: string | null;
  gorselUrl: string | null; galeriGorselleri: string[]; katilimcilar: Katilimci[]; katilimciSayisi: number;
  rotaKoordinatlariJson: string | null; uclariGizli: boolean; gorunurluk: Gorunurluk;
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
  kalori: number | null; rotaKoordinatlariJson: string; tamamlanmaZamani: string; postOlarakPaylasildi: boolean | null; postId: number | null;
  etkinlikId: number | null; rotaTamamlandi: boolean | null;
  /** Başkasının aktivitesi: rotanın iki ucu, saati ve bağlantıları gelmez */
  uclariGizli: boolean;
};

export type Profil = Kullanici & {
  tema: ProfilTemasi; takipciSayisi: number; takipEdilenSayisi: number; takipEdiliyorMu: boolean; engelledimMi: boolean;
  /** Bu profilde görebildiğim bölümler */
  acikBolumler: ProfilBolumu[];
  /** Bölümlerimi kimler görebilir; yalnızca kendi profilimde dolu */
  gorunurlukler: Record<ProfilBolumu, Gorunurluk> | null;
  toplamAktivite: number; toplamMesafeKm: number; toplamSureDakika: number;
};

export type ChatMesaji = {
  id: number; gonderenId: number | null; gonderenAdSoyad: string | null; gonderenAvatarUrl: string | null;
  icerik: string; gonderilmeZamani: string; sistemMesajiMi: boolean;
};

/** link: uygulamadaki ekranın adresi (sitedekiyle aynı); etkinlik kaldırıldıysa null */
export type Bildirim = { id: number; tur: string; ikon: string; baslik: string; metin: string; link: string | null; zaman: string; okundu: boolean };

export type CanliKonum = {
  kullaniciId: number; kullaniciAdi: string; adSoyad: string; lat: number; lng: number; mesafeKm: number | null; ilerlemeYuzdesi: number | null;
};

export type Acil = {
  id: number; kullaniciId: number; adSoyad: string; benMi: boolean; lat: number | null; lng: number | null; konumYasiSn: number | null; yasSn: number;
  gordumMu: boolean; gorenler: string[];
  ilkLat: number | null; ilkLng: number | null; // uyarının ilk verildiği nokta
  gizledimMi: boolean; // kendi ekranından kaldırdı
};
/** Canlı takipteki güvenlik bilgileri. paylasimYolu: açık paylaşım bağlantısının site adresinden sonrası */
export type Guvenlik = {
  acilDurumlar: Acil[]; uzaklasanlar: { kullaniciId: number; adSoyad: string; benMi: boolean; mesafeM: number }[];
  uyariGorebilecekler: number; paylasimYolu: string | null;
};
/** Acil durum düğmesine basılan yer. guncel: uyarı hâlâ açıksa canlı konumuyla uyarı */
export type AcilKaydi = { id: number; adSoyad: string; benMi: boolean; lat: number | null; lng: number | null; zaman: string; guncel: Acil | null };
export type AcilGecmisi = { etkinlikId: number; etkinlikBasligi: string; silinebilir: boolean; kayitlar: AcilKaydi[] };
/** Acil durumda mesaj yazılacak yakın */
export type AcilKisi = { ad: string; telefon: string };
export type AcilOzet = { acilId: number; etkinlikId: number; etkinlikBasligi: string; adSoyad: string; benMi: boolean };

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
