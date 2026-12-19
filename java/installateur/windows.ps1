# Fabrique PharmaSign pour Windows dans target\installateur\. Java et JavaFX sont inclus.
# A lancer SUR un PC Windows, avec un JDK 25 (jpackage dans le PATH) :
#   powershell -ExecutionPolicy Bypass -File installateur\windows.ps1
# Résultat : PharmaSign-0.1.0-windows.zip (contient PharmaSign.exe) et, si WiX 3 est dans C:\wix314 ou installé,
# l'installateur PharmaSign-0.1.0.exe. Mode d'emploi : docs/membre4/Guide_installateur_Windows.pdf
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$Version = '0.1.0'
$T = 'target\installateur'

function Run($Program, $Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program a échoué ($LASTEXITCODE)" }
}

if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw 'jpackage est introuvable : installez un JDK 25 (pas un JRE), puis ouvrez une nouvelle fenêtre PowerShell.'
}
$Java = (& jpackage --version | Select-Object -Last 1)
if ($Java -notlike '25*') {
    throw "Il faut le JDK 25 ; celui trouvé est le $Java."
}
# Maven doit prendre le même JDK que jpackage
$env:JAVA_HOME = Split-Path (Split-Path (Get-Command jpackage).Source)

Write-Host '1/4  Compilation (la première fois : téléchargements, quelques minutes)...'
Run '.\mvnw.cmd' @('-q', 'clean', 'package', '-DskipTests')
Write-Host '2/4  Préparation de JavaFX...'
Run '.\mvnw.cmd' @('-q', 'dependency:copy-dependencies', '-DincludeScope=runtime', "-DoutputDirectory=$T\dependances")

New-Item -ItemType Directory -Force "$T\javafx", "$T\app" | Out-Null
Move-Item "$T\dependances\javafx-*-win*.jar" "$T\javafx"
Remove-Item "$T\dependances\javafx-*.jar"
Move-Item "$T\dependances\*.jar" "$T\app"
Copy-Item 'target\pharmasign-*.jar' "$T\app\pharmasign.jar"

$Common = @('--dest', $T, '--name', 'PharmaSign', '--app-version', $Version, '--vendor', 'Equipe PharmaSign',
    '--input', "$T\app", '--main-jar', 'pharmasign.jar', '--main-class', 'com.ledmatrix.Launcher',
    '--module-path', "$T\javafx", '--add-modules', 'javafx.controls,java.logging,java.sql,java.desktop,jdk.jfr,jdk.unsupported',
    '--jlink-options', '--strip-debug --no-header-files --no-man-pages',
    '--java-options', '--enable-native-access=javafx.graphics', '--icon', 'installateur\pharmasign.ico')

# 1. Le programme prêt à l'emploi : un dossier avec PharmaSign.exe, et son archive .zip
Write-Host '3/4  Fabrication de PharmaSign.exe...'
Run 'jpackage' ($Common + @('--type', 'app-image'))
Compress-Archive -Force "$T\PharmaSign" "$T\PharmaSign-$Version-windows.zip"

# 2. L'installateur, seulement si WiX 3 est là. L'identifiant ne doit jamais changer : il permet les mises à jour.
$Wix = Get-Item 'C:\wix314\candle.exe', 'C:\Program Files (x86)\WiX Toolset v3.*\bin\candle.exe' -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($Wix) {
    $env:Path = "$($Wix.DirectoryName);$env:Path"
}
if (Get-Command candle -ErrorAction SilentlyContinue) {
    Write-Host '4/4  Fabrication de l''installateur...'
    Run 'jpackage' ($Common + @('--type', 'exe', '--win-menu', '--win-shortcut', '--win-dir-chooser', '--win-per-user-install',
        '--win-upgrade-uuid', '5a0c6b5e-6d0b-4c55-9a53-2f6f4b0e7d11'))
} else {
    Write-Host '4/4  WiX introuvable (C:\wix314) : pas d''installateur, mais le .zip est utilisable.' -ForegroundColor Yellow
}
Write-Host "`nTERMINÉ. Résultats dans $((Get-Location).Path)\$T :" -ForegroundColor Green
Get-ChildItem "$T\*.exe", "$T\*.zip" | Format-Table Name, Length
