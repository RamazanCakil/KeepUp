#!/bin/bash
# /opt/keepup-yedek/yedek.sh  Her gece veritabanını ve fotoğrafları yedekler, 14 günden eskileri siler.
# root olarak çalışır (MySQL'e şifresiz bağlanır). Yedekleri ara sıra başka bir yere de kopyala.
set -euo pipefail
umask 077
KLASOR=/opt/keepup-yedek
TARIH=$(date +%F)
mysqldump --single-transaction --no-tablespaces keepup | gzip > "$KLASOR/veritabani-$TARIH.sql.gz.tmp"
mv "$KLASOR/veritabani-$TARIH.sql.gz.tmp" "$KLASOR/veritabani-$TARIH.sql.gz"
tar -czf "$KLASOR/fotograflar-$TARIH.tar.gz" -C /opt/keepup uploads
find "$KLASOR" -maxdepth 1 -name '*.gz' -mtime +14 -delete

# Trafik kayıtları: biten günler bir kez kopyalanır, sonradan üzerine yazılmaz; 370 günden eskiler silinir.
if [ -d /opt/keepup/trafik ]; then
  mkdir -p "$KLASOR/trafik"
  find /opt/keepup/trafik -maxdepth 1 -name 'trafik.*.log' ! -name "trafik.$TARIH.log" -exec cp -np -t "$KLASOR/trafik" {} +
  if [ -f /opt/keepup/trafik/ozetler.txt ]; then cp -p /opt/keepup/trafik/ozetler.txt "$KLASOR/trafik/ozetler-$TARIH.txt"; fi
  find "$KLASOR/trafik" -maxdepth 1 -type f -mtime +370 -delete
fi
