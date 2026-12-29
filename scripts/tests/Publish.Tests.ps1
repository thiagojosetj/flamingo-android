#requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Apk,
    [Parameter(Mandatory)][string] $Version,
    [Parameter(Mandatory)][int] $Code
)
$ErrorActionPreference = 'Stop'
function Stop-FlamingoPublishTestNetwork { throw 'O teste do candidato não pode acessar a rede.' }
Set-Alias -Scope Local -Name gh -Value Stop-FlamingoPublishTestNetwork
Set-Alias -Scope Local -Name Invoke-WebRequest -Value Stop-FlamingoPublishTestNetwork
$folder = Join-Path ([IO.Path]::GetTempPath()) "flamingo-preview-$([guid]::NewGuid().ToString('N'))"
$script = Join-Path $PSScriptRoot '../Publish-Flamingo.ps1'
New-Item -ItemType Directory $folder | Out-Null
try {
    Copy-Item -LiteralPath $Apk -Destination "$folder/Flamingo.apk"
    & $script -Directory $folder -Version $Version -Code $Code
    $actualHash = (Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash.ToLowerInvariant()
    $sums = Get-Content "$folder/SHA256SUMS.txt" -Raw
    $notes = Get-Content "$folder/RELEASE.md" -Raw
    if ($sums.Trim() -cne "$actualHash  Flamingo.apk") { throw 'Checksum divergente.' }
    if (-not $notes.Contains("<!-- flamingo:version-code=$Code -->") -or
        -not $notes.Contains("/releases/download/v$Version/Flamingo.apk") -or -not $notes.Contains($actualHash)) {
        throw 'As informações para a próxima atualização não conferem.'
    }
    $originalRef = $env:GITHUB_REF
    try {
        $env:GITHUB_REF = 'refs/heads/externa'
        try {
            & $script -Directory $folder -Version $Version -Code $Code -Publish
            throw 'Publicação aceita fora da main.'
        } catch {
            if ($_.Exception.Message -notmatch 'Apenas a CI da main') { throw }
        }
    } finally { $env:GITHUB_REF = $originalRef }
    Write-Output 'OK • Checksum e notas conferidos. Publicação rejeitada fora da main.'
} finally {
    foreach ($name in 'Flamingo.apk','RELEASE.md','SHA256SUMS.txt') {
        $path = Join-Path $folder $name
        if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force }
    }
    [IO.Directory]::Delete($folder)
}
