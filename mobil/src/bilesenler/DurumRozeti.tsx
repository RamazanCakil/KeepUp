import type { EtkinlikDurumu } from '@/api/tipler';
import { DURUM_ADI } from '@/ortak/tur';
import { Etiket } from './temel';

const RENKLER = { PLANNED: ['#e0f2fe', '#0369a1'], ACTIVE: ['#fee2e2', '#b91c1c'], COMPLETED: ['#f1f5f9', '#475569'], CANCELLED: ['#fef2f2', '#991b1b'] } as const;
export const DurumRozeti = ({ durum }: { durum: EtkinlikDurumu }) => <Etiket yazi={DURUM_ADI[durum]} zemin={RENKLER[durum][0]} renkli={RENKLER[durum][1]} />;
