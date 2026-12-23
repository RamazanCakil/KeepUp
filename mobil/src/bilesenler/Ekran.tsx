import type { ReactNode } from 'react';
import { RefreshControl, StyleSheet } from 'react-native';
import { KeyboardAwareScrollView } from 'react-native-keyboard-controller';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { renk } from '@/tema';

/** Kaydırılabilen ekran: klavye açılınca yazılan alan görünür kalır, aşağı çekince yenilenir. */
export function Ekran({ children, yenile, yenileniyor = false, dolgu = true }: { children: ReactNode; yenile?: () => void; yenileniyor?: boolean; dolgu?: boolean }) {
  const { bottom } = useSafeAreaInsets();
  return (
    <KeyboardAwareScrollView style={s.zemin} bottomOffset={90} keyboardShouldPersistTaps="handled"
      contentContainerStyle={[dolgu && s.icerik, { paddingBottom: bottom + 24 }]}
      refreshControl={yenile ? <RefreshControl refreshing={yenileniyor} onRefresh={yenile} tintColor={renk.ana} colors={[renk.ana]} /> : undefined}>
      {children}
    </KeyboardAwareScrollView>
  );
}

const s = StyleSheet.create({ zemin: { flex: 1, backgroundColor: renk.zemin }, icerik: { padding: 16, gap: 16 } });
