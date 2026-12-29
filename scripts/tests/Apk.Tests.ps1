#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Apk,
    [Parameter(Mandatory)][string] $Version,
    [Parameter(Mandatory)][int] $Code,
    [switch] $Unsigned
)
$ErrorActionPreference = 'Stop'
$test = Join-Path $PSScriptRoot '../Test-FlamingoApk.ps1'
function Confirm-FlamingoApkRejected([string] $Name, [int] $Number, [string] $Message) {
    try {
        & $test -Apk $Apk -ExpectedVersion $Name -ExpectedCode $Number -Unsigned:$Unsigned | Out-Null
    } catch {
        if ($_.Exception.Message -match $Message) { return }
        throw
    }
    throw "Um APK com versão divergente foi aceito ($Name, $Number)."
}
& $test -Apk $Apk -ExpectedVersion $Version -Unsigned:$Unsigned | Out-Null
$otherCode = if ($Code -lt 2100000000) { $Code + 1 } else { $Code - 1 }
Confirm-FlamingoApkRejected $Version $otherCode 'Código de versão divergente'
Confirm-FlamingoApkRejected $(if ($Version -eq '0.0.0') { '0.0.1' } else { '0.0.0' }) $Code 'Versão divergente'
& $test -Apk $Apk -ExpectedVersion $Version -ExpectedCode $Code -Unsigned:$Unsigned | Out-Null
Write-Output 'OK • Apenas o nome e o código reais do APK foram aceitos.'
