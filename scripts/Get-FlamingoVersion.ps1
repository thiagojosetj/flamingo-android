#requires -Version 7.0
[CmdletBinding()]
param([string] $Repository = (Split-Path -Parent $PSScriptRoot))

$ErrorActionPreference = 'Stop'
$file = 'gradle/flamingo-version.properties'
if ((git -C $Repository rev-parse --is-shallow-repository) -ne 'false') {
    throw 'A distribuição precisa de um checkout com histórico completo.'
}
# Os commits internos de um PR não contam como versões da main. Uma nova
# série começa no merge que altera o arquivo com os dois valores de base.
$base = git -C $Repository log -1 --first-parent --format=%H HEAD -- $file
if ($LASTEXITCODE -ne 0 -or $base -notmatch '^[0-9a-f]{40,64}$') {
    throw 'Não foi possível determinar o início da série.'
}
$distance = git -C $Repository rev-list --first-parent --count "$base..HEAD"
if ($LASTEXITCODE -ne 0 -or $distance -notmatch '^[0-9]{1,9}$') { throw 'Contagem de versões inválida.' }
$values = Get-Content -LiteralPath (Join-Path $Repository $file) -Raw | ConvertFrom-StringData
if ($values.versionName -cnotmatch '^(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})$') {
    throw 'O versionName precisa seguir o formato X.Y.Z sem prefixos ou sufixos.'
}
$offset = [int] $distance
$name = "$($Matches[1]).$($Matches[2]).$([int]$Matches[3] + $offset)"
if ($values.versionCode -cnotmatch '^[1-9][0-9]{0,9}$' -or ([long]$values.versionCode + $offset) -gt 2100000000) {
    throw 'O versionCode calculado está fora do intervalo de distribuição do Android.'
}
[pscustomobject]@{ Name = $name; Code = [int]$values.versionCode + $offset; Offset = $offset }
