#requires -Version 7.4
# Ambiente sintético de cada teste. Os caminhos do SDK não contêm executáveis reais.
$folder = Join-Path ([IO.Path]::GetTempPath()) "flamingo-test-$([guid]::NewGuid().ToString('N'))"
$android = Join-Path $folder 'sdk'
$tools = Join-Path $android 'build-tools/36.0.0'
$apk = Join-Path $folder 'Flamingo.apk'
$certificate = 'bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88'
$fixture = @{
    Certificate = $certificate
    Version = '1.1.2'
    Code = 4
    Package = 'br.com.thiagojose.flamingo'
    Verified = [Collections.Generic.List[string]]::new()
}
$LASTEXITCODE = 0
$manifestXml = [xml](Get-Content -LiteralPath "$PSScriptRoot/../../app/src/main/AndroidManifest.xml" -Raw)
$fixture.Permissions = @($manifestXml.manifest.'uses-permission' | ForEach-Object {
    $_.GetAttribute('name', 'http://schemas.android.com/apk/res/android')
}) + 'br.com.thiagojose.flamingo.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'

function Invoke-FlamingoTestAapt {
    if ($args[0] -ne 'dump') { throw 'Operação inesperada no aapt.' }
    if ($args[1] -eq 'badging') {
        "package: name='$($fixture.Package)' versionCode='$($fixture.Code)' versionName='$($fixture.Version)' compileSdkVersion='37'"
        "application-label:'Flamingo'"
        "sdkVersion:'28'"
        "targetSdkVersion:'37'"
    } elseif ($args[1] -eq 'permissions') {
        foreach ($permission in $fixture.Permissions) {
            "uses-permission: name='$permission'"
        }
    } else { throw 'Consulta inesperada ao aapt.' }
}
function Invoke-FlamingoTestZipalign {
    if ($args[0] -ne '-c') { throw 'Não se deve modificar o APK.' }
}
function Invoke-FlamingoTestSigner {
    if ($args[0] -ne 'verify') { throw 'O verificador não deve assinar o APK.' }
    $fixture.Verified.Add($args[-1])
    "Signer #1 certificate SHA-256 digest: $($fixture.Certificate)"
}
function Stop-FlamingoUnexpectedCommand {
    throw 'O teste local não pode acessar Git, GitHub ou a rede.'
}

$exe = if ($IsWindows) { '.exe' } else { '' }
$batch = if ($IsWindows) { '.bat' } else { '' }
Set-Alias -Scope Local -Name "$tools/aapt$exe" -Value Invoke-FlamingoTestAapt
Set-Alias -Scope Local -Name "$tools/zipalign$exe" -Value Invoke-FlamingoTestZipalign
Set-Alias -Scope Local -Name "$tools/apksigner$batch" -Value Invoke-FlamingoTestSigner
foreach ($command in 'git','gh','Invoke-WebRequest') {
    Set-Alias -Scope Local -Name $command -Value Stop-FlamingoUnexpectedCommand
}

New-Item -ItemType Directory -Path $folder | Out-Null
Set-Content -LiteralPath $apk -Value 'rebuild local' -Encoding ascii -NoNewline

function Remove-FlamingoTestFiles {
    foreach ($name in 'Flamingo.apk','RELEASE.md','SHA256SUMS.txt','download-publico.apk','download-publico.txt','summary.txt') {
        $path = Join-Path $folder $name
        if (Test-Path -LiteralPath $path -PathType Leaf) { Remove-Item -LiteralPath $path }
    }
    [IO.Directory]::Delete($folder)
}
