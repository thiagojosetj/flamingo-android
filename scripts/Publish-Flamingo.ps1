#requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Directory,
    [Parameter(Mandatory)][ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')][string] $Version,
    [Parameter(Mandatory)][ValidateRange(1, 2100000000)][int] $Code,
    [switch] $Publish
)
$ErrorActionPreference = 'Stop'
$apk = Join-Path $Directory 'Flamingo.apk'
$sums = Join-Path $Directory 'SHA256SUMS.txt'
$notes = Join-Path $Directory 'RELEASE.md'
$repo = 'thiagojosetj/flamingo-android'
$certificate = 'bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88'
if ($Publish -and ($env:GITHUB_ACTIONS -cne 'true' -or $env:GITHUB_REPOSITORY -cne $repo -or
    $env:GITHUB_REF -cne 'refs/heads/main' -or $env:GITHUB_EVENT_NAME -cnotin 'push','workflow_dispatch' -or
    $env:GITHUB_SHA -cnotmatch '^[0-9a-f]{40}$')) {
    throw 'Apenas a CI da main pode publicar nesta origem.'
}
$PSNativeCommandUseErrorActionPreference = $true
& "$PSScriptRoot/Test-FlamingoApk.ps1" -Apk $apk -Certificate $certificate -ExpectedVersion $Version -ExpectedCode $Code
$hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  Flamingo.apk" | Set-Content -LiteralPath $sums -Encoding ascii

$tag = "v$Version"
$repoUrl = "https://github.com/$repo"
$download = "$repoUrl/releases/download/$tag"
$info = @"
[**Baixar o Flamingo $Version para Android**]($download/Flamingo.apk) · [Guia de instalação]($repoUrl/blob/$tag/docs/INSTALACAO.md)

Abra o APK e escolha **Atualizar** para manter o diário existente. Para receber as próximas versões, veja [como ativar as atualizações no Flamingo]($repoUrl/blob/$tag/docs/ATUALIZACOES.md).

[Samsung Health e composição]($repoUrl/blob/$tag/docs/SAMSUNG.md) · [Privacidade]($repoUrl/blob/$tag/docs/PRIVACIDADE.md) · [Código desta versão]($repoUrl/tree/$tag)

O APK público usa o Health Connect. A leitura direta pelo SDK de parceria da Samsung fica fora deste pacote.

**SHA-256 do APK**

    $hash

[Arquivo de verificação]($download/SHA256SUMS.txt)

<!-- flamingo:version-code=$Code -->
"@
$info | Set-Content -LiteralPath $notes -Encoding utf8NoBOM
if (-not $Publish) { return }

$previous = gh api "repos/$repo/releases/latest" | ConvertFrom-Json
$matching = @(gh api "repos/$repo/git/matching-refs/tags/$tag" --jq '.[].ref')
$tagCommit = if ("refs/tags/$tag" -cin $matching) { gh api "repos/$repo/commits/$tag" --jq .sha } else { '' }
$head = gh api "repos/$repo/commits/main" --jq .sha
$ready = & "$PSScriptRoot/Get-FlamingoPublication.ps1" -Version $Version -Code $Code -Previous $previous -Revision $env:GITHUB_SHA -Head $head -TagCommit $tagCommit
if ($env:GITHUB_SHA -cne $head) {
    Write-Output 'A main já avançou. A execução mais recente cuidará da publicação.'
    return
}
if ($ready) {
    # Reserve a ref de forma atômica. Uma repetição só pode usar a mesma revisão.
    if (-not $tagCommit) {
        gh api --method POST "repos/$repo/git/refs" -f "ref=refs/tags/$tag" -f "sha=$env:GITHUB_SHA" --silent
    }
    if ((gh api "repos/$repo/commits/$tag" --jq .sha) -cne $env:GITHUB_SHA) { throw 'A tag não aponta para o APK verificado.' }
    $compare = "$repoUrl/compare/$($previous.tag_name)...$tag"
    "[$($previous.tag_name) → $tag]($compare) · [Testes e assinatura]($repoUrl/actions/runs/$env:GITHUB_RUN_ID)" |
        Add-Content -LiteralPath $notes -Encoding utf8NoBOM
    gh release create $tag $apk $sums --repo $repo --verify-tag --title "Flamingo $Version" --notes-file $notes --latest
}
if ((gh api "repos/$repo/commits/$tag" --jq .sha) -cne $env:GITHUB_SHA) {
    throw 'A tag publicada aponta para outra revisão.'
}

