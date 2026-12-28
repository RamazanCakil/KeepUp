import { SITE } from '@/api/adres';
import type { Nokta } from '@/ortak/harita';

/** Uygulamadan haritaya gönderilen komutlar */
export type HaritaKomutu =
  | { tur: 'rota'; noktalar: Nokta[]; kesikli?: boolean; sigdir?: boolean; uclariGizli?: boolean }
  | { tur: 'isaretler'; noktalar: Nokta[] }
  | { tur: 'merkez'; konum: Nokta; yakinlik?: number }
  | { tur: 'ben'; konum: Nokta; iz?: Nokta[] }
  | { tur: 'digerleri'; kisiler: { id: number; ad: string; konum: Nokta }[] }
  | { tur: 'acil'; kisiler: { ad: string; konum: Nokta }[]; ilkler: { yazi: string; konum: Nokta; bitti: boolean }[] };

/** Haritadan uygulamaya gelenler */
export type HaritaOlayi = { tur: 'hazir' } | { tur: 'dokunma'; konum: Nokta };

/**
 * Sitedeki haritanın aynısı (Leaflet + OpenStreetMap). Leaflet dosyaları KeepUp sunucusundan gelir.
 * Komutlar komut() ile alınır; kişi adları textContent ile yazılır, HTML olarak yorumlanmaz.
 */
