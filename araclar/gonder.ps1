# Değişiklikleri GitHub'a gönderir. Kullanım: .\gonder "ne değiştirdiğin"
# Önce gizli anahtar ve kişisel dosya var mı bakar; varsa hiçbir şey göndermez.
param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Mesaj)

[Console]::OutputEncoding = [Text.Encoding]::UTF8
# Uzun listede git "(END)" yazıp tuş beklemesin
$env:GIT_PAGER = 'cat'
Set-Location -LiteralPath (Split-Path $PSScriptRoot -Parent)

function Dur($metin) { Write-Host "DURDU: $metin" -ForegroundColor Red; exit 1 }

# Şifre ve anahtarları gizli.properties'ten okur, ekrana yazmaz
$gizliler = @()
if (Test-Path gizli.properties) {
    foreach ($satir in [IO.File]::ReadAllLines("$PWD\gizli.properties")) {
        if ($satir -match '^\s*([^#!=\s][^=]*)=(.*)$') {
            $ad = $Matches[1].Trim(); $deger = $Matches[2].Trim()
            if ($ad -match 'key|secret|sifre|anahtar|kod' -and $deger.Length -ge 6) { $gizliler += $deger }
        }
    }
}

# Bir commit'te ya da ağaçta gitmemesi gereken bir şey varsa açıklamasını döndürür
function Sakincali($agac) {
    $yollar = git -c core.quotepath=false ls-tree -r --name-only $agac
    if ($LASTEXITCODE -ne 0) { return 'Dosya listesi okunamadı.' }
    $yasak = $yollar | Where-Object {
        $_ -match '(^|/)(gizli\.properties|\.env|google-services\.json)$|\.(jks|p8|p12|pem|key)$|^(uploads|uploads-yedek|data|trafik|target)/|(^|/)node_modules/|^sunum/.*Katman'
    }
    if ($yasak) { return "Bu dosyalar GitHub'a gitmemeli: $($yasak -join ', ')" }
    $aramalar = @(, @('-E', '-e', 'sandbox-[A-Za-z0-9]{20,}|BEGIN [A-Z ]*PRIVATE KEY'))
    foreach ($g in $gizliler) { $aramalar += , @('-F', '-e', $g.Replace('"', '\"')) }
    foreach ($a in $aramalar) {
        $bulunan = git -c core.quotepath=false grep -l @a $agac -- ':!araclar/gonder.ps1'
        if ($LASTEXITCODE -gt 1) { return 'Gizli anahtar taraması çalışmadı.' }
        if ($bulunan) { return "Şu dosyada gizli bir anahtar yazıyor: $(($bulunan -replace '^[0-9a-f]+:', '') -join ', ')" }
    }
}

if ((git branch --show-current) -ne 'main') { Dur "'main' dalında değilsin. Önce şunu yaz: git switch main" }

Write-Host "GitHub kontrol ediliyor..."
git fetch -q origin main
if ($LASTEXITCODE -ne 0) { Dur "GitHub'a ulaşılamadı. İnterneti kontrol et." }

git -c core.safecrlf=false add -A
if ($LASTEXITCODE -ne 0) { Dur 'Dosyalar hazırlanamadı.' }
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) {
    $sorun = Sakincali (git write-tree)
    if ($sorun) { git reset -q; Dur "$sorun`nHiçbir şey gönderilmedi, dosyaların duruyor." }
    git -c core.quotepath=false diff --cached --stat
    $yazi = "$Mesaj".Trim()
    if (-not $yazi) { $yazi = "Güncelleme $(Get-Date -Format 'dd.MM.yyyy HH:mm')" }
    $gecici = [IO.Path]::GetTempFileName()
    [IO.File]::WriteAllText($gecici, $yazi)
    git commit -q -F $gecici
    $sonuc = $LASTEXITCODE
    Remove-Item $gecici
    if ($sonuc -ne 0) { Dur 'Commit oluşturulamadı.' }
}

# GitHub'da burada olmayan commit varsa önce onları al
if ([int](git rev-list --count HEAD..origin/main) -gt 0) {
    git rebase -q origin/main
    if ($LASTEXITCODE -ne 0) { git rebase --abort; Dur "GitHub'daki değişiklikler seninkilerle çakışıyor. Değişikliklerin bilgisayarında kayıtlı, gönderilmedi." }
}

$gidecek = @(git rev-list origin/main..HEAD)
if ($gidecek.Count -eq 0) { Write-Host 'Gönderilecek yeni değişiklik yok.' -ForegroundColor Yellow; exit 0 }
foreach ($c in $gidecek) {
    $sorun = Sakincali $c
    if ($sorun) { Dur "$sorun`nBu, $($c.Substring(0,7)) numaralı commit'te. Hiçbir şey gönderilmedi." }
}

git push -q origin main
if ($LASTEXITCODE -ne 0) { Dur "Gönderilemedi. Commit bilgisayarında duruyor; .\gonder yazarak tekrar dene." }
Write-Host "Tamam, GitHub'a gönderildi: https://github.com/RamazanCakil/KeepUp" -ForegroundColor Green
