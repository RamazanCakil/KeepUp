#!/bin/bash
# KeepUp - AWS Lightsail deneme kurulumu (Ubuntu 24.04, 2 GB bellek)
# Lightsail'de sunucu oluştururken "Add launch script" kutusuna bu dosyanın TAMAMINI yapıştır.
# Sunucu açılınca kendisi kurar (yaklaşık 10 dakika). Bitince sunucuda "sudo keepup-durum" yaz:
# siteye giriş bağlantısını gösterir. Bağlantıyı bilmeyen siteyi göremez.
# Bu bir DENEME kurulumudur: ödeme ve e-posta kapalıdır, gerçek kullanıcı bilgisi girme.

cat > /root/keepup-kur.sh <<'KURULUM_SONU'
#!/bin/bash
set -euo pipefail
export HOME=/root DEBIAN_FRONTEND=noninteractive
umask 022
durum() { echo "$1" > /root/keepup-durum.txt; echo "== $(date '+%H:%M:%S') $1"; }
trap 'durum "HATA: kurulum yarıda kaldı (satır $LINENO). Ayrıntı: sudo tail -n 40 /var/log/keepup-kurulum.log"' ERR

durum "1/4 Programlar kuruluyor"
if [ ! -f /swapfile ]; then
  fallocate -l 2G /swapfile; chmod 600 /swapfile; mkswap /swapfile
  if swapon /swapfile; then echo '/swapfile none swap sw 0 0' >> /etc/fstab; fi
fi
APT="apt-get -y -o DPkg::Lock::Timeout=900"
$APT update
$APT install git curl openssl openjdk-21-jdk-headless mysql-server caddy
printf '[mysqld]\nperformance_schema=OFF\n' > /etc/mysql/mysql.conf.d/keepup.cnf
systemctl restart mysql

durum "2/4 Veritabanı ve ayarlar hazırlanıyor"
id keepup >/dev/null 2>&1 || useradd --system --home-dir /opt/keepup --shell /usr/sbin/nologin keepup
install -d -o keepup -g keepup -m 750 /opt/keepup /opt/keepup/uploads
cd /opt/keepup
# Şifreler burada, sunucunun içinde üretilir; hiçbir yere gönderilmez
if [ ! -f gizli.properties ]; then
  DB_SIFRE=$(openssl rand -hex 24)
  mysql <<SQL
CREATE DATABASE IF NOT EXISTS keepup CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'keepup'@'localhost';
ALTER USER 'keepup'@'localhost' IDENTIFIED BY '$DB_SIFRE';
GRANT ALL ON keepup.* TO 'keepup'@'localhost';
SQL
  (umask 077; cat > gizli.properties <<AYAR
keepup.auth.secret=$(openssl rand -hex 32)
keepup.db.sifre=$DB_SIFRE
keepup.site-url=http://localhost:8080
AYAR
  openssl rand -hex 16 > /root/keepup-anahtar.txt)
  chown keepup:keepup gizli.properties
fi
cat > application-deneme.properties <<'AYAR'
server.address=127.0.0.1
server.port=8080
server.forward-headers-strategy=native
spring.datasource.url=jdbc:mysql://localhost:3306/keepup?connectionTimeZone=Europe/Istanbul
spring.datasource.driverClassName=com.mysql.cj.jdbc.Driver
spring.datasource.username=keepup
spring.datasource.password=${keepup.db.sifre}
spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect
spring.jpa.hibernate.ddl-auto=update
spring.h2.console.enabled=false
spring.web.error.include-message=never
# Deneme sunucusunda e-posta ayarı yok; bağlantı gönderilemeyeceği için doğrulama kapalı
keepup.eposta-dogrulama=false
spring.thymeleaf.cache=true
AYAR

