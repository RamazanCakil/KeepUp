/** Telefon bildirimindeki adres yalnızca uygulamanın kendi ekranlarından biri olabilir. */
export const bildirimBaglantisi = (link: unknown): string | null =>
  typeof link === 'string' && /^\/(?:(?:chat|live|events)\/\d+|events\/\d+\/emergencies|bildirimler)$/.test(link) ? link : null;
