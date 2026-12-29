#requires -Version 7.4
# Histórico descartável. Nenhuma alteração no checkout que executa o teste.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$script = Join-Path $PSScriptRoot '../Get-FlamingoVersion.ps1'
$folder = Join-Path ([IO.Path]::GetTempPath()) "flamingo-version-$([guid]::NewGuid().ToString('N'))"
$shallow = Join-Path $folder 'shallow'
$repo = Join-Path $folder 'teste'
$versionFile = Join-Path $repo 'gradle/flamingo-version.properties'

function Confirm-FlamingoVersion([string] $Name, [int] $Code, [int] $Offset) {
    $actual = & $script -Repository $repo
    if ($actual.Name -ne $Name -or $actual.Code -ne $Code -or $actual.Offset -ne $Offset) {
        throw "Esperada $Name ($Code, +$Offset), calculada $($actual.Name) ($($actual.Code), +$($actual.Offset))."
    }
}
function Confirm-FlamingoRefusal([string] $Directory, [string] $Reason) {
    try {
        & $script -Repository $Directory | Out-Null
    } catch {
        if ($_.Exception.Message -match $Reason) { return }
        throw
    }
    throw "Deveria ter recusado a entrada por $Reason."
}
function Save-FlamingoTestCommit([string] $Title) {
    git -C $repo add --all
    git -C $repo -c commit.gpgsign=false commit --quiet --allow-empty -m $Title
}

try {
    git init --quiet --initial-branch=main $repo
    git -C $repo config user.name 'Teste de versão'
    git -C $repo config user.email 'test@example.invalid'
    git -C $repo config core.autocrlf false
    git -C $repo config commit.gpgsign false
    New-Item -ItemType Directory (Split-Path -Parent $versionFile) | Out-Null
    Save-FlamingoTestCommit 'Aplicativo inicial'
    git -C $repo switch -q -c primeira
    @('versionName=1.1.0', 'versionCode=2') | Set-Content $versionFile -Encoding ascii
    Save-FlamingoTestCommit 'Inicia a série 1.1'
    Save-FlamingoTestCommit 'Acrescenta testes'
    git -C $repo switch -q main
    git -C $repo merge --no-ff -q primeira -m 'Integra a entrega'
    Confirm-FlamingoVersion '1.1.0' 2 0
    git -C $repo switch -q -c segunda
    Save-FlamingoTestCommit 'Nova função'
    Save-FlamingoTestCommit 'Revisão'
    git -C $repo switch -q main
    git -C $repo merge --no-ff -q segunda -m 'Integra a segunda entrega'
    Confirm-FlamingoVersion '1.1.1' 3 1
    Save-FlamingoTestCommit 'Correção direta'
    Confirm-FlamingoVersion '1.1.2' 4 2
    Confirm-FlamingoVersion '1.1.2' 4 2
    git clone -q --no-local --depth=1 $repo $shallow
    Confirm-FlamingoRefusal $shallow 'histórico completo'
    @('versionName=1.2.8', 'versionCode=5') | Set-Content $versionFile -Encoding ascii
    Save-FlamingoTestCommit 'Inicia a série 1.2'
    Confirm-FlamingoVersion '1.2.8' 5 0
    Save-FlamingoTestCommit 'Outra entrega'
    Confirm-FlamingoVersion '1.2.9' 6 1
    foreach ($bad in @('1.2.x', '01.2.0', '1.2.0-pre', '1.2.0/arquivo', '1.2.0+meta')) {
        @("versionName=$bad", 'versionCode=60') | Set-Content $versionFile -Encoding ascii
        Save-FlamingoTestCommit 'Nome inválido'
        Confirm-FlamingoRefusal $repo 'versionName'
    }
    foreach ($code in @('2100000001', '0', '-7', '02', '9999999999999')) {
        @('versionName=3.0.0', "versionCode=$code") | Set-Content $versionFile -Encoding ascii
        Save-FlamingoTestCommit 'Código inválido'
        Confirm-FlamingoRefusal $repo 'versionCode'
    }
    Write-Output 'OK • Contagem linear, merges, repetição, nova série, entrada inválida e clone raso.'
} finally {
    $scratch = [IO.Path]::GetFullPath($folder)
    if ((Split-Path -Parent $scratch) -eq [IO.Path]::TrimEndingDirectorySeparator([IO.Path]::GetTempPath()) -and
        (Split-Path -Leaf $scratch) -match '^flamingo-version-[a-f0-9]{32}$' -and (Test-Path -LiteralPath $scratch)) {
        Remove-Item -LiteralPath $scratch -Recurse -Force
    }
}
