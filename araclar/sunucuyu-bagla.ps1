# Sunucuyu GitHub'a baglar: bundan sonra main'e gonderilen kod sunucuya kendisi yuklenir (.github/workflows/keepup.yml).
# Bir kez calistirilir. Sunucunun IP adresi degisirse yeni adresle yeniden calistir: .\sunucuyu-bagla 1.2.3.4
param([Parameter(Mandatory = $true)][ValidatePattern('^\d+(\.\d+){3}$')][string]$IP)

$PEM = "$HOME\.ssh\keepup-anahtar.pem"
if (-not (Test-Path -LiteralPath $PEM)) { Write-Host "DURDU: $PEM bulunamadi." -ForegroundColor Red; exit 1 }
$BETIK = @'
set -euo pipefail
cat > /usr/local/sbin/keepup-yukle <<'YUKLE'
#!/bin/bash
# GitHub Actions'tan gelen keepup.jar dosyasini yukler: yedek alir, degistirir, acilmazsa eskiye doner.
# Ciktisi GitHub'da herkese acik gorunur: buraya sunucu gunlugu ya da sifre yazdirma.
set -euo pipefail
exec 9> /run/keepup-yukle.lock
YENI=/opt/keepup-yedek/gelen.jar
K=/var/log/keepup-yukle.log
if [ -z "${KEEPUP_ICERIDE:-}" ]; then
  flock -w 600 9
  install -d -m 700 /opt/keepup-yedek
  cat > $YENI
  if ! python3 -m zipfile -t $YENI > /dev/null 2>&1; then echo "HATA: dosya eksik geldi, hicbir sey degismedi."; exit 1; fi
  # Baglanti kopsa da is yarim kalmasin diye ayri bir islemde calisir
  : > $K
  S=0
  systemd-run --quiet --collect --wait --unit=keepup-yukleme -E KEEPUP_ICERIDE=1 -p StandardOutput=append:$K -p StandardError=append:$K "$0" || S=$?
  cat $K
  exit $S
fi
umask 077
trap 'systemctl start keepup || true; echo "HATA: yukleme yarida kaldi (satir $LINENO)."' ERR
acildi_mi() {
  for _ in $(seq 1 90); do
    if curl -fsS -m 5 -o /dev/null http://127.0.0.1:8080/ 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}
YEDEK=/opt/keepup-yedek/yukleme-$(date +%F-%H%M%S)
mkdir $YEDEK
mysqldump --single-transaction --no-tablespaces keepup | gzip > $YEDEK/veritabani.sql.gz
cp -p /opt/keepup/keepup.jar /opt/keepup/*.properties $YEDEK/
echo "Yedek alindi."
D=/opt/keepup/application-deneme.properties
if [ -f $D ] && ! grep -q '^keepup.eposta-dogrulama=' $D && ! grep -q '^keepup.posta.sunucu=.' /opt/keepup/gizli.properties; then
  printf '\n# E-posta ayari yok, dogrulama baglantisi gonderilemez\nkeepup.eposta-dogrulama=false\n' >> $D
fi
install -o keepup -g keepup -m 640 $YENI /opt/keepup/keepup.jar
rm -f $YENI
systemctl restart keepup || true
if acildi_mi; then
  ls -1dt /opt/keepup-yedek/yukleme-* | tail -n +6 | xargs -r rm -rf
  echo "KeepUp yeni surumle acildi."
  exit 0
fi
cp -p $YEDEK/keepup.jar /opt/keepup/keepup.jar
systemctl restart keepup || true
if acildi_mi; then echo "HATA: yeni surum acilmadi, eski surume donuldu."; else echo "HATA: yeni surum de eski surum de acilmadi."; fi
echo "Nedeni sunucuda: sudo journalctl -u keepup -n 200"
exit 1
YUKLE
chmod 755 /usr/local/sbin/keepup-yukle
# Sunucu yeniden baslayinca adres ayniysa Caddy ayarina dokunma (odeme adresi silinmesin)
A=/usr/local/sbin/keepup-adres
if [ -f $A ] && ! grep -q 'ayni adres' $A; then
  sed -i '/^ALAN=/a if grep -qF "$ALAN" /etc/caddy/Caddyfile; then exit 0; fi # ayni adres' $A
fi
# GitHub'a verilecek anahtar: bununla yalnizca yukaridaki komut calisir, sunucuya girilemez
G=$(mktemp -d)
ssh-keygen -q -t ed25519 -N '' -C keepup-github -f $G/a
Y=/home/ubuntu/.ssh/authorized_keys
sed -i '/ keepup-github$/d' $Y
if [ -n "$(tail -c 1 $Y)" ]; then echo >> $Y; fi
echo "restrict,command=\"sudo /usr/local/sbin/keepup-yukle\" $(cat $G/a.pub)" >> $Y
echo "ANAHTAR:$( { echo "$IP"; cut -d' ' -f1,2 /etc/ssh/ssh_host_ed25519_key.pub; cat $G/a; } | base64 -w0)"
rm -rf $G
'@
$BETIK = "IP=$IP`n" + $BETIK.Replace("`r", "")
$B64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($BETIK))
$CIKTI = ssh -i $PEM "ubuntu@$IP" "echo $B64 | base64 -d | sudo bash"
$SATIR = $CIKTI | Where-Object { $_ -like "ANAHTAR:*" }
if (-not $SATIR) {
    $CIKTI
    Write-Host "DURDU: sunucu ayarlanamadi. Yukaridaki yaziyi Claude'a gonder." -ForegroundColor Red
    exit 1
}
Set-Clipboard -Value $SATIR.Substring(8)
Start-Process "https://github.com/RamazanCakil/KeepUp/settings/secrets/actions/new"
Write-Host "TAMAM, anahtar kopyalandi. Acilan sayfada:" -ForegroundColor Green
Write-Host "  Name:   KEEPUP_SUNUCU"
Write-Host "  Secret: kutuya tikla, Ctrl+V"
Write-Host "  Sonra Add secret dugmesine bas (KEEPUP_SUNUCU zaten varsa onu acip Update de)."
