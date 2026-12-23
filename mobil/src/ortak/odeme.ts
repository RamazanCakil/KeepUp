/** Son açılan iyzico ödeme sayfasının sonucu henüz sorulmadı mı? Premium ekranı öne gelince bakar. */
export const odemeTakibi = { sonucBekleniyor: false };

/** iyzico'nun ödeme bitince döndüğü sitemizdeki adres mi? (/premium/odeme-sonucu ya da /premium?odeme=...) */
export const odemeBittiMi = (adres: string) => /^https?:\/\/[^/?#]+\/premium(\?odeme=|\/odeme-sonucu)/.test(adres);

export const alanAdi = (adres: string) => adres.match(/^https?:\/\/([^/:?#]+)/)?.[1] ?? '';

export const tl = (tutar: number) => `${Number.isInteger(tutar) ? tutar : tutar.toFixed(2).replace('.', ',')} TL`;
