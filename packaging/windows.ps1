# Genera el instalador de Windows (.msi) para CleanForge.
# Paso 1: jlink arma un runtime propio con solo los modulos que usamos.
# Paso 2: jpackage envuelve ese runtime en un instalador nativo.
#
# jpackage NO cross-compila: este script solo produce el instalador de Windows.
# Los de macOS y Linux hay que generarlos corriendo sus scripts en esos sistemas.
#
# El script NO asume que haya nada instalado globalmente: Maven sale del wrapper
# del proyecto, jpackage sale del JDK, y WiX se busca tambien en su ruta estandar.
#
# Uso:  .\packaging\windows.ps1

# OJO: no usamos ErrorActionPreference = Stop.
# En PowerShell 5.1 cualquier linea que un .exe escriba en stderr (mvn escribe warnings)
# se convierte en error terminante aunque el comando haya salido con codigo 0.
# Por eso validamos a mano con $LASTEXITCODE despues de cada llamada nativa.
$ErrorActionPreference = "Continue"

$raiz = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $raiz "ui\target\cleanforge-runtime"
$salida = Join-Path $raiz "dist"
$version = "1.0.0"

# ---- Maven: siempre el wrapper del proyecto, nunca un mvn global ----
# El wrapper esta fijado a 3.9.9 y se baja solo la primera vez. Un 'mvn' del PATH
# podria ser otra version, o directamente no existir (que es lo que pasaba antes).
$mvnw = Join-Path $raiz "mvnw.cmd"
if (-not (Test-Path $mvnw)) {
    throw "falta el wrapper de Maven en $mvnw - el proyecto no se construye sin el"
}

# ---- jpackage / jlink: salen del JDK, no del PATH ----
# El shim de Oracle en el PATH solo expone java.exe, no las herramientas de empaquetado.
function Buscar-Jpackage {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\jpackage.exe"))) {
        return (Join-Path $env:JAVA_HOME "bin\jpackage.exe")
    }
    $enPath = Get-Command "jpackage.exe" -ErrorAction SilentlyContinue
    if ($enPath) { return $enPath.Source }

    # ultimo recurso: el JDK mas nuevo instalado en la ruta tipica
    $candidatos = Get-ChildItem "C:\Program Files\Java" -Directory -ErrorAction SilentlyContinue |
        Where-Object { Test-Path (Join-Path $_.FullName "bin\jpackage.exe") } |
        Sort-Object Name -Descending
    if ($candidatos) { return (Join-Path $candidatos[0].FullName "bin\jpackage.exe") }
    return $null
}

$jpackage = Buscar-Jpackage
if (-not $jpackage) {
    throw "no se encontro jpackage. Instala un JDK 21+ o defini JAVA_HOME apuntando a el."
}
# el wrapper y el plugin de jlink necesitan un JDK completo, no el JRE del shim
if (-not $env:JAVA_HOME) {
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $jpackage)
    Write-Host "JAVA_HOME no estaba definido, uso $env:JAVA_HOME"
}

Write-Host "==> Compilando y generando runtime con jlink"
Push-Location $raiz
try {
    # el goal jlink borra y regenera el runtime; limpiamos antes para que no falle
    if (Test-Path $runtime) { Remove-Item -Recurse -Force $runtime }

    & $mvnw clean install "-DskipTests"
    if ($LASTEXITCODE -ne 0) { throw "fallo la compilacion" }

    & $mvnw -pl ui javafx:jlink
    if ($LASTEXITCODE -ne 0) { throw "fallo jlink" }
} finally {
    Pop-Location
}

if (-not (Test-Path $runtime)) { throw "no se genero el runtime en $runtime" }

# ---- WiX: jpackage lo invoca por PATH, asi que si lo encontramos hay que agregarlo ----
# Necesita WiX 3.x (candle/light). Las v4/v5/v6 no sirven para jpackage todavia.
function Buscar-WixBin {
    $enPath = Get-Command "candle.exe" -ErrorAction SilentlyContinue
    if ($enPath) { return (Split-Path -Parent $enPath.Source) }

    $rutas = @(
        "C:\Program Files (x86)\WiX Toolset v3.14\bin",
        "C:\Program Files\WiX Toolset v3.14\bin"
    )
    # y cualquier otra 3.x por si la version instalada cambia
    $rutas += (Get-ChildItem "C:\Program Files (x86)","C:\Program Files" -Directory -Filter "WiX Toolset v3.*" -ErrorAction SilentlyContinue |
        ForEach-Object { Join-Path $_.FullName "bin" })

    foreach ($r in $rutas) {
        if ($r -and (Test-Path (Join-Path $r "candle.exe"))) { return $r }
    }
    return $null
}

$wixBin = Buscar-WixBin
if ($wixBin) {
    $tipo = "msi"
    # jpackage busca candle/light en el PATH: se lo agregamos solo para este proceso
    if (($env:PATH -split ';') -notcontains $wixBin) {
        $env:PATH = "$wixBin;$env:PATH"
    }
    Write-Host "WiX encontrado en $wixBin"
} else {
    $tipo = "app-image"
    Write-Warning "WiX no esta instalado: genero app-image en vez de .msi."
    Write-Warning "Para el instalador real hace falta WiX 3.14.1 (no v4/v5/v6):"
    Write-Warning "https://github.com/wixtoolset/wix3/releases/tag/wix3141rtm"
}

Write-Host "==> Generando paquete ($tipo) con jpackage"
if (-not (Test-Path $salida)) { New-Item -ItemType Directory -Path $salida | Out-Null }

$argumentos = @(
    "--type", $tipo,
    "--name", "CleanForge",
    "--app-version", $version,
    "--vendor", "CleanForge",
    "--description", "Limpieza de disco rapida, inteligente y sin sorpresas",
    "--runtime-image", $runtime,
    "--module", "cleanforge.ui/com.cleanforge.ui.CleanForgeApp",
    # el launcher de jpackage no hereda las opciones del launcher de jlink, van de nuevo
    "--java-options", "--enable-native-access=javafx.graphics",
    "--dest", $salida
)

# estas opciones solo existen para un instalador, no para una app-image
# --win-per-user-install: instala en %LOCALAPPDATA% sin pedir UAC. Sin esto jpackage
# arma un .msi para todo el equipo y falla con error 1925 si no sos administrador.
if ($tipo -eq "msi") {
    $argumentos += @("--win-dir-chooser", "--win-menu", "--win-shortcut", "--win-per-user-install")
}

$icono = Join-Path $PSScriptRoot "cleanforge.ico"
if (Test-Path $icono) { $argumentos += @("--icon", $icono) }

& $jpackage @argumentos
if ($LASTEXITCODE -ne 0) { throw "fallo jpackage" }

Write-Host ""
Write-Host "Listo. Instalador en: $salida"
