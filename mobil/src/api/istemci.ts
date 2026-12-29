import { Platform } from 'react-native';
import { SITE } from './adres';

/** Sunucunun döndürdüğü hata. durum=0: sunucuya hiç ulaşılamadı. */
export class ApiHatasi extends Error {
  durum: number;
  /** Girişte bir adım daha gerekiyorsa hangisi olduğu */
  neden?: 'EPOSTA_DOGRULANMADI' | 'KOSULLAR_ONAYLANMADI' | 'IKI_ADIM';
  constructor(mesaj: string, durum: number, neden?: ApiHatasi['neden']) {
    super(mesaj);
    this.durum = durum;
    this.neden = neden;
  }
}

let token: string | null = null;
let oturumBitti: () => void = () => {};

export const tokenAyarla = (yeni: string | null) => { token = yeni; };
export const oturumBitinceCagir = (f: () => void) => { oturumBitti = f; };
export const yetkiBasligi = (): Record<string, string> => (token ? { Authorization: `Bearer ${token}` } : {});

type Secenekler = { method?: 'GET' | 'POST' | 'PUT' | 'DELETE'; body?: object };

/** Sitedeki KeepUp.api() ile aynı iş: JSON gönderir, JSON döndürür, hata olursa sunucunun mesajını fırlatır. */
export async function api<T = unknown>(yol: string, { method = 'GET', body }: Secenekler = {}): Promise<T> {
  const kullanilanToken = token;
  const formMu = body instanceof FormData;
  const headers: Record<string, string> = { Accept: 'application/json', ...yetkiBasligi() };
  if (body && !formMu) headers['Content-Type'] = 'application/json';

  let yanit: Response;
  try {
    // Oturum yalnızca Authorization başlığıyla taşınır; sunucunun site için verdiği çerez kullanılmaz
    yanit = await fetch(SITE + yol, { method, headers, credentials: 'omit', body: body ? (formMu ? body : JSON.stringify(body)) : undefined });
  } catch {
    throw new ApiHatasi('Sunucuya bağlanılamadı. İnternetini kontrol edip tekrar dene.', 0);
  }

  const metin = await yanit.text();
  let veri: any = null;
  try { veri = metin ? JSON.parse(metin) : null; } catch { /* JSON değil */ }

  // Süresi dolan oturum kapanır. Giriş ekranındaki "şifre hatalı" (401) bununla karışmasın diye token'a bakılır.
  if (yanit.status === 401 && kullanilanToken && kullanilanToken === token) oturumBitti();
  if (!yanit.ok) throw new ApiHatasi(veri?.mesaj ?? `İşlem başarısız oldu (${yanit.status}).`, yanit.status, veri?.neden);
  return veri as T;
}

/** Fotoğraf yükler (sunucu küçültür), sunucudaki adresini döndürür. */
export async function gorselYukle(uri: string, avatarMi = false): Promise<string> {
  const form = new FormData();
  if (Platform.OS === 'web') {
    form.append('dosya', await (await fetch(uri)).blob(), 'foto.jpg');
  } else {
    const { File } = await import('expo-file-system');
    form.append('dosya', new File(uri) as unknown as Blob);
  }
  return (await api<{ url: string }>(`/api/upload${avatarMi ? '?avatar=true' : ''}`, { method: 'POST', body: form })).url;
}

export const hataMetni = (e: unknown) => (e instanceof Error ? e.message : 'Beklenmeyen bir hata oluştu.');
