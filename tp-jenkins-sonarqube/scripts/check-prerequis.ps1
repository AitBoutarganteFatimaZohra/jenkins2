# Verifie les outils du TP, Docker, Jenkins et SonarQube.
function Test-Tool($name, $cmd) {
    if (Get-Command $cmd -ErrorAction SilentlyContinue) {
        Write-Host "[OK]       $name" -ForegroundColor Green
    } else {
        Write-Host "[MANQUANT] $name" -ForegroundColor Red
    }
}
function Test-Url($name, $url) {
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        Write-Host "[OK]       $name repond ($url, HTTP $($r.StatusCode))" -ForegroundColor Green
    } catch {
        Write-Host "[ERREUR]   $name ne repond pas ($url)" -ForegroundColor Red
    }
}

Write-Host "== Outils =="
Test-Tool "Java"   "java"
Test-Tool "Git"    "git"
Test-Tool "Docker" "docker"
Test-Tool "ngrok"  "ngrok"

Write-Host ""
Write-Host "== Docker =="
docker info *> $null
if ($LASTEXITCODE -eq 0) { Write-Host "[OK]       Docker Desktop repond" -ForegroundColor Green }
else { Write-Host "[ERREUR]   Docker Desktop n'est pas demarre" -ForegroundColor Red }

Write-Host ""
Write-Host "== Services =="
Test-Url "Jenkins"   "http://localhost:8080/login"
Test-Url "SonarQube" "http://localhost:9999/api/system/status"

Write-Host ""
Write-Host "== Ports a liberer avant le deploiement =="
foreach ($p in 3306, 8081, 8088, 8089, 8500, 8761, 8888) {
    $used = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
    if ($used) { Write-Host "[OCCUPE]   port $p" -ForegroundColor Yellow }
    else { Write-Host "[LIBRE]    port $p" -ForegroundColor Green }
}
