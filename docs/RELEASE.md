# Distribuição e assinatura

O GitHub Actions gera um APK de desenvolvimento e verifica se a variante de produção compila com R8. A assinatura é feita localmente. A chave privada e a senha ficam fora da árvore do repositório e do CI.

## Preparar uma versão

1. Atualize `versionCode` e `versionName` em [app/build.gradle.kts](../app/build.gradle.kts). Aumente o código a cada distribuição. Atualize links, QR code, instalador e notas.
2. Confira o diff, as dependências e os testes antes de integrar o PR. Verifique o CI do commit de `main` escolhido. Use um checkout limpo e mantenha a mesma chave ao atualizar o app.
3. Com JDK 21, Android SDK 37.1 e Build Tools 36.0.0, execute os comandos abaixo. No Windows, troque `./gradlew` por `.\gradlew.bat`. Os scripts usam PowerShell 7.

```powershell
git status --short --branch
git rev-parse HEAD
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
./scripts/Test-FlamingoApk.ps1 -Apk app/build/outputs/apk/release/app-release-unsigned.apk -Unsigned
```

Execute `./gradlew :app:connectedDebugAndroidTest` em um emulador de teste. Confira o relatório em `app/build/reports/androidTests/`. Para desenvolvimento, a variante debug recebe o sufixo `.debug` e usa armazenamento separado.

## Assinar e comparar

O mantenedor usa uma chave PKCS12 com alias `flamingo`. O padrão local é uma pasta `.android/flamingo-signing` no diretório pessoal, contendo `flamingo.p12`. No Windows, o arquivo opcional `password.dpapi` contém a senha protegida pela conta local. Sem esse arquivo, o script solicita a senha de forma interativa.

```powershell
./scripts/New-FlamingoRelease.ps1
./scripts/Test-FlamingoApk.ps1 -Apk dist/1.0.0/Flamingo-1.0.0.apk -Certificate bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88
```

O script assina uma cópia temporária, verifica o certificado, o identificador, o nível de API, o alinhamento e as permissões do resultado. O APK e `SHA256SUMS.txt` ficam em `dist/<versão>/`. Um arquivo de mesmo nome com conteúdo diferente interrompe a operação para evitar substituição acidental.

Para uma compilação própria, informe `-KeyStore`, `-KeyAlias` e `-Certificate` com o arquivo, o alias e a impressão digital SHA-256 do seu certificado. Em um fork para distribuição independente, defina seu próprio `applicationId` no Gradle e atualize o valor de `$app` em `Test-FlamingoApk.ps1`. Ajuste também o certificado, a versão e o endereço da release em `Install-Flamingo.ps1`. O instalador original confere a identidade, a versão e o certificado do Flamingo.

### Continuidade da chave

Preserve uma cópia protegida da chave e uma forma segura de recuperar a senha. O arquivo DPAPI depende do perfil do Windows e, sozinho, não serve para recuperação em outro computador. Para migrar, exporte uma cópia PKCS12 protegida por uma senha de recuperação em um local privado e guarde a senha separadamente. Confira a impressão digital do certificado antes de usar a cópia. Nunca inclua material privado nos artefatos de CI ou em anexos do GitHub.

## Publicar

- Instale a versão assinada no emulador. Valide a primeira pesagem, reabertura, importação, lembretes e atualização preservando o diário. Use dados sintéticos.
- Guarde o mapeamento do R8 da versão em local privado para interpretar eventuais falhas. Ele está em `app/build/outputs/mapping/release/mapping.txt`.
- Crie uma tag `v<versão>` no commit verificado de `main`. Anexe à release somente o APK assinado, o checksum e os materiais públicos revisados.
- Baixe o arquivo publicado, compare o SHA-256 e confira outra vez o certificado com `Test-FlamingoApk.ps1`. Registre a versão, o commit e as evidências na issue da entrega.
- Se for necessária uma correção, gere outro código de versão e outra tag. Para investigar falhas, preserve o histórico e as cópias antes de qualquer reinstalação.
