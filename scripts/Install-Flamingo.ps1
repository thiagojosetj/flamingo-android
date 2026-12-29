#requires -Version 7.0
[CmdletBinding()]
param(
    [string] $Apk,
    [string] $Serial,
    [string] $AndroidHome = $env:ANDROID_HOME
)

$ErrorActionPreference = 'Stop'
if (-not $AndroidHome -and $IsWindows) { $AndroidHome = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
if (-not $AndroidHome) { throw 'Informe -AndroidHome ou a variável ANDROID_HOME.' }
$adb = Join-Path $AndroidHome $(if ($IsWindows) { 'platform-tools/adb.exe' } else { 'platform-tools/adb' })
$version = & "$PSScriptRoot/Get-FlamingoVersion.ps1"
$certificate = 'bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88'
$filename = 'Flamingo.apk'
if (-not $Apk) {
    $Apk = Join-Path (Split-Path -Parent $PSScriptRoot) "dist/$($version.Name)/$filename"
    if (-not (Test-Path -LiteralPath $Apk -PathType Leaf)) {
        throw "Baixe https://github.com/thiagojosetj/flamingo-android/releases/download/v$($version.Name)/$filename e passe o caminho em -Apk."
    }
}
$path = (Resolve-Path -LiteralPath $Apk).Path
& "$PSScriptRoot/Test-FlamingoApk.ps1" -Apk $path -Certificate $certificate -ExpectedVersion $version.Name -ExpectedCode $version.Code -AndroidHome $AndroidHome
$listed = & $adb devices
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível consultar os aparelhos pelo ADB.' }
$ready = @($listed | ForEach-Object {
    if ($_ -match '^(\S+)\s+device$') { $Matches[1] }
})
if ($Serial) {
    if ($ready -cnotcontains $Serial) { throw 'O aparelho selecionado não está conectado ou autorizado.' }
} else {
    $phones = @($ready | Where-Object { $_ -notmatch '^emulator-' })
    if ($phones.Count -ne 1) { throw 'Conecte um aparelho autorizado ou use -Serial para escolher o destino.' }
    $Serial = $phones[0]
}
& $adb -s $Serial install -r $path
if ($LASTEXITCODE -ne 0) { throw 'O Android recusou a instalação. Verifique a mensagem no aparelho.' }
Write-Output 'Flamingo instalado. Abra o app pelo ícone no celular.'
