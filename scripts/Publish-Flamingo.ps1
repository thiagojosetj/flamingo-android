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

Abra o APK e escolha **Atualizar** para manter o diário existente. Para ser avisado de novas versões, abra **Ajustes → Atualizações** no Flamingo.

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

# Valida o endereço fixo do QR code sem enviar o token para o download.
$public = Join-Path $Directory 'download-publico.apk'
$stable = "$repoUrl/releases/latest/download/Flamingo.apk"
for ($attempt = 1; $attempt -le 6; $attempt++) {
    try {
        Invoke-WebRequest -Uri $stable -OutFile $public -TimeoutSec 60 -MaximumRedirection 5
        if ((Get-FileHash -LiteralPath $public -Algorithm SHA256).Hash -eq $hash) {
            "Versão [$tag]($repoUrl/releases/tag/$tag) conferida pelo link público." >> $env:GITHUB_STEP_SUMMARY
            return
        }
    } catch {
        Write-Output "Download ainda indisponível na tentativa $attempt."
    }
    if ($attempt -lt 6) { Start-Sleep -Seconds (3 * $attempt) }
}
throw 'O download da versão estável não corresponde ao APK assinado.'
