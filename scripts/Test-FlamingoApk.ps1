#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Apk,
    [string] $AndroidHome = $env:ANDROID_HOME,
    [switch] $Unsigned,
    [switch] $PassThru,
    [ValidateRange(1, 2100000000)][int] $ExpectedCode,
    [ValidatePattern('^\d+\.\d+\.\d+$')][string] $ExpectedVersion,
    [ValidatePattern('^[\da-fA-F]{64}$')][string] $Certificate
)

$ErrorActionPreference = 'Stop'
if (-not $AndroidHome -and $IsWindows) { $AndroidHome = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
if (-not $AndroidHome) { throw 'Informe -AndroidHome ou a variável ANDROID_HOME.' }
if ($Unsigned -and $Certificate) { throw 'Para conferir o certificado, use um APK assinado.' }
$tools = Join-Path $AndroidHome 'build-tools/36.0.0'
$binary = if ($IsWindows) { '.exe' } else { '' }
$app = 'br.com.thiagojose.flamingo'
$path = (Resolve-Path -LiteralPath $Apk).Path
$manifest = & "$tools/aapt$binary" dump badging $path
if ($LASTEXITCODE -ne 0) { throw 'Manifesto ilegível.' }
$package = $manifest | Where-Object { $_.StartsWith("package: name='$app' ") }
if (-not $package -or $manifest -match '^application-debuggable') { throw 'O APK deve ser a versão release do Flamingo.' }
if ($package -cnotmatch " versionName='((?:0|[1-9][0-9]{0,8})(?:\.(?:0|[1-9][0-9]{0,8})){2})'(?: |$)") {
    throw 'Nome de versão inválido no manifesto.'
}
$name = $Matches[1]
if ($package -cnotmatch " versionCode='([1-9][0-9]{0,9})'(?: |$)" -or [long]$Matches[1] -gt 2100000000) {
    throw 'Código de versão inválido no manifesto.'
}
$code = [int]$Matches[1]
if ($ExpectedVersion -and $name -cne $ExpectedVersion) {
    throw "Versão divergente. Use o APK do Flamingo $ExpectedVersion."
}
if ($ExpectedCode -and $code -ne $ExpectedCode) {
    throw "Código de versão divergente. Esperado $ExpectedCode."
}
if ($manifest -cnotcontains "application-label:'Flamingo'" -or
    $manifest -cnotcontains "sdkVersion:'28'" -or $manifest -cnotcontains "targetSdkVersion:'37'") {
    throw 'Rótulo ou versões de Android inesperados.'
}

# A lista exata impede a inclusão silenciosa de novas permissões por dependências.
$allowed = @(
    'android.permission.INTERNET'
    'android.permission.ACCESS_NETWORK_STATE'
    'android.permission.REQUEST_INSTALL_PACKAGES'
    'android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION'
    'android.permission.POST_NOTIFICATIONS'
    'android.permission.RECEIVE_BOOT_COMPLETED'
    'android.permission.health.READ_WEIGHT'
    'android.permission.health.READ_BODY_FAT'
    'android.permission.health.READ_BODY_WATER_MASS'
    'android.permission.health.READ_LEAN_BODY_MASS'
    "$app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
)
$requested = & "$tools/aapt$binary" dump permissions $path
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível consultar as permissões.' }
$permissions = @($requested | ForEach-Object {
    if ($_ -match "^uses-permission[^:]*: name='([^']+)'") { $Matches[1] }
})
$changes = Compare-Object -ReferenceObject $allowed -DifferenceObject $permissions -CaseSensitive
if ($changes) {
    $changes | Format-Table | Out-Host
    throw 'Permissões divergentes. Revise o manifesto mesclado.'
}
& "$tools/zipalign$binary" -c -P 16 4 $path | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'O APK não passou na verificação de alinhamento.' }
if (-not $Unsigned) {
    $verifier = if ($IsWindows) { "$tools/apksigner.bat" } else { "$tools/apksigner" }
    $details = & $verifier verify --verbose --print-certs $path
    if ($LASTEXITCODE -ne 0) { throw 'Assinatura inválida.' }
    $digests = @($details | ForEach-Object {
        if ($_ -match '^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$') { $Matches[1] }
    })
    if ($digests.Count -ne 1 -or ($Certificate -and $digests[0] -ne $Certificate)) {
        throw 'Certificado de assinatura inesperado.'
    }
    if (-not $PassThru) { Write-Output "Certificado SHA-256 $($digests[0])" }
}
if ($PassThru) {
    return [pscustomobject]@{ Package = $app; Name = $name; Code = $code }
}
Write-Output $package
Write-Output "Permissões e alinhamento conferidos. SHA-256 $((Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash)"
