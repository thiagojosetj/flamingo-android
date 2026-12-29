# Instalar o Flamingo no Galaxy S24+

O pacote Android é `br.com.thiagojose.flamingo`. O QR code abaixo aponta para a última versão assinada publicada no GitHub. O app funciona a partir do Android 9. O Health Connect depende da disponibilidade no aparelho.

[**Baixar Flamingo para Android**](https://github.com/thiagojosetj/flamingo-android/releases/latest/download/Flamingo.apk) · [Notas e arquivo de verificação](https://github.com/thiagojosetj/flamingo-android/releases/latest)

## Pelo celular

1. Abra a release acima no S24+ ou leia o QR code com a câmera para baixar o mesmo APK.
2. Confira se a origem é `github.com/thiagojosetj/flamingo-android`. Em **Meus Arquivos → Downloads**, toque em **Flamingo.apk**.
3. Siga as confirmações do Android apenas se reconhecer o arquivo. O [Google Play Protect](https://support.google.com/googleplay/answer/2812853?hl=pt-BR) pode oferecer o envio do APK público ao Google para análise. Mantenha a proteção ligada e confira o resultado. Se conceder permissão de instalação à fonte, pode revogá-la após a instalação.
4. Abra **Flamingo**. Informe a altura em centímetros, toque em **Registrar meu peso** e salve a pesagem em kg. A altura é opcional e pode ser alterada em **Ajustes → Altura e meta**.
5. No sino de **Hoje**, permita as notificações, escolha os horários de pesagem e refeições e toque em **Testar notificação**. Para trazer as medições do relógio, siga o [passo a passo do Samsung Health](SAMSUNG.md#configurar-no-galaxy-s24).

<p align="center"><img src="imagens/qr-flamingo.png" width="190" alt="QR code para o APK atual do Flamingo"></p>

## Receber as próximas versões

Em **Ajustes → Atualizações**, toque em **Atualizar automaticamente → Ativar → Abrir configurações**. Se o Android permitir, autorize o **Flamingo** para instalar suas próximas versões. Volte ao app para conferir o estado. A primeira autorização do navegador para abrir o APK é independente dessa permissão.

O app tenta atualizar quando o aparelho está ocioso em uma rede não tarifada. Para conferir na hora, use **Verificar agora → Baixar APK** e escolha **Atualizar** quando o Android solicitar. **Mantenha o Flamingo instalado** para conservar o diário. Veja [opções e requisitos](ATUALIZACOES.md).

### Se o aparelho bloquear a instalação

O Flamingo é uma distribuição independente, sem publicação nas lojas ou registro de desenvolvedor verificado nesta entrega. No Brasil, [aparelhos Android certificados](https://developer.android.com/developer-verification/guides/faq?hl=pt-BR) podem exigir uma verificação adicional para instalar ou atualizar apps sem registro. Se aparecer um aviso de **desenvolvedor não verificado**, consulte os riscos na [ajuda do Android](https://support.google.com/android/answer/17588095?hl=pt-BR). O procedimento avançado inclui uma espera de segurança de 24 horas. O [Bloqueador automático da One UI](https://www.samsung.com/br/support/mobile-devices/proteja-seu-dispositivo-galaxy-com-a-nova-funcao-auto-blocker/) também pode impedir a instalação por fontes externas ou o uso de comandos USB.

Se o próprio aparelho estiver autorizado para desenvolvimento, outra opção é a instalação por ADB descrita abaixo. Preserve as proteções do celular e as políticas do administrador do aparelho. O Flamingo dispensa root, APKs modificados e credenciais da Samsung.

## Pelo computador com Android SDK

No computador de desenvolvimento, use PowerShell 7, Java 21 e o Android SDK com Platform Tools e Build Tools 36.0.0. Se necessário, indique a pasta do SDK em `ANDROID_HOME`. Em aparelhos configurados para depuração USB, conecte apenas a um computador confiável e confira a autorização no telefone. Veja o [guia do Android para equipamentos físicos](https://developer.android.com/studio/run/device?hl=pt-br).

Na pasta do repositório, com o APK em Downloads, execute

```powershell
./scripts/Install-Flamingo.ps1 -Apk "$HOME/Downloads/Flamingo.apk"
```

O script verifica a versão, a assinatura, o certificado, as permissões e o alinhamento. Ele usa `adb install -r` para preservar os dados de uma instalação compatível. Se houver mais de um aparelho, consulte `adb devices` e informe `-Serial`. Com `-Apk`, o script dispensa Git e recusa voltar para um código de versão anterior. Sem esse parâmetro, ele procura `dist/<versão>/Flamingo.apk` para a revisão de um checkout completo. Desative a depuração USB ao terminar se não precisar mais dela.

## Conferir o arquivo

Compare o SHA-256 do download com o arquivo [SHA256SUMS.txt](https://github.com/thiagojosetj/flamingo-android/releases/latest/download/SHA256SUMS.txt) da versão. No PowerShell, use

```powershell
Get-FileHash -Algorithm SHA256 "$HOME/Downloads/Flamingo.apk"
```

A impressão digital SHA-256 do **certificado de assinatura**, que identifica o signatário entre atualizações, é

```text
bdf8d444dfb6d4a8a422010518d2678418c78b52c798d64ab3d2ea32d7bdfe88
```

A soma do APK muda a cada distribuição. Para atualizar, guarde uma cópia em **Ajustes → Cópias e privacidade → Exportar medidas** e instale a nova versão sobre a antiga. Se a assinatura divergir, interrompa a instalação e confira a procedência. Desinstalar apaga o histórico local.

## Primeiros minutos de uso

- Para **se pesar**, toque em **+** ou no painel de peso. Para um dia anterior, use o calendário de **Evolução**. O app mantém um registro por data.
- Para **programar lembretes**, abra o sino, escolha os horários e ligue os avisos de pesagem, café da manhã, almoço e jantar que deseja receber. Autorize as notificações e toque em **Testar notificação**. O Android pode atrasar os avisos em repouso. Veja [como funcionam](LEMBRETES.md).
- Para **conectar o relógio**, em **Ajustes → Samsung Health**, toque em **Conectar ao Health Connect**. Depois de conceder as leituras desejadas, use **Sincronizar agora**. Ative **Sincronizar ao abrir** para ler as medidas compartilhadas automaticamente. Se faltar músculo ou água, use **Ler medidas de hoje** com uma [captura do Samsung Health](LEITURA.md). Confira [quais dados chegam do relógio](SAMSUNG.md).
- A **cópia em CSV** contém as medidas em texto simples. Guarde o arquivo em uma pasta privada. A [restauração](EXPORTACAO.md) preenche os campos ausentes após sua confirmação.
