# Builds the Angular app, bundles it into the Spring Boot resources, and packages
# a single runnable JAR:
#     backend/target/tunisian-rami-backend-0.1.0-SNAPSHOT.jar
#
# Usage (from the repo root):  ./build.ps1
$root = $PSScriptRoot

# Put scoop-installed tools (node / mvn / jdk) on PATH for this session.
$env:Path = [System.Environment]::GetEnvironmentVariable("Path","User") + ";" +
            [System.Environment]::GetEnvironmentVariable("Path","Machine")

Write-Host "==> Building the Angular app..." -ForegroundColor Cyan
Push-Location "$root/frontend"
if (-not (Test-Path node_modules)) { npm install }
npm run build
if ($LASTEXITCODE -ne 0) { Pop-Location; throw "Angular build failed" }
Pop-Location

Write-Host "==> Bundling the SPA into the backend..." -ForegroundColor Cyan
$static = Join-Path $root "backend\src\main\resources\static"
if (Test-Path $static) { Remove-Item $static -Recurse -Force }
New-Item -ItemType Directory -Force -Path $static | Out-Null
Copy-Item "$root\frontend\dist\frontend\browser\*" $static -Recurse -Force

Write-Host "==> Packaging the Spring Boot JAR..." -ForegroundColor Cyan
Push-Location "$root/backend"
mvn -B -DskipTests package
if ($LASTEXITCODE -ne 0) { Pop-Location; throw "Maven package failed" }
Pop-Location

$jar = Get-ChildItem "$root\backend\target\*.jar" |
       Where-Object { $_.Name -notlike "*sources*" } | Select-Object -First 1
Write-Host ""
Write-Host "Done. Run it with:" -ForegroundColor Green
Write-Host "    java -jar `"$($jar.FullName)`"" -ForegroundColor Green
Write-Host "Then open http://localhost:8080"