export const haritaSayfasi = `<!DOCTYPE html><html lang="tr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta name="referrer" content="strict-origin-when-cross-origin">
<link rel="stylesheet" href="${SITE}/vendor/leaflet/leaflet.css"><script src="${SITE}/vendor/leaflet/leaflet.js"></script>
<style>html,body,#h{margin:0;height:100%;background:#e2e8f0}
.nokta{width:14px;height:14px;border-radius:50%;border:3px solid #fff;box-shadow:0 0 0 2px rgba(0,0,0,.25)}
.ad{position:absolute;top:22px;left:50%;transform:translateX(-50%);white-space:nowrap;background:rgba(15,23,42,.85);color:#fff;font:11px sans-serif;padding:2px 6px;border-radius:6px}
.ilk{position:relative;width:22px;height:22px;box-sizing:border-box;border-radius:50%;border:4px solid #b91c1c;background:#fff;box-shadow:0 0 0 2px #fff}
.ilk span{position:absolute;bottom:24px;left:50%;transform:translateX(-50%);white-space:nowrap;background:#b91c1c;color:#fff;font:bold 11px sans-serif;padding:2px 7px;border-radius:6px}
.ilk.bitti{border-color:#475569}.ilk.bitti span{background:#475569}
#don{display:none;position:absolute;left:14px;bottom:26px;z-index:1000;padding:13px 16px;border:0;border-radius:99px;background:#fff;color:#047857;font:bold 14px sans-serif;box-shadow:0 4px 14px rgba(0,0,0,.3)}
.bayrak{font-size:24px;line-height:1}</style></head><body><div id="h"></div><button id="don" type="button">◎ Konumuma dön</button><script>
(function(){
  function gonder(o){var m=JSON.stringify(o);if(window.ReactNativeWebView)window.ReactNativeWebView.postMessage(m);else parent.postMessage(m,'*');}
  var h=L.map('h',{zoomControl:false}).setView([41.0082,28.9784],12);
  L.control.zoom({position:'bottomright'}).addTo(h);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{attribution:'© OpenStreetMap',maxZoom:19}).addTo(h);
  var rota=L.layerGroup().addTo(h),isaret=L.layerGroup().addTo(h),acil=L.layerGroup().addTo(h),ben=null,iz=null,kisiler={};
  // Harita kişiyi izler; elle kaydırılınca ya da başka bir yere bakılınca durur, düğmeyle sürer
  var izliyor=true,don=document.getElementById('don');
  function izle(acik){izliyor=acik;don.style.display=acik||!ben?'none':'block';if(acik&&ben)h.panTo(ben.getLatLng());}
  h.on('dragstart',function(){izle(false);});don.onclick=function(){izle(true);};
  function daire(p,renk,r){return L.circleMarker(p,{radius:r,color:'#fff',weight:3,fillColor:renk,fillOpacity:1});}
  function kisiIkonu(renk,ad){var d=document.createElement('div'),n=document.createElement('div'),a=document.createElement('div');
    n.className='nokta';n.style.background=renk;if(renk==='#dc2626')n.style.boxShadow='0 0 0 8px rgba(220,38,38,.35)';a.className='ad';a.textContent=ad;d.appendChild(n);d.appendChild(a);
    return L.divIcon({className:'',html:d,iconSize:[20,20],iconAnchor:[10,10]});}
  var komutlar={
    rota:function(k){rota.clearLayers();if(k.noktalar.length<2)return;
      var c=L.polyline(k.noktalar,{color:'#0284c7',weight:5,opacity:k.kesikli?.55:.95,dashArray:k.kesikli?'8,8':null}).addTo(rota);
      if(k.sigdir){if(!k.uclariGizli){daire(k.noktalar[0],'#10b981',8).addTo(rota);
        L.marker(k.noktalar[k.noktalar.length-1],{icon:L.divIcon({className:'',html:'<div class="bayrak">🏁</div>',iconSize:[28,28],iconAnchor:[6,26]})}).addTo(rota);}
        h.fitBounds(c.getBounds(),{paddingTopLeft:[30,k.kesikli?90:30],paddingBottomRight:[30,30]});}},
    isaretler:function(k){isaret.clearLayers();k.noktalar.forEach(function(p,i){var ilk=i===0,son=i>0&&i===k.noktalar.length-1;
      daire(p,ilk?'#10b981':son?'#ef4444':'#0284c7',ilk||son?9:6).addTo(isaret);});},
    merkez:function(k){izle(false);h.setView(k.konum,k.yakinlik||h.getZoom());},
    ben:function(k){if(!ben){ben=L.marker(k.konum,{icon:kisiIkonu('#10b981','Sen'),zIndexOffset:1000}).addTo(h);iz=L.polyline([],{color:'#10b981',weight:5}).addTo(h);if(izliyor)h.setView(k.konum,Math.max(15,h.getZoom()));}
      if(k.iz)iz.setLatLngs(k.iz);else iz.addLatLng(k.konum);ben.setLatLng(k.konum);izle(izliyor);},
    acil:function(k){acil.clearLayers();k.kisiler.forEach(function(p){L.marker(p.konum,{icon:kisiIkonu('#dc2626','🆘 '+p.ad),zIndexOffset:2000}).addTo(acil);});
      k.ilkler.forEach(function(p){var d=document.createElement('div'),a=document.createElement('span');d.className='ilk'+(p.bitti?' bitti':'');a.textContent=p.yazi;d.appendChild(a);
        L.marker(p.konum,{icon:L.divIcon({className:'',html:d,iconSize:[22,22],iconAnchor:[11,11]}),zIndexOffset:1500}).addTo(acil);});},
    digerleri:function(k){var var_={};k.kisiler.forEach(function(p){var_[p.id]=1;
      if(kisiler[p.id])kisiler[p.id].setLatLng(p.konum);else kisiler[p.id]=L.marker(p.konum,{icon:kisiIkonu('#6366f1',p.ad)}).addTo(h);});
      Object.keys(kisiler).forEach(function(id){if(!var_[id]){h.removeLayer(kisiler[id]);delete kisiler[id];}});}
  };
  window.komut=function(k){komutlar[k.tur](k);};
  if(!window.ReactNativeWebView)addEventListener('message',function(e){if(e.source===parent)window.komut(JSON.parse(e.data));});
  h.on('click',function(e){gonder({tur:'dokunma',konum:[e.latlng.lat,e.latlng.lng]});});
  new ResizeObserver(function(){h.invalidateSize();}).observe(document.getElementById('h'));
  gonder({tur:'hazir'});
})();
</script></body></html>`;