# Sunucunun IP'sine göre https adresini ayarlar. Her açılışta çalışır, çünkü IP değişebilir.
cat > /usr/local/sbin/keepup-adres <<'ADRES'
#!/bin/bash
set -euo pipefail
IP=""
for _ in $(seq 1 30); do
  JETON=$(curl -fsS -m 3 -X PUT -H 'X-aws-ec2-metadata-token-ttl-seconds: 60' http://169.254.169.254/latest/api/token || true)
  IP=$(curl -fsS -m 3 -H "X-aws-ec2-metadata-token: $JETON" http://169.254.169.254/latest/meta-data/public-ipv4 || true)
  if [[ "$IP" =~ ^[0-9]+(\.[0-9]+){3}$ ]]; then break; fi
  IP=""; sleep 3
done
if [ -z "$IP" ]; then echo "Sunucunun IP adresi bulunamadı"; exit 1; fi
ALAN="${IP//./-}.sslip.io"
ANAHTAR=$(cat /root/keepup-anahtar.txt)
sed -i "s|^keepup.site-url=.*|keepup.site-url=https://$ALAN|" /opt/keepup/gizli.properties
cat > /etc/caddy/Caddyfile <<CADDY
$ALAN {
	encode gzip
	request_body {
		max_size 12MB
	}
	header X-Robots-Tag "noindex, nofollow"
	# Giriş bağlantısı tarayıcıya bir çerez bırakır; çerezi olmayan siteyi göremez
	@baglanti path /deneme/$ANAHTAR
	handle @baglanti {
		header Set-Cookie "keepup_deneme=$ANAHTAR; Path=/; Max-Age=15552000; Secure; HttpOnly; SameSite=None"
		header Referrer-Policy no-referrer
		redir * / 302
	}
	@izinli header Cookie *keepup_deneme=$ANAHTAR*
	handle @izinli {
		reverse_proxy 127.0.0.1:8080
	}
	handle {
		respond "Bu site deneme asamasinda." 403
	}
}
CADDY
chown root:caddy /etc/caddy/Caddyfile
chmod 640 /etc/caddy/Caddyfile
echo "https://$ALAN/deneme/$ANAHTAR" > /root/keepup-baglanti.txt
chmod 600 /root/keepup-baglanti.txt
ADRES
cat > /usr/local/sbin/keepup-durum <<'DURUM'
#!/bin/bash
if [ "$(id -u)" != 0 ]; then echo "Başına sudo yaz: sudo keepup-durum"; exit 1; fi
cat /root/keepup-durum.txt
if curl -fsS -m 5 -o /dev/null http://127.0.0.1:8080/ 2>/dev/null; then
  echo "KeepUp çalışıyor. Bu bağlantıyla aç (kimseyle paylaşma):"
  cat /root/keepup-baglanti.txt
else
  echo "KeepUp henüz açık değil."
fi
DURUM
chmod 755 /usr/local/sbin/keepup-adres /usr/local/sbin/keepup-durum
cat > /etc/systemd/system/keepup-adres.service <<'BIRIM'
[Unit]
Description=KeepUp adresini sunucunun IP'sine gore ayarla
After=network-online.target
Wants=network-online.target
Before=caddy.service keepup.service

[Service]
Type=oneshot
ExecStart=/usr/local/sbin/keepup-adres

[Install]
WantedBy=multi-user.target
BIRIM
keepup-adres

durum "3/4 KeepUp derleniyor"
rm -rf /root/keepup-kaynak
git clone --depth 1 https://github.com/RamazanCakil/KeepUp /root/keepup-kaynak
cd /root/keepup-kaynak
MAVEN_OPTS=-Xmx512m sh ./mvnw -B -ntp -q package -DskipTests
install -o keepup -g keepup -m 640 target/KeepUp-*.jar /opt/keepup/keepup.jar

durum "4/4 KeepUp açılıyor"
sed 's/SPRING_PROFILES_ACTIVE=yayin/SPRING_PROFILES_ACTIVE=deneme/' yayin/keepup.service > /etc/systemd/system/keepup.service
systemctl daemon-reload
systemctl enable keepup-adres keepup caddy
systemctl restart keepup
systemctl restart caddy
for _ in $(seq 1 90); do
  if curl -fsS -m 5 -o /dev/null http://127.0.0.1:8080/ 2>/dev/null; then durum "Kurulum bitti."; exit 0; fi
  sleep 2
done
durum "HATA: KeepUp açılmadı. Ayrıntı: sudo journalctl -u keepup -n 60"
exit 1
KURULUM_SONU
bash /root/keepup-kur.sh > /var/log/keepup-kurulum.log 2>&1
