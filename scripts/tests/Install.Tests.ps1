#requires -Version 7.4
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/AndroidTools.Fixture.ps1"
$installer = Join-Path $PSScriptRoot '../Install-Flamingo.ps1'
$fixture.Installed = @('package:br.com.thiagojose.flamingo.debug versionCode:999')
$fixture.Installs = 0

function Invoke-FlamingoTestDevice {
    switch ($args -join ' ') {
        'devices' { 'TEST device' }
        '-s TEST shell pm list packages --show-versioncode br.com.thiagojose.flamingo' { $fixture.Installed }
        "-s TEST install -r $apk" { $fixture.Installs++ }
        default { throw 'Comando inesperado no aparelho simulado.' }
    }
}
$device = Join-Path $android "platform-tools/adb$exe"
Set-Alias -Scope Local -Name $device -Value Invoke-FlamingoTestDevice

function Confirm-FlamingoInstallRejected([string] $Reason) {
    $before = $fixture.Installs
    try {
        & $installer -Apk $apk -AndroidHome $android | Out-Null
    } catch {
        if ($_.Exception.Message -match $Reason -and $fixture.Installs -eq $before) { return }
        throw
    }
    throw "Instalação aceita indevidamente. Esperava rejeição por $Reason."
}

try {
    # O arquivo explícito funciona com o APK assinado mesmo sem histórico do Git.
    & $installer -Apk $apk -AndroidHome $android | Out-Null
    foreach ($old in 3,4) {
        $fixture.Installed = @("package:br.com.thiagojose.flamingo versionCode:$old")
        & $installer -Apk $apk -AndroidHome $android | Out-Null
    }
    if ($fixture.Installs -ne 3 -or $fixture.Verified.Count -ne 3) { throw 'Instalação inicial ou atualização incorreta.' }
    $fixture.Installed = @('package:br.com.thiagojose.flamingo versionCode:5')
    Confirm-FlamingoInstallRejected 'mais recente'
    $fixture.Installed = @('package:br.com.thiagojose.flamingo versionCode:inválido')
    Confirm-FlamingoInstallRejected 'código instalado'
    $fixture.Installed = @()
    $fixture.Certificate = 'a' * 64
    Confirm-FlamingoInstallRejected 'Certificado'
    $fixture.Certificate = $certificate
    $fixture.Version = '1.2.x'
    Confirm-FlamingoInstallRejected 'versão'
    $fixture.Version = '1.1.2'
    $fixture.Code = 0
    Confirm-FlamingoInstallRejected 'código'
    $fixture.Code = 4
    $fixture.Package = 'br.com.thiagojose.flamingo.debug'
    Confirm-FlamingoInstallRejected 'release'
    Write-Output 'OK • APK explícito sem Git, versão, certificado e bloqueio de downgrade conferidos.'
} finally {
    Remove-FlamingoTestFiles
}
