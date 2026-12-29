/** Yana kayan listede ekranda duran fotoğrafın sırası; kenarda esneme taşırsa sınırda kalır. */
export const gorunenSira = (kayma: number, en: number, adet: number) =>
  en > 0 ? Math.max(0, Math.min(adet - 1, Math.round(kayma / en))) : 0;
