#requires -Version 7.4
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/AndroidTools.Fixture.ps1"
$publish = Join-Path $PSScriptRoot '../Publish-Flamingo.ps1'
$origin = 'thiagojosetj/flamingo-android'
$baseUrl = "https://github.com/$origin/releases"
$revision = 'a' * 40
$environment = @{
    GITHUB_ACTIONS = 'true'; GITHUB_REPOSITORY = $origin; GITHUB_SHA = $revision
    GITHUB_REF = 'refs/heads/main'; GITHUB_EVENT_NAME = 'push'; ANDROID_HOME = $android
    GITHUB_STEP_SUMMARY = (Join-Path $folder 'summary.txt')
}
$previousEnv = @{}

function Get-FlamingoFixtureDigest([byte[]] $Bytes) {
    [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($Bytes)).ToLowerInvariant()
}

function Invoke-FlamingoTestApi {
    if ($remote.Initial -and $args[0] -ceq 'api' -and $args[1] -ceq '--method' -and $args[2] -ceq 'POST' -and
        $args[3] -ceq "repos/$origin/git/refs" -and "sha=$revision" -cin $args -and 'ref=refs/tags/v1.1.2' -cin $args) {
        $remote.Writes++
        return
    }
    if ($remote.Initial -and $args[0] -ceq 'release' -and $args[1] -ceq 'create' -and
        $args[2] -ceq 'v1.1.2' -and '--verify-tag' -cin $args) {
        $remote.Writes++
        return
    }
    if ($args[0] -cne 'api' -or '--method' -cin $args) {
        $remote.Writes++
        throw 'Uma reexecução tentou publicar ou alterar uma tag.'
    }
    switch ($args[1]) {
        "repos/$origin/releases/latest" {
            if ($remote.Initial) { '{"tag_name":"v1.0.0"}' } else { $remote.Release | ConvertTo-Json -Depth 6 -Compress }
        }
        "repos/$origin/releases/tags/v1.1.2" { $remote.Release | ConvertTo-Json -Depth 6 -Compress }
        "repos/$origin/git/matching-refs/tags/v1.1.2" { if (-not $remote.Initial) { 'refs/tags/v1.1.2' } }
        "repos/$origin/commits/v1.1.2" { $revision }
        "repos/$origin/commits/main" { $revision }
        default { throw "Endpoint inesperado no teste de reexecução." }
    }
}

function Invoke-FlamingoTestDownload {
    param([string]$Uri, [string]$OutFile, [int]$TimeoutSec, [int]$MaximumRedirection)
    switch ($Uri) {
        "$baseUrl/latest/download/Flamingo.apk" { [IO.File]::WriteAllBytes($OutFile, $remote.Apk) }
        "$baseUrl/download/v1.1.2/SHA256SUMS.txt" { [IO.File]::WriteAllBytes($OutFile, $remote.Sums) }
        default { throw 'Endereço inesperado para a publicação.' }
    }
    $fixture.Certificate = $remote.Certificate
    $fixture.Version = $remote.Version
    $fixture.Code = $remote.Code
}
function Skip-FlamingoTestDelay {}

Set-Alias -Scope Local -Name gh -Value Invoke-FlamingoTestApi
Set-Alias -Scope Local -Name Invoke-WebRequest -Value Invoke-FlamingoTestDownload
Set-Alias -Scope Local -Name Start-Sleep -Value Skip-FlamingoTestDelay

function Confirm-FlamingoRetry([string]$Case, [string]$Reject = '') {
    $fixture.Certificate = $certificate
    $fixture.Version = '1.1.2'
    $fixture.Code = 4
    $fixture.Verified.Clear()
    $remote = @{
        Initial = $Case -in 'first','firstDifferent'
        Writes = 0; Version = '1.1.2'; Code = 4; Certificate = $certificate
        Apk = [Text.Encoding]::ASCII.GetBytes('APK original publicado')
        Release = @{ tag_name = 'v1.1.2'; draft = $false; prerelease = $false; body = '<!-- flamingo:version-code=4 -->'; assets = @() }
    }
    if ($Case -eq 'first') { $remote.Apk = [IO.File]::ReadAllBytes($apk) }
    $checksum = Get-FlamingoFixtureDigest $remote.Apk
    if ($Case -eq 'sumMismatch') { $checksum = '0' * 64 }
    $remote.Sums = [Text.Encoding]::ASCII.GetBytes("$checksum  Flamingo.apk" + [Environment]::NewLine)
    $files = @{ 'Flamingo.apk' = $remote.Apk; 'SHA256SUMS.txt' = $remote.Sums }
    foreach ($name in 'Flamingo.apk','SHA256SUMS.txt') {
        $remote.Release.assets += @{
            name = $name; state = 'uploaded'; size = $files[$name].Length
            digest = 'sha256:' + (Get-FlamingoFixtureDigest $files[$name])
            browser_download_url = "$baseUrl/download/v1.1.2/$name"
        }
    }
    switch ($Case) {
        'wrongApk' { $remote.Apk[0] = 0 }
        'wrongSums' { $remote.Sums[0] = 0 }
        'missingDigest' { $remote.Release.assets[0].digest = $null }
        'wrongUrl' { $remote.Release.assets[1].browser_download_url = 'https://example.invalid/SHA256SUMS.txt' }
        'ambiguous' { $remote.Release.assets += $remote.Release.assets[0] }
        'wrongSigner' { $remote.Certificate = '0' * 64 }
        'wrongVersion' { $remote.Version = '1.1.1' }
        'wrongCode' { $remote.Code = 3 }
    }
    try {
        & $publish -Directory $folder -Version '1.1.2' -Code 4 -Publish | Out-Null
    } catch {
        if ($Reject -and $_.Exception.Message -match $Reject) { return }
        throw
    } finally {
        $expectedWrites = if ($remote.Initial) { 2 } else { 0 }
        if ($remote.Writes -ne $expectedWrites) { throw "Tentativa de alteração inesperada em $Case." }
    }
    if ($Reject) { throw "Reexecução aceita indevidamente em $Case." }
    if ($fixture.Verified.Count -ne 2 -or $fixture.Verified[0] -eq $fixture.Verified[1]) {
        throw 'O APK público não foi verificado separadamente da nova compilação.'
    }
}

try {
    foreach ($key in $environment.Keys) {
        $previousEnv[$key] = [Environment]::GetEnvironmentVariable($key)
        [Environment]::SetEnvironmentVariable($key, $environment[$key])
    }
    Confirm-FlamingoRetry 'first'
    Confirm-FlamingoRetry 'firstDifferent' 'primeira compilação'
    Confirm-FlamingoRetry 'differentRebuild'
    Confirm-FlamingoRetry 'wrongApk' 'download'
    Confirm-FlamingoRetry 'wrongSums' 'download'
    Confirm-FlamingoRetry 'sumMismatch' 'SHA256SUMS'
    Confirm-FlamingoRetry 'missingDigest' 'metadados'
    Confirm-FlamingoRetry 'wrongUrl' 'metadados'
    Confirm-FlamingoRetry 'ambiguous' 'metadados'
    Confirm-FlamingoRetry 'wrongSigner' 'certificado'
    Confirm-FlamingoRetry 'wrongVersion' 'versão divergente'
    Confirm-FlamingoRetry 'wrongCode' 'código de versão divergente'
    Write-Output 'OK • Reexecução sem escrita, arquivos publicados, certificado e versão conferidos.'
} finally {
    foreach ($key in $previousEnv.Keys) { [Environment]::SetEnvironmentVariable($key, $previousEnv[$key]) }
    Remove-FlamingoTestFiles
}
