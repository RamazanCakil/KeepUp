import { router } from 'expo-router';
import { createContext, use, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, ApiHatasi, oturumBitinceCagir, tokenAyarla } from '@/api/istemci';
import type { ApiYaniti, AuthYaniti, Kullanici } from '@/api/tipler';
import { okunmamislariSifirla } from '@/bildirim/okunmamis';
import { telefonBildirimiKapat } from '@/bildirim/telefonBildirimi';
import { depo } from './depo';

const ANAHTAR = 'keepup_oturum';

type Ben = Pick<Kullanici, 'id' | 'kullaniciAdi' | 'adSoyad' | 'avatarUrl' | 'premiumMu'>;
type OturumDegeri = {
  hazir: boolean;
  ben: Ben | null;
  girisYap: (yanit: AuthYaniti) => Promise<void>;
  cikisYap: () => Promise<void>;
  /** Profil ya da Premium değişince kullanıcıyı sunucudan yeniden okur. */
  beniYenile: () => Promise<void>;
};

const Baglam = createContext<OturumDegeri | null>(null);

export function OturumSaglayici({ children }: { children: ReactNode }) {
  const [hazir, setHazir] = useState(false);
  const [ben, setBen] = useState<Ben | null>(null);

  const deger = useMemo(() => {
    const kapat = async () => {
      tokenAyarla(null);
      setBen(null);
      okunmamislariSifirla();
      await depo.sil(ANAHTAR);
    };
    const kaydet = async (token: string, k: Ben) => {
      const yeni: Ben = { id: k.id, kullaniciAdi: k.kullaniciAdi, adSoyad: k.adSoyad, avatarUrl: k.avatarUrl, premiumMu: k.premiumMu };
      setBen(yeni);
      await depo.yaz(ANAHTAR, JSON.stringify({ token, ben: yeni }));
    };
    const beniYenile = async () => {
      const kayit = await depo.oku(ANAHTAR);
      if (!kayit) return;
      const { token } = JSON.parse(kayit);
      const { veri } = await api<ApiYaniti<Kullanici>>('/api/auth/me');
      const simdiki = await depo.oku(ANAHTAR); // beklerken çıkış yapıldıysa oturumu geri açma
      if (simdiki && JSON.parse(simdiki).token === token) await kaydet(token, veri);
    };
    return {
      kapat,
      beniYenile,
      girisYap: async (y: AuthYaniti) => {
        tokenAyarla(y.token);
        await kaydet(y.token, { id: y.kullaniciId, kullaniciAdi: y.kullaniciAdi, adSoyad: y.adSoyad, avatarUrl: y.avatarUrl, premiumMu: false });
        await beniYenile().catch(() => {}); // Premium bilgisi giriş yanıtında yok
      },
      cikisYap: async () => {
        await telefonBildirimiKapat().catch(() => {}); // oturum kapanmadan: sunucu cihazı kimin sildiğini bilmeli
        await kapat();
      },
      ac: async () => {
        try {
          const kayit = await depo.oku(ANAHTAR);
          if (!kayit) return;
          const { token, ben: kayitliBen } = JSON.parse(kayit);
          tokenAyarla(token);
          setBen(kayitliBen);
          // İnternet yokken de açılsın: yalnızca sunucu "geçersiz" derse oturum kapanır
          beniYenile().catch((e) => { if (e instanceof ApiHatasi && e.durum === 401) kapat(); });
        } catch {
          await kapat();
        } finally {
          setHazir(true);
        }
      },
    };
  }, []);

  useEffect(() => {
    oturumBitinceCagir(() => { deger.kapat(); });
    deger.ac();
  }, [deger]);

  const { girisYap, cikisYap, beniYenile } = deger;
  return <Baglam value={{ hazir, ben, girisYap, cikisYap, beniYenile }}>{children}</Baglam>;
}

export function useOturum() {
  const deger = use(Baglam);
  if (!deger) throw new Error('OturumSaglayici eksik');
  return deger;
}

/** Giriş yapılmamışsa giriş ekranını açar ve false döner (sitedeki girisGerekli). Girişten sonra aynı ekrana dönülür. */
export function useGirisGerekli() {
  const { ben } = useOturum();
  return () => {
    if (ben) return true;
    router.push('/giris');
    return false;
  };
}
