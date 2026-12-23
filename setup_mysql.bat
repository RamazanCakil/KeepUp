@echo off
chcp 65001 >nul
echo ====================================================================
echo  KeepUp - MySQL Veritabani Kurulum ve Veri Aktarim Araci
echo ====================================================================
echo.
echo Bu arac 'keepup_db' veritabanini olusturur ve keepup_mysql_dump.sql
echo dosyasindaki tum rotalarinizi, postlarinizi ve sohbetlerinizi aktarir.
echo.
set /p MYSQL_USER=MySQL Kullanici Adi [Varsayilan: root]: 
if "%MYSQL_USER%"=="" set MYSQL_USER=root

set /p MYSQL_PASS=MySQL Sifresi [bos ise Enter]: 

echo.
echo [1/2] MySQL servisi baslatiliyor (gerekirse)...
net start MySQL80 >nul 2>&1

echo [2/2] keepup_mysql_dump.sql veritabanina yukleniyor...
if "%MYSQL_PASS%"=="" (
    "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u %MYSQL_USER% < "%~dp0keepup_mysql_dump.sql"
) else (
    "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u %MYSQL_USER% -p%MYSQL_PASS% < "%~dp0keepup_mysql_dump.sql"
)

if %ERRORLEVEL% EQU 0 (
    echo.
    echo ====================================================================
    echo [BASARILI] keepup_db veritabani olusturuldu ve tum veriler aktarildi!
    echo ====================================================================
    echo.
    echo Spring Boot uygulamasini MySQL ile calistirmak icin:
    echo application.properties dosyasinda spring.profiles.active=mysql yapabilir
    echo veya su komutla baslatabilirsiniz:
    echo.
    echo mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=mysql
    echo.
) else (
    echo.
    echo [BILGI] mysql.exe dogrudan calistirilmadiysa:
    echo 1. MySQL Workbench 8.0 programini acin.
    echo 2. keepup_mysql_dump.sql dosyasini acip 'Run' (Simsek) butonuna basin.
)
echo.
pause
