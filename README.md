<p align="center">
  <img src="docs/imagens/flamingo.svg" width="82" alt="">
</p>
<h1 align="center">Flamingo</h1>
<p align="center">
  Um diário de peso e composição corporal para Android.<br>
  Feito em Kotlin e Jetpack Compose. Funciona sem conta e sem conexão.
</p>
<p align="center">
  <a href="https://github.com/thiagojosetj/flamingo-android/actions/workflows/android.yml"><img alt="Resultado da integração contínua" src="https://github.com/thiagojosetj/flamingo-android/actions/workflows/android.yml/badge.svg?branch=main"></a>
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/latest"><img alt="Versão publicada" src="https://img.shields.io/github/v/release/thiagojosetj/flamingo-android?label=APK&amp;color=b21e50"></a>
</p>
<p align="center">
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/download/v1.0.0/Flamingo-1.0.0.apk"><strong>Baixar APK 1.0.0</strong></a>
  &nbsp; · &nbsp; <a href="docs/INSTALACAO.md">Instalar no Galaxy</a>
  &nbsp; · &nbsp; <a href="https://github.com/thiagojosetj/flamingo-android/releases/download/v1.0.0/Flamingo-1.0.0-demo.mp4">Demonstração em vídeo · 24 s</a>
</p>

<p align="center">
  <img src="docs/imagens/hoje.png" width="31%" alt="Painel de hoje com peso, variação, IMC e média semanal">
  <img src="docs/imagens/evolucao.png" width="31%" alt="Gráfico de 30 dias com uma medição selecionada e histórico de registros">
  <img src="docs/imagens/musculo.png" width="31%" alt="Tema escuro com composição corporal e evolução do músculo esquelético">
</p>

<p align="center"><sub>Capturas do app no Android 17 com dados fictícios. <a href="docs/TELAS.md">Ver todas as telas</a></sub></p>

## A rotina de uma pesagem

Na primeira abertura, informe sua altura se quiser acompanhar o IMC. Pela manhã, toque em **+**, digite o peso e confirme no teclado. O painel compara a medida com a anterior, mostra a média dos últimos sete dias e identifica a data usada na comparação.

- **Evolução** permite consultar 7, 30 ou 90 dias e todo o histórico. Toque ou arraste no gráfico para consultar uma data. Uma correção atualiza o registro daquele dia.
- **Corpo** separa gordura, músculo esquelético, água e massa magra. Cada campo informa de onde veio. Um peso digitado por você é preservado nas importações.
- **Lembretes** oferece horários independentes de pesagem, café da manhã, almoço e jantar. Ative os que desejar no sino do painel. Uma pesagem já registrada dispensa o aviso daquele dia.
- **Ajustes** reúne altura, meta pessoal, tema, sincronização, cópia em CSV, restauração com prévia e exclusão local.

### Galaxy Watch e Samsung Health

O caminho das medidas é **Galaxy Watch → Samsung Health → Health Connect → Flamingo**. O app solicita somente leitura e consulta os últimos 30 dias com o diário aberto. O compartilhamento de cada medida depende da Samsung e das permissões escolhidas.

| Medida | Como entra no diário |
| --- | --- |
| Peso e gordura corporal | Health Connect, CSV da Samsung ou digitação |
| Água corporal e massa magra | Health Connect quando disponíveis, CSV ou digitação |
| Músculo esquelético | Arquivo de peso da Samsung ou digitação |

Massa magra e músculo esquelético são campos distintos. As proporções de músculo, água e massa magra usam o peso da mesma data. Veja [como conectar o relógio e importar o arquivo](docs/SAMSUNG.md) e [como os cálculos funcionam](docs/METRICAS.md). Os indicadores são informativos e não substituem avaliação profissional.

## Instalação e privacidade

<p align="center">
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/download/v1.0.0/Flamingo-1.0.0.apk"><img src="docs/imagens/qr-flamingo.png" width="156" alt="QR code para baixar o APK 1.0.0"></a><br>
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.0.0"><strong>Versão assinada e SHA-256</strong></a>
</p>

O [guia de instalação](docs/INSTALACAO.md) explica a verificação do arquivo, as restrições do Android e da One UI e a opção de instalação por USB.

O APK não pede acesso à internet. O histórico fica na área privada do aplicativo, com backup automático desativado. **Exporte uma cópia antes de desinstalar.** O CSV contém medidas em texto simples e deve ser guardado em um destino privado. Consulte [privacidade](docs/PRIVACIDADE.md), [cópias e restauração](docs/EXPORTACAO.md) e [segurança](SECURITY.md).

## Arquitetura

| Diretório | Responsabilidade |
| --- | --- |
| [core](core/src/main/kotlin/br/com/thiagojose/flamingo/core) | Kotlin/JVM puro, validação decimal, IMC, séries por data e formato das cópias |
| [ui](app/src/main/java/br/com/thiagojose/flamingo/ui) | Compose, Material 3, temas, navegação e gráficos com suporte a toque, teclado e leitor de tela |
| [diary](app/src/main/java/br/com/thiagojose/flamingo/diary) | ViewModel, StateFlow, edição e coordenação de arquivos, leituras e gravações |
| [data](app/src/main/java/br/com/thiagojose/flamingo/data) | [SQLite, transações e precedência das origens](docs/DADOS.md) |
| [health](app/src/main/java/br/com/thiagojose/flamingo/health) | Health Connect, filtro de origem Samsung e leitura do CSV |
| [reminders](app/src/main/java/br/com/thiagojose/flamingo/reminders) | [AlarmManager, canais de notificação e reagendamento](docs/LEMBRETES.md) |

## Executar e verificar

Use JDK 21, Android SDK Platform 37.1 e Build Tools 36.0.0. Defina `ANDROID_HOME` ou `sdk.dir` em `local.properties`. No Windows, substitua `./gradlew` por `.\gradlew.bat`.

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease
```

O segundo comando precisa de um emulador de teste. A distribuição usa R8 e é assinada localmente. Consulte o [procedimento de release](docs/RELEASE.md).

A versão 1.0.0 passou em **100 testes JVM e 40 testes instrumentados**, estes executados no Android 15 e no Android 17. Veja o [relatório de validação](docs/VALIDACAO.md), o [workflow de CI](.github/workflows/android.yml) e o [roteiro de aceite no S24+ com relógio](https://github.com/thiagojosetj/flamingo-android/issues/16).

[Issues](https://github.com/thiagojosetj/flamingo-android/issues) · [Pull requests](https://github.com/thiagojosetj/flamingo-android/pulls?q=is%3Apr+is%3Amerged) · [Contribuir](CONTRIBUTING.md) · [Créditos visuais](docs/CREDITOS.md)
