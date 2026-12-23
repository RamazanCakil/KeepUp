/** Sitedeki stil.css değişkenlerinin karşılığı */
export const renk = {
  ana: '#10b981', anaKoyu: '#059669', anaAcik: '#d1fae5', rota: '#0284c7',
  zemin: '#f8fafc', kart: '#ffffff', cizgi: '#e2e8f0',
  metin: '#0f172a', soluk: '#64748b', acikMetin: '#94a3b8',
  kirmizi: '#ef4444', kirmiziKoyu: '#b91c1c', kirmiziAcik: '#fee2e2', gece: '#0f172a', altin: '#eab308',
} as const;

export const gecis = {
  ana: ['#059669', '#10b981', '#34d399'],
  hikaye: ['#0d9488', '#10b981', '#22c55e'],
  giris: ['#0f4c2a', '#1a7a3f', '#2d9b5a'],
  canli: ['#ef4444', '#f97316'],
} as const;

/** Premium profil temaları (ProfilTemasi enum'u) */
export const profilTemalari = {
  ZUMRUT: { ad: 'Zümrüt', renkler: ['#10b981', '#059669', '#047857'] },
  GECE: { ad: 'Gece', renkler: ['#334155', '#1e293b', '#0f172a'] },
  GUN_BATIMI: { ad: 'Gün Batımı', renkler: ['#ea580c', '#db2777', '#9d174d'] },
  OKYANUS: { ad: 'Okyanus', renkler: ['#0284c7', '#0369a1', '#1e3a8a'] },
  ALTIN: { ad: 'Altın', renkler: ['#b7791f', '#92580c', '#6b3f0a'] },
} as const;

export const yaziTipi = {
  normal: 'PlusJakartaSans_400Regular',
  orta: 'PlusJakartaSans_600SemiBold',
  kalin: 'PlusJakartaSans_700Bold',
  cokKalin: 'PlusJakartaSans_800ExtraBold',
} as const;

export const golge = { boxShadow: '0 2px 8px rgba(0,0,0,0.06)' } as const;
