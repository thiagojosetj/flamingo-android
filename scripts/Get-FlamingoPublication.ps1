#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Head,
    [Parameter(Mandatory)][string] $Revision,
    [Parameter(Mandatory)][string] $Version,
    [Parameter(Mandatory)][int] $Code,
    [Parameter(Mandatory)][object] $Previous,
    [string] $TagCommit
)
$ErrorActionPreference = 'Stop'
if ($Head -cnotmatch '^[0-9a-f]{40}$' -or $Revision -cnotmatch '^[0-9a-f]{40}$') {
    throw 'Distribuição recusada por revisão inválida.'
}
if ($Head -cne $Revision) { return $false }

$format = '(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})'
if ($Version -cnotmatch "^$format$" -or $Previous.tag_name -cnotmatch "^v$format$" -or
    $Code -lt 1 -or $Code -gt 2100000000) {
    throw 'Distribuição recusada por versão inválida.'
}
# A primeira publicação é anterior ao marcador de versão usado pela CI.
if ($Previous.tag_name -ceq 'v1.0.0') {
    $lastCode = 1
} elseif ($Previous.body -cmatch '<!-- flamingo:version-code=([1-9][0-9]{0,9}) -->') {
    $lastCode = [long] $Matches[1]
} else {
    throw 'Distribuição recusada. O código da versão publicada não foi encontrado.'
}
if ($TagCommit -and $TagCommit -cne $Revision) {
    throw 'Distribuição recusada. A tag já aponta para outra revisão.'
}
if ($Previous.tag_name -ceq "v$Version" -and $TagCommit -ceq $Revision -and $lastCode -eq $Code) {
    return $false
}
if ([version] $Version -le [version] $Previous.tag_name.Substring(1) -or $Code -le $lastCode) {
    throw 'Distribuição recusada. O nome e o código precisam superar os da versão publicada.'
}
return $true
