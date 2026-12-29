# Pone en GitHub la clave de firma (la misma de Amable PC) para que el repositorio Amable-Music compile el APK firmado.
# Se ejecuta una sola vez. Los secretos no se muestran en pantalla.
$repo = 'GCalabro12/Amable-Music-Android'
$claves = 'D:\Google Drive (info@practicaintegral.club)\2DV Area1º PRAC. INTEG.CLUB\2DV 3.2 +Prod APP\APPs WEBs\0  App  Amable PC\Android\Claves'
$p12 = Join-Path $claves 'pasos-release.p12'
$pw  = Join-Path $claves 'keystore-password.txt'
if (-not (Test-Path $p12) -or -not (Test-Path $pw)) { Write-Host 'No encuentro la carpeta Claves de Amable PC.'; exit 1 }
[Convert]::ToBase64String([IO.File]::ReadAllBytes($p12)) | gh secret set KEYSTORE_BASE64 -R $repo
(Get-Content -Raw $pw).Trim() | gh secret set KEYSTORE_PASSWORD -R $repo
Write-Host ''
Write-Host 'Secretos puestos en el repositorio:'
gh secret list -R $repo
