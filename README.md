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
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/latest/download/Flamingo.apk"><strong>Baixar o APK atual</strong></a>
  &nbsp; · &nbsp; <a href="docs/INSTALACAO.md">Instalar no Galaxy</a>
  &nbsp; · &nbsp; <a href="https://github.com/thiagojosetj/flamingo-android/releases/download/v1.0.0/Flamingo-1.0.0-demo.mp4">Demonstração da versão 1.0 · 24 s</a>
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
| Peso e gordura corporal | Health Connect, captura de tela, texto, CSV ou digitação |
| Água corporal e massa magra | Health Connect quando disponíveis, captura de tela, texto, CSV ou digitação |
| Músculo esquelético | Captura de tela, texto, CSV ou digitação |

Em **Ajustes → Samsung Health**, ative **Sincronizar ao abrir** para importar as medidas compartilhadas. Se faltar um dado, faça uma captura da composição de hoje e toque em [**Compartilhar → Flamingo**](docs/LEITURA.md). Confira a prévia antes de salvar. O [adaptador de leitura direta](docs/SAMSUNG-DIRETO.md) exige o SDK licenciado e a aprovação da Samsung para distribuição. O APK público usa o Health Connect.

Massa magra e músculo esquelético são campos distintos. As proporções de músculo, água e massa magra usam o peso da mesma data. Veja [como conectar o relógio](docs/SAMSUNG.md) e [como os cálculos funcionam](docs/METRICAS.md). Os indicadores são informativos e não substituem avaliação profissional.

## Instalação e privacidade

<p align="center">
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/latest/download/Flamingo.apk"><img src="docs/imagens/qr-flamingo.png" width="156" alt="QR code para o APK mais recente"></a><br>
  <a href="https://github.com/thiagojosetj/flamingo-android/releases/latest"><strong>Versão assinada e SHA-256</strong></a>
</p>

O [guia de instalação](docs/INSTALACAO.md) explica a verificação do arquivo, as restrições do Android e da One UI e a opção de instalação por USB.

Em **Ajustes → Atualizações** você pode procurar a última versão ou autorizar o próprio Flamingo a atualizar o APK no Android 12 ou posterior. A [atualização automática](docs/ATUALIZACOES.md) começa desligada. O Android e a One UI podem adiar ou pedir confirmação. O QR code permanece válido nas próximas publicações.

O diário funciona offline. Apenas as atualizações usam a internet. Nenhuma medida acompanha essas consultas. O histórico fica na área privada do aplicativo, com backup automático desativado. **Exporte uma cópia antes de desinstalar.** O CSV contém medidas em texto simples e deve ser guardado em um destino privado. Consulte [privacidade](docs/PRIVACIDADE.md), [cópias e restauração](docs/EXPORTACAO.md) e [segurança](SECURITY.md).

## Arquitetura

| Diretório | Responsabilidade |
| --- | --- |
| [core](core/src/main/kotlin/br/com/thiagojose/flamingo/core) | Kotlin/JVM puro, validação decimal, IMC, séries por data e formato das cópias |
| [ui](app/src/main/java/br/com/thiagojose/flamingo/ui) | Compose, Material 3, temas, navegação e gráficos com suporte a toque, teclado e leitor de tela |
| [diary](app/src/main/java/br/com/thiagojose/flamingo/diary) | ViewModel, StateFlow, edição e coordenação de arquivos, leituras e gravações |
| [data](app/src/main/java/br/com/thiagojose/flamingo/data) | [SQLite, transações e precedência das origens](docs/DADOS.md) |
| [health](app/src/main/java/br/com/thiagojose/flamingo/health) | Health Connect, seleção da fonte, CSV e reconhecimento de imagens no celular |
| [updates](app/src/main/java/br/com/thiagojose/flamingo/updates) | Releases do GitHub, download verificado e atualização do próprio pacote pelo instalador do Android |
| [reminders](app/src/main/java/br/com/thiagojose/flamingo/reminders) | [AlarmManager, canais de notificação e reagendamento](docs/LEMBRETES.md) |

## Executar e verificar

Use JDK 21, Android SDK Platform 37.1 e Build Tools 36.0.0. Defina `ANDROID_HOME` ou `sdk.dir` em `local.properties`. No Windows, substitua `./gradlew` por `.\gradlew.bat`.

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease
```

O segundo comando precisa de um emulador de teste. Na `main`, o GitHub Actions verifica o pacote compilado com R8, assina o APK em um ambiente separado e publica a versão estável. Consulte o [procedimento de release](docs/RELEASE.md).

O projeto tem **309 testes**, com 221 testes JVM e 88 instrumentados. Os testes Android usam medições fictícias. A CI executa a suíte no Android 15 e o histórico inclui ensaios locais no Android 17. Veja o [relatório de validação](docs/VALIDACAO.md), o [workflow de CI](.github/workflows/android.yml) e o [roteiro de aceite no S24+ com relógio](https://github.com/thiagojosetj/flamingo-android/issues/16).

[Issues](https://github.com/thiagojosetj/flamingo-android/issues) · [Pull requests](https://github.com/thiagojosetj/flamingo-android/pulls?q=is%3Apr+is%3Amerged) · [Contribuir](CONTRIBUTING.md) · [Créditos e licenças](docs/CREDITOS.md)