# Na repetição, a referência é a release original. Uma nova compilação pode ter bytes diferentes.
$published = if ($ready) { gh api "repos/$repo/releases/tags/$tag" | ConvertFrom-Json } else { $previous }
if ($published.tag_name -cne $tag -or $published.draft -or $published.prerelease -or
    @($published.assets | Where-Object { $_.name -like '*.apk' }).Count -ne 1) {
    throw 'Metadados da publicação incompatíveis com a versão estável.'
}
function Get-FlamingoPublishedAsset([string] $Name) {
    $assets = @($published.assets | Where-Object { $_.name -ceq $Name })
    if ($assets.Count -ne 1 -or $assets[0].state -cne 'uploaded' -or $assets[0].size -le 0 -or
        $assets[0].browser_download_url -cne "$download/$Name" -or
        $assets[0].digest -cnotmatch '\Asha256:[0-9a-f]{64}\z') {
        throw "Metadados incompletos ou inválidos para $Name."
    }
    return $assets[0]
}
$apkAsset = Get-FlamingoPublishedAsset 'Flamingo.apk'
$sumAsset = Get-FlamingoPublishedAsset 'SHA256SUMS.txt'
if ($ready -and $apkAsset.digest -cne "sha256:$hash") {
    throw 'O APK publicado diverge da primeira compilação assinada.'
}

# O APK vem do endereço do QR e a soma vem da tag. Os dois downloads são anônimos.
$public = Join-Path $Directory 'download-publico.apk'
$publicSums = Join-Path $Directory 'download-publico.txt'
$stable = "$repoUrl/releases/latest/download/Flamingo.apk"
$verified = $false
for ($attempt = 1; $attempt -le 6; $attempt++) {
    try {
        Invoke-WebRequest -Uri $stable -OutFile $public -TimeoutSec 40 -MaximumRedirection 5
        Invoke-WebRequest -Uri "$download/SHA256SUMS.txt" -OutFile $publicSums -TimeoutSec 10 -MaximumRedirection 5
        $publicHash = (Get-FileHash -LiteralPath $public -Algorithm SHA256).Hash.ToLowerInvariant()
        $sumsHash = (Get-FileHash -LiteralPath $publicSums -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($apkAsset.digest -ceq "sha256:$publicHash" -and $sumAsset.digest -ceq "sha256:$sumsHash" -and
            (Get-Item -LiteralPath $public).Length -eq $apkAsset.size -and
            (Get-Item -LiteralPath $publicSums).Length -eq $sumAsset.size) {
            $verified = $true
            break
        }
    } catch {
        Write-Output "Download ainda indisponível na tentativa $attempt."
    }
    if ($attempt -lt 6) { Start-Sleep -Seconds (3 * $attempt) }
}
if (-not $verified) { throw 'O download não corresponde aos arquivos publicados na versão estável.' }
if ($sumAsset.size -gt 256 -or (Get-Content -LiteralPath $publicSums -Raw) -cnotmatch "\A$publicHash  Flamingo\.apk(?:\r?\n)?\z") {
    throw 'SHA256SUMS.txt não confirma o APK público.'
}
& "$PSScriptRoot/Test-FlamingoApk.ps1" -Apk $public -Certificate $certificate -ExpectedVersion $Version -ExpectedCode $Code
"Versão [$tag]($repoUrl/releases/tag/$tag) conferida pelo link público." >> $env:GITHUB_STEP_SUMMARY
