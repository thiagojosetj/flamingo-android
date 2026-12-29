#requires -Version 7.0
[CmdletBinding()]
param(
    [switch] $Build,
    [string] $AndroidHome = $env:ANDROID_HOME,
    [string] $KeyStore = (Join-Path $HOME '.android/flamingo-signing/flamingo.p12'),
    [string] $KeyAlias = 'flamingo',
    [SecureString] $Password,
    [ValidatePattern('^[\da-fA-F]{64}$')][string] $Certificate = 'bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$verify = Join-Path $PSScriptRoot 'Test-FlamingoApk.ps1'
if (-not $AndroidHome -and $IsWindows) { $AndroidHome = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
if (-not $AndroidHome) { throw 'Informe -AndroidHome ou a variável ANDROID_HOME.' }
$tools = Join-Path $AndroidHome 'build-tools/36.0.0'
$signer = if ($IsWindows) { "$tools/apksigner.bat" } else { "$tools/apksigner" }
$key = (Resolve-Path -LiteralPath $KeyStore).Path
$relative = [IO.Path]::GetRelativePath($root, $key)
if (-not [IO.Path]::IsPathRooted($relative) -and $relative -notmatch '^\.\.[\\/]') {
    throw 'Guarde a chave fora da árvore do repositório.'
}

$expected = & "$PSScriptRoot/Get-FlamingoVersion.ps1" -Repository $root
if ($Build) {
    $wrapper = Join-Path $root $(if ($IsWindows) { 'gradlew.bat' } else { 'gradlew' })
    & $wrapper --project-dir $root :app:assembleRelease "-PflamingoVersionName=$($expected.Name)" "-PflamingoVersionCode=$($expected.Code)"
    if ($LASTEXITCODE -ne 0) { throw 'Falha na compilação pública.' }
}
$release = Join-Path $root 'app/build/outputs/apk/release'
$metadata = Join-Path $release 'output-metadata.json'
if (-not (Test-Path -LiteralPath $metadata -PathType Leaf)) { throw 'Execute New-FlamingoRelease.ps1 -Build.' }
$info = Get-Content -LiteralPath $metadata -Raw | ConvertFrom-Json
$element = $info.elements[0]
if ($info.variantName -ne 'release' -or $element.outputFile -ne 'app-release-unsigned.apk' -or
    $element.versionName -cne $expected.Name -or $element.versionCode -ne $expected.Code) {
    throw 'APK desatualizado. Execute New-FlamingoRelease.ps1 -Build para a versão desta revisão.'
}
$unsigned = Join-Path $release $element.outputFile
$version = @{ ExpectedVersion = $element.versionName; ExpectedCode = $element.versionCode }
& $verify -Apk $unsigned -AndroidHome $AndroidHome @version -Unsigned

$output = Join-Path $root "dist/$($element.versionName)"
New-Item -ItemType Directory -Path $output -Force | Out-Null
$filename = 'Flamingo.apk'
$apk = Join-Path $output $filename
$temporary = Join-Path $output "intermediario-$([Guid]::NewGuid()).apk"
$file = Join-Path (Split-Path -Parent $key) 'password.dpapi'
if (-not $Password) {
    $Password = if ($IsWindows -and (Test-Path -LiteralPath $file -PathType Leaf)) {
        Get-Content -LiteralPath $file -Raw | ConvertTo-SecureString
    } else {
        Read-Host 'Senha da chave de assinatura' -AsSecureString
    }
}
try {
    try {
        $env:FLAMINGO_APKSIGNER_PASSWORD = [Net.NetworkCredential]::new('', $Password).Password
        & $signer sign --ks $key --ks-key-alias $KeyAlias --ks-pass env:FLAMINGO_APKSIGNER_PASSWORD --v4-signing-enabled false --out $temporary $unsigned
        if ($LASTEXITCODE -ne 0) { throw 'O apksigner não conseguiu assinar o APK.' }
    } finally {
        $env:FLAMINGO_APKSIGNER_PASSWORD = $null
    }
    & $verify -Apk $temporary -AndroidHome $AndroidHome @version -Certificate $Certificate
    $hash = (Get-FileHash -LiteralPath $temporary -Algorithm SHA256).Hash.ToLowerInvariant()
    if ((Test-Path -LiteralPath $apk) -and (Get-FileHash -LiteralPath $apk).Hash -ne $hash) {
        throw 'Já existe outro APK com a mesma versão. Preserve-o e confira a versão antes de continuar.'
    }
    if (-not (Test-Path -LiteralPath $apk)) { Move-Item -LiteralPath $temporary -Destination $apk }
    "$hash  $filename" | Set-Content -LiteralPath "$output/SHA256SUMS.txt" -Encoding ascii
    Write-Output "APK conferido em $apk"
} finally {
    if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary }
}
