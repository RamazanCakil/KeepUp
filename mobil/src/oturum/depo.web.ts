/** Yalnızca tarayıcıda deneme için; telefonda depo.ts kullanılır. */
export const depo = {
  oku: async (anahtar: string) => sessionStorage.getItem(anahtar),
  yaz: async (anahtar: string, deger: string) => sessionStorage.setItem(anahtar, deger),
  sil: async (anahtar: string) => sessionStorage.removeItem(anahtar),
};
