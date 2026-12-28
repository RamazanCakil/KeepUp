import { Feather } from '@expo/vector-icons';
import type { ReactNode } from 'react';
import { Modal, Pressable, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Yazi } from '@/bilesenler/temel';
import { renk } from '@/tema';

/** Alttan açılan pencere */
export function Pencere({ baslik, kapat, children }: { baslik: string; kapat: () => void; children: ReactNode }) {
  const kenar = useSafeAreaInsets();
  return (
    <Modal visible transparent animationType="slide" onRequestClose={kapat}>
      <View style={{ flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(15,23,42,0.6)', paddingTop: kenar.top + 24 }}>
        <Pressable style={{ flex: 1 }} onPress={kapat} accessibilityLabel="Kapat" />
        <View style={{ backgroundColor: '#fff', borderTopLeftRadius: 24, borderTopRightRadius: 24, maxHeight: '90%' }}>
          <ScrollView contentContainerStyle={{ padding: 20, paddingBottom: kenar.bottom + 20, gap: 12 }}>
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <Yazi kalinlik="cokKalin" boyut={20} style={{ flex: 1 }} accessibilityRole="header">{baslik}</Yazi>
              <Pressable onPress={kapat} hitSlop={12} accessibilityRole="button" accessibilityLabel="Pencereyi kapat"><Feather name="x" size={24} color={renk.soluk} /></Pressable>
            </View>
            {children}
          </ScrollView>
        </View>
      </View>
    </Modal>
  );
}
