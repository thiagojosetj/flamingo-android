#requires -Version 7.0
$ErrorActionPreference = 'Stop'
$policy = Join-Path $PSScriptRoot '../Get-FlamingoPublication.ps1'
$revision = 'a' * 40
$old = 'b' * 40
$first = @{ tag_name = 'v1.0.0'; target_commitish = 'main' }
$next = @{ tag_name = 'v1.1.0'; body = '<!-- flamingo:version-code=2 -->'; target_commitish = $revision }
$muchLater = @{ tag_name = 'v1.1.9'; body = '<!-- flamingo:version-code=11 -->'; target_commitish = $old }

function Confirm-FlamingoDecision($Previous, $Version, $Code, $Decision, $Head = $revision, $TagCommit = '') {
    try {
        $actual = & $policy -Previous $Previous -Version $Version -Code $Code -Head $Head -Revision $revision -TagCommit $TagCommit
    } catch {
        if ($Decision -eq 'reject' -and $_.Exception.Message.StartsWith('Distribuição recusada')) { return }
        throw
    }
    if ($Decision -eq 'reject' -or $actual -isnot [bool] -or $actual -ne ($Decision -eq 'release')) {
        throw "Decisão incorreta para $Version ($Code). Esperado $Decision, retorno $actual."
    }
}
Confirm-FlamingoDecision $first '1.1.0' 2 'release'
Confirm-FlamingoDecision $first '1.1.0' 2 'skip' $old
Confirm-FlamingoDecision $next '1.1.0' 2 'skip' -TagCommit $revision
Confirm-FlamingoDecision $next '1.1.0' 2 'reject' -TagCommit $old
Confirm-FlamingoDecision $next '1.1.0' 2 'reject'
Confirm-FlamingoDecision $first '1.1.0' 2 'reject' -TagCommit $old
Confirm-FlamingoDecision $first '1.1.0' 2 'release' -TagCommit $revision
Confirm-FlamingoDecision $next '1.1.1' 3 'release'
Confirm-FlamingoDecision $muchLater '1.1.10' 12 'release'
Confirm-FlamingoDecision $muchLater '1.1.10' 10 'reject'
Confirm-FlamingoDecision $muchLater '1.1.9' 11 'reject'
Confirm-FlamingoDecision $muchLater '1.1.8' 12 'reject'
Confirm-FlamingoDecision $first '1.1.0' 1 'reject'
Confirm-FlamingoDecision $first '1.1.0-qa' 2 'reject'
Confirm-FlamingoDecision $next '1.1.0' 3 'reject'
Confirm-FlamingoDecision @{ tag_name = 'v1.1.2' } '1.1.3' 5 'reject'
Confirm-FlamingoDecision @{ tag_name = 'develop' } '1.1.3' 5 'reject'
Write-Output 'OK • Só a revisão atual e uma versão crescente podem gerar uma nova publicação.'
