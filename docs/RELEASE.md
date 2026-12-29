# Distribuição e assinatura

O [workflow Android](../.github/workflows/android.yml) recebe PRs e pushes na `main`. O endereço estável [Flamingo.apk](https://github.com/thiagojosetj/flamingo-android/releases/latest/download/Flamingo.apk) aponta para a última versão publicada. Ele é o destino do QR code. O computador do desenvolvedor pode permanecer desligado.

## O que acontece a cada mudança

1. A CI executa os testes JVM, o Android Lint e a compilação debug. A compilação de produção usa R8. Os scripts conferem versão, código, identidade, permissões e alinhamento de 16 KiB. Em paralelo, outro ambiente executa os testes instrumentados em um emulador Android 15.
2. Um PR termina nessas etapas. A equipe revisa as mudanças e os resultados antes de integrar. Uma revisão em `main` só segue para assinatura depois de passar nas duas etapas.
3. O job de assinatura recebe o APK sem assinatura pelo identificador do artefato e compara seu SHA-256 com o da compilação verificada. Sem checkout do repositório e sem executar Gradle, o job assina o arquivo e valida a impressão digital do certificado.
4. Um job separado recebe somente o APK assinado. Executa os testes de publicação sem o token de escrita e confere a versão anterior, o código crescente, a tag e a revisão da `main`. Publica `Flamingo.apk` e `SHA256SUMS.txt` na release `vX.Y.Z`. Em seguida, confere os arquivos públicos, o certificado e o endereço permanente.

Os jobs de distribuição não são executados em PRs ou forks. Se houver vários pushes seguidos, revisões ultrapassadas podem sair da fila de publicação. Confira o [histórico do workflow](https://github.com/thiagojosetj/flamingo-android/actions/workflows/android.yml?query=branch%3Amain) e a [última release](https://github.com/thiagojosetj/flamingo-android/releases/latest). A instalação no aparelho tem seu [próprio agendamento](ATUALIZACOES.md).

## Versão e recuperação

[flamingo-version.properties](../gradle/flamingo-version.properties) define o início da série. [Get-FlamingoVersion.ps1](../scripts/Get-FlamingoVersion.ps1) soma o número de commits da linha principal desde a revisão que alterou a base. A contagem usa o primeiro pai dos merges, assim os commits internos de um PR não multiplicam versões. O merge que inicia a série 1.1 recebe `1.1.0` e código `2`. O próximo commit de `main` recebe `1.1.1` e código `3`.

Para uma nova série, altere os dois valores por PR. Use uma versão e um código superiores aos da última publicação. Um checkout raso não serve para o cálculo. O Gradle sozinho usa os valores de base. Para reproduzir uma distribuição use o script de compilação abaixo em um checkout completo da tag.

Se a CI falhar por uma indisponibilidade temporária, repita os jobs que falharam para a revisão atual. Também é possível iniciar o workflow manualmente na `main`. A mesma revisão conserva nome e código. Se a release já existir, os scripts verificam os bytes originalmente publicados e recusam uma tag de outra revisão. Não substitua um APK já distribuído. Para corrigir código, integre outro PR.

## Chave de distribuição

O ambiente `flamingo-release` permite somente a branch `main`. O job de assinatura usa os segredos de ambiente `FLAMINGO_KEYSTORE_BASE64` e `FLAMINGO_KEYSTORE_PASSWORD` apenas no passo protegido. O PKCS12 temporário tem acesso restrito e é removido ao fim do passo. O job de publicação tem permissão de escrita no repositório e não usa a chave privada.

Qualquer alteração da `main` que mude o job protegido pode afetar o acesso à chave. Revise o workflow e os scripts com atenção. Não inclua material privado no Git, nos logs, nas issues, nos artefatos ou em anexos. A impressão pública do certificado está no [guia de instalação](INSTALACAO.md).

Mantenha uma cópia protegida da chave e uma forma separada de recuperar a senha. A cópia local protegida pelo DPAPI depende do perfil do Windows. O GitHub não permite recuperar o conteúdo dos Secrets pela interface. Trocar a identidade de assinatura impede atualizar uma instalação existente pela via habitual.

## Verificação local

Use PowerShell 7.4 ou posterior, JDK 21, plataforma Android 37.1 e Build Tools 36.0.0. No Windows, use `.\gradlew.bat` no lugar de `./gradlew`. O teste conectado requer um emulador reservado para testes.

```powershell
git status --short --branch
./scripts/tests/Version.Tests.ps1
./scripts/tests/Publication.Tests.ps1
./scripts/tests/Install.Tests.ps1
./scripts/tests/Republish.Tests.ps1
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest
```

Quem já possui a chave local da distribuição pode validar um APK sem publicar. O script exige um keystore fora do repositório. A variante pública usa o Health Connect. Não inclua o AAR privado do Samsung Health Data SDK na distribuição.

```powershell
$v = ./scripts/Get-FlamingoVersion.ps1
./scripts/New-FlamingoRelease.ps1 -Build
$apk = "dist/$($v.Name)/Flamingo.apk"
./scripts/Test-FlamingoApk.ps1 -Apk $apk -ExpectedVersion $v.Name -ExpectedCode $v.Code -Certificate bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88
./scripts/tests/Publish.Tests.ps1 -Apk $apk -Version $v.Name -Code $v.Code
```

A variante debug usa outro identificador e pode coexistir com o aplicativo oficial. Em um fork independente, use identificador, chave, destino de atualização, configuração de publicação e verificações de identidade próprios. Nunca compartilhe uma chave de distribuição com um fork.
