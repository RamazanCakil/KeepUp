import { Feather, Ionicons } from '@expo/vector-icons';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { Post } from '@/api/tipler';
import { gonderiyiPaylas } from '@/ortak/diyalog';
import { useGirisGerekli } from '@/oturum/Oturum';
import { renk } from '@/tema';
import { useBildirim } from './Bildirim';
import { Yazi } from './temel';

type Begeni = Pick<Post, 'begeniSayisi' | 'benBegendim'>;

/** Beğen, yorum yap, paylaş (akış kartında ve gönderi detayında aynı) */
export function GonderiEylemleri({ post, begeniDegisti, yorumaGit }: { post: Post; begeniDegisti: (b: Begeni) => void; yorumaGit: () => void }) {
  const girisGerekli = useGirisGerekli();
  const bildir = useBildirim();
  const [bekliyor, setBekliyor] = useState(false);

  const begen = async () => {
    if (!girisGerekli() || bekliyor) return;
    setBekliyor(true);
    try { begeniDegisti(await api<Begeni>(`/api/posts/${post.id}/like`, { method: 'POST' })); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setBekliyor(false); }
  };

  return (
    <View style={s.satir}>
      <Pressable onPress={begen} style={s.eylem} accessibilityRole="button" accessibilityLabel={`Beğen, ${post.begeniSayisi} beğeni`} accessibilityState={{ selected: post.benBegendim }}>
        <Ionicons name={post.benBegendim ? 'heart' : 'heart-outline'} size={26} color={post.benBegendim ? renk.kirmizi : renk.metin} />
        <Yazi kalinlik="kalin">{post.begeniSayisi}</Yazi>
      </Pressable>
      <Pressable onPress={() => { if (girisGerekli()) yorumaGit(); }} style={s.eylem} accessibilityRole="button" accessibilityLabel={`Yorum yap, ${post.yorumSayisi} yorum`}>
        <Feather name="message-circle" size={24} color={renk.metin} />
        <Yazi kalinlik="kalin">{post.yorumSayisi}</Yazi>
      </Pressable>
      <Pressable onPress={() => gonderiyiPaylas(post.id)} style={s.eylem} accessibilityRole="button" accessibilityLabel="Bağlantıyı paylaş">
        <Feather name="send" size={23} color={renk.metin} />
      </Pressable>
    </View>
  );
}
const s = StyleSheet.create({ satir: { flexDirection: 'row', gap: 8, paddingHorizontal: 10 }, eylem: { flexDirection: 'row', alignItems: 'center', gap: 6, minHeight: 44, minWidth: 44, paddingHorizontal: 6 } });
