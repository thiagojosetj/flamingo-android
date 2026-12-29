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
$expected = @{}
$certificate = 'bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88'
$filename = 'Flamingo.apk'
if (-not $Apk) {
    $version = & "$PSScriptRoot/Get-FlamingoVersion.ps1"
    $expected = @{ ExpectedVersion = $version.Name; ExpectedCode = $version.Code }
    $Apk = Join-Path (Split-Path -Parent $PSScriptRoot) "dist/$($version.Name)/$filename"
    if (-not (Test-Path -LiteralPath $Apk -PathType Leaf)) {
        throw "Baixe https://github.com/thiagojosetj/flamingo-android/releases/download/v$($version.Name)/$filename e passe o caminho em -Apk."
    }
}
$path = (Resolve-Path -LiteralPath $Apk).Path
$verified = & "$PSScriptRoot/Test-FlamingoApk.ps1" -Apk $path -Certificate $certificate -AndroidHome $AndroidHome -PassThru @expected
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
# O filtro de pacotes do Android é parcial e também pode listar o APK de desenvolvimento.
$packages = @(& $adb -s $Serial shell pm list packages --show-versioncode $verified.Package)
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível consultar a versão instalada pelo ADB.' }
foreach ($line in $packages) {
    if (($line -split '\s+')[0] -cne "package:$($verified.Package)") { continue }
    if ($line -cnotmatch '\bversionCode:([0-9]{1,18})(?:\s|$)') {
        throw 'Não foi possível confirmar o código instalado.'
    }
    if ([long]$Matches[1] -gt $verified.Code) {
        throw 'O celular já tem uma versão mais recente. Mantenha o Flamingo instalado para preservar o diário.'
    }
}
# Sem -d e sem desinstalação. O Android mantém a verificação final de versão e assinatura.
& $adb -s $Serial install -r $path
if ($LASTEXITCODE -ne 0) { throw 'O Android recusou a instalação. Verifique a mensagem no aparelho.' }
Write-Output 'Flamingo instalado. Abra o app pelo ícone no celular.'
