# Arranca el backend en local leyendo las variables de .env.local
# ---------------------------------------------------------------
# Uso:
#   $env:DB_PASSWORD = 'tu_clave'
#   .\ejecutar-local.ps1
#
# Lo que ya esté definido en la terminal tiene prioridad; el archivo solo
# completa lo que falte.

$ErrorActionPreference = 'Stop'

$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$archivo = Join-Path $raiz '.env.local'
$ejemplo = Join-Path $raiz '.env.local.example'

if (-not (Test-Path $archivo)) {
    Copy-Item $ejemplo $archivo
    Write-Host ''
    Write-Host 'Se creó' $archivo
    Write-Host 'Abrelo, escribe tu DB_PASSWORD y vuelve a ejecutar este script.' -ForegroundColor Yellow
    Write-Host ''
    exit 1
}

Get-Content $archivo -Encoding UTF8 | ForEach-Object {

    $linea = $_.Trim()

    if (-not $linea -or $linea.StartsWith('#')) { return }

    $indice = $linea.IndexOf('=')

    if ($indice -lt 1) { return }

    $nombre = $linea.Substring(0, $indice).Trim()
    $valor = $linea.Substring($indice + 1).Trim().Trim('"').Trim("'")

    # Un valor vacío no borra lo que ya venga de la terminal.
    if ($valor -eq '') { return }

    $actual = [Environment]::GetEnvironmentVariable($nombre, 'Process')

    if ([string]::IsNullOrEmpty($actual)) {
        [Environment]::SetEnvironmentVariable($nombre, $valor, 'Process')
    }
}

if (-not $env:DB_PASSWORD -or $env:DB_PASSWORD -eq 'CAMBIA_ESTA_CLAVE') {
    Write-Host ''
    Write-Host 'Falta DB_PASSWORD.' -ForegroundColor Red
    Write-Host 'Defínela en la terminal antes de ejecutar:' -ForegroundColor Yellow
    Write-Host "  `$env:DB_PASSWORD = 'tu_clave'" -ForegroundColor Yellow
    Write-Host ''
    exit 1
}

Set-Location $raiz

Write-Host ''
Write-Host 'Arrancando InvenPlay (base:' $env:DB_URL ')' -ForegroundColor Cyan
Write-Host ''

.\mvnw.cmd spring-boot:run
