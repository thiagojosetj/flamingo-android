# Validação do Flamingo

Todos os pesos e registros usados nos ensaios são fictícios. A [última release](https://github.com/thiagojosetj/flamingo-android/releases/latest) identifica o APK disponível hoje. Para reproduzir uma execução, use o código da tag indicada em cada seção.

## Série 1.1

O conjunto reúne **309 testes distintos**. Há 35 testes JVM no núcleo, 186 no aplicativo e 88 testes instrumentados. A matriz inclui a entrada de uma única imagem, permissões temporárias, prazos do provedor, cancelamento, rotação, integridade do diário e os retornos do instalador. As verificações de publicação em PowerShell são adicionais.

### Sincronização de composição

Sete testes JVM da [integração Samsung](https://github.com/thiagojosetj/flamingo-android/issues/19) reproduzem medições incompletas e mudanças de acesso. No leitor direto, uma pesagem isolada posterior preserva músculo, gordura e água do mesmo dia, mesmo com as páginas fora de ordem. As conversões usam o peso de cada medição. Os testes também cobrem uma revisão no mesmo instante, a mudança de dia e a seleção da massa mais recente compatível com o peso final.

No Health Connect, os testes simulam uma permissão revogada durante a consulta de outro indicador, uma nova autorização entre páginas e o início sem acesso. A leitura só entrega o lote se todos os campos consultados continuarem autorizados. Os dados de teste são sintéticos. A validação no relógio e no celular continua no [roteiro de aceite](https://github.com/thiagojosetj/flamingo-android/issues/16).

No Android 17, o APK público 1.1.4 manteve o Health Connect conectado após a atualização. Com a opção **Sincronizar ao abrir** ligada, sair e retornar ao app mudou o horário da última consulta sem tocar em **Sincronizar agora**. O emulador não tinha o Samsung Health instalado. Esse ensaio confirma o disparo da consulta, sem comprovar o envio de uma medição pelo relógio.

### Compartilhar uma captura

O ensaio de [compartilhamento](https://github.com/thiagojosetj/flamingo-android/issues/31) usou a opção **Compartilhar** do app Arquivos do Android 17. O Flamingo recebeu a imagem no menu do sistema com acesso temporário, sem permissão de leitura da galeria. Com o diário fechado, uma captura fictícia abriu a conferência dos quatro indicadores. Uma segunda tentativa, com uma edição em andamento, preservou o rascunho e pediu novo envio depois da edição.

A leitura de outra captura pelo seletor de fotos sugeriu 42,3 kg de água. Corrigimos o valor para 42,7 kg antes de girar a tela para paisagem e voltar ao modo retrato. A prévia manteve a correção. **Preencher** transferiu 42,7 kg ao rascunho. Uma nova leitura abriu vazia. A notificação de teste de pesagem também trouxe de volta o rascunho já aberto, sem criar outro editor.

### Atualização em segundo plano

Ao consultar o GitHub com a versão 1.1.3 no Android 17, a tela oferecia a 1.1.4 e ainda mostrava uma mensagem anterior de que o app estava atualizado. Os [testes da tela de atualizações](https://github.com/thiagojosetj/flamingo-android/issues/35) reproduzem o conflito nos dois sentidos. A consulta pode encontrar uma versão depois da verificação automática. O instalador também pode receber uma atualização depois da consulta em primeiro plano. Os testes conferem as mensagens, a recuperação após falha de rede e a ausência de downloads ou pedidos de permissão sem ação do usuário.

Na atualização para a [1.1.4](https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.1.4), antecipamos a execução da tarefa existente no JobScheduler de uma cópia do emulador Android 17. O Flamingo baixou o APK com a tela apagada. O Play Protect pediu uma análise e, após o resultado favorável, confirmamos a instalação. O pacote instalado tinha o mesmo SHA-256 do arquivo publicado. A data da primeira instalação, as 51 pesagens fictícias e os quatro horários de lembrete permaneceram iguais. O ensaio verificou o instalador e a continuidade dos dados. O comportamento do agendamento na One UI depende do teste no Galaxy.

Na troca da versão 1.1.0 para a [1.1.1](https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.1.1), antecipamos o disparo da tarefa periódica no JobScheduler do emulador. A primeira instalação parou na verificação do Android. Mantivemos as proteções do aparelho. Na execução seguinte, com a tela apagada, o próprio Flamingo concluiu a atualização. O sistema registrou `br.com.thiagojose.flamingo` como instalador. O arquivo instalado era idêntico ao APK público da [execução da main](https://github.com/thiagojosetj/flamingo-android/actions/runs/52571889612).

As 51 pesagens fictícias, os quatro alarmes e a autorização de atualização foram preservados. O [relato do teste](https://github.com/thiagojosetj/flamingo-android/issues/28#issuecomment-8193705238) documenta as duas tentativas. O sistema pode exigir uma confirmação na One UI.

Na passagem de 1.1.1 para a [versão 1.1.2](https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.1.2), antecipamos a tarefa da mesma forma. O Google Play Protect pediu para analisar a nova versão do app. Após a análise e a confirmação de instalação, o Android registrou a versão 1.1.2, com o SHA-256 do APK público e a mesma data da primeira instalação. O histórico e os horários permaneceram intactos.

### Conjunto inicial da versão 1.1.0

A versão integrada passou nos PRs de [leitura direta opcional](https://github.com/thiagojosetj/flamingo-android/pull/26), [reconhecimento de capturas](https://github.com/thiagojosetj/flamingo-android/pull/27), [atualização no aparelho](https://github.com/thiagojosetj/flamingo-android/pull/29) e [publicação](https://github.com/thiagojosetj/flamingo-android/pull/23). O [relatório do PR de distribuição](https://github.com/thiagojosetj/flamingo-android/actions/runs/52567406820) permite conferir o conjunto de testes anterior ao merge.

| Verificação | Resultado registrado |
| --- | --- |
| JVM | 35 testes de `:core` e 161 de `:app`, sem falhas ou casos ignorados |
| Android 15 | 70 testes instrumentados na CI, com assinatura do pacote de teste e contrato de permissões |
| Android 17 | Os mesmos 70 testes em um emulador local de 1080 × 2340, sem falhas ou casos ignorados |
| Android Lint e compilação | Lint sem ocorrências. Compilação de produção com R8, identidade do pacote, manifesto e alinhamento conferidos |
| Publicação | Histórico de primeiro pai, nova série, código crescente, recusa de revisão ultrapassada, repetição da mesma release e validação de integridade |
| Instalador | APK explícito sem Git, recusa de downgrade, assinatura incorreta, versão incompatível, mudanças de permissões, cancelamento antes da instalação e limpeza da sessão |

A versão 1.1.0 tinha **266 testes distintos** de Kotlin e Android. Os testes instrumentados foram executados nas duas versões do sistema. Os testes dos scripts de distribuição são adicionais.

#### Leitura e privacidade na 1.1.0

O ensaio usou imagens em português nos temas claro e escuro. A prévia mantém o peso já inserido. Uma imagem corrompida bloqueia o preenchimento e permite retomar a última leitura. Nos testes de interface, o botão **Preencher** ficou desativado diante de dois pesos diferentes, de uma data numérica divergente no formato dia/mês/ano ou da frase “Variação de peso +0,1 kg”. Os testes de texto também cobrem setas e cabeçalhos de variação. Uma data por extenso ou um sinal perdido na leitura podem passar despercebidos. Confira a data, os números e as unidades antes de salvar.

O aplicativo público continua usando a origem Samsung Health no Health Connect. A [integração direta](SAMSUNG-DIRETO.md) foi avaliada com dados sintéticos, testes de seleção da fonte e revisão da API documentada. O AAR licenciado não foi compilado nesse ensaio. O Galaxy Watch físico, a publicação de medidas reais, as permissões da One UI e o comportamento do aparelho em repouso seguem no [roteiro de aceite](https://github.com/thiagojosetj/flamingo-android/issues/16).

#### Atualização do APK assinado de 1.0.0 para 1.1.0

A [execução da main](https://github.com/thiagojosetj/flamingo-android/actions/runs/52568494777) testou, compilou, assinou e publicou a [versão 1.1.0](https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.1.0). A tag aponta para `a5d6701`. O QR público levou ao APK de 33.156.448 bytes. O SHA-256 do arquivo baixado conferiu com o publicado no GitHub e com o de `SHA256SUMS.txt`. A assinatura usou o mesmo certificado da série 1.0.

1. Atualizamos a instalação 1.0.0 no emulador Android 17 com o APK público 1.1.0 usando o script de instalação via ADB. A data original de instalação, as 50 pesagens, a altura, o tema escuro e os quatro lembretes foram mantidos. A lista de alarmes do Android confirmou os mesmos horários.
2. Pelo seletor de fotos do Android, escolhemos uma imagem de teste. A prévia preservou os dados do dia preenchido. Em um dia sem registro, reconheceu peso, músculo esquelético, gordura e água. Ao salvar, o histórico passou a 51 pesagens. Veja as [capturas do ensaio](TELAS.md#completar-a-composição-e-atualizar-o-app).
3. O botão **Verificar agora** reconheceu a versão instalada. A instalação automática começou desligada. Depois do consentimento e da permissão do Android, o sistema registrou uma tarefa periódica de seis horas com exigência de ociosidade e rede não tarifada. Antecipamos a execução da tarefa pelo agendador do emulador com a tela apagada. A consulta retornou a versão já instalada.

O [registro de distribuição](https://github.com/thiagojosetj/flamingo-android/issues/22) e o [teste do instalador automático](https://github.com/thiagojosetj/flamingo-android/issues/28) acompanham as publicações seguintes. A antecipação do agendador em laboratório não mede o tempo de espera de um Galaxy real.

## Versão 1.0.0

Os testes e as capturas usam dados fictícios. A referência do código Android é o [merge do PR #17](https://github.com/thiagojosetj/flamingo-android/commit/7dacfffdc02390044addfc150df4b85029d9afc4). As entregas de documentação e distribuição preservam esse código.

### Evidências reproduzíveis

| Verificação | Resultado |
| --- | --- |
| Kotlin puro em `:core` | 35 testes, sem falhas ou casos ignorados |
| JVM em `:app` | 65 testes, sem falhas ou casos ignorados |
| Instrumentação no Android 15, API 35 | 40 testes no [GitHub Actions](https://github.com/thiagojosetj/flamingo-android/actions/runs/52511686707), zero falhas e zero casos ignorados |
| Instrumentação no Android 17, API 37 | Os mesmos 40 testes em emulador local, zero falhas e zero casos ignorados |
| Lint Android | Nenhuma ocorrência no relatório de debug. Verificação vital de release aprovada |
| Distribuição | R8, alinhamento, manifesto, assinatura APK v3 e impressão digital verificadas. O verificador rejeitou o APK debug e as tentativas com versão ou certificado divergentes |

Os testes instrumentados são os mesmos em duas versões do sistema. O total é de **140 testes distintos**. Os testes Compose usam estado sintético e os de persistência usam bancos isolados.

A [CI dessa versão](https://github.com/thiagojosetj/flamingo-android/blob/v1.0.0/.github/workflows/android.yml) executava a variante debug e verificava o pacote release sem precisar de segredos. Baixe os relatórios de cada execução na área de artefatos enquanto estiverem disponíveis. Veja também o [PR das telas](https://github.com/thiagojosetj/flamingo-android/pull/14) e a [revisão das ferramentas de distribuição](https://github.com/thiagojosetj/flamingo-android/pull/17).

### Teste funcional no Android 17

Emulador com resolução de 1080 × 2340 e densidade de 420 dpi. Também foram testados rotação com o calendário aberto e fonte do sistema em 200% com 480 dpi.

| Situação testada | Comportamento observado |
| --- | --- |
| Informar 175 cm e 74,2 kg com teclado decimal | IMC de 24,2 kg/m². A edição foi aberta pelo botão central e pelo toque em um aviso de pesagem |
| Receber um CSV com 50 datas, uma já registrada | A prévia mostrou 49 novas e uma atualização. O peso manual prevaleceu e a composição importada manteve a origem |
| Repetir o CSV | 50 datas sem alteração. Nenhuma duplicação |
| Encerrar o processo do app durante o seletor de arquivo | Depois da correção do PR #14, a exportação gravou o cabeçalho e 50 datas. A restauração mostrou as 50 datas sem alteração |
| Restaurar na instalação de produção | A restauração completou campos sem substituir o peso digitado. Reabrir o app preservou o diário |
| Apagar dados locais e recomeçar | O app voltou à primeira abertura. O arquivo exportado foi preservado e a tela de conexão voltou a responder |
| Recusar, autorizar parcialmente e autorizar todas as leituras | O diário continuou disponível. A interface reconheceu as concessões. A consulta ao provedor sem dados Samsung exibiu a mensagem correspondente |
| Programar café da manhã para 08h42 | A notificação chegou no minuto escolhido, com o app em segundo plano. O próximo alarme ficou marcado para 08h42 do dia seguinte |
| Explorar gráficos e temas | Consulta da data por toque e arrasto, mudança de intervalo, comparação de composição e troca de tema conferidas nas [capturas](TELAS.md) |

Os horários de entrega dependem das políticas de energia do Android. Um teste de agendamento bem-sucedido no emulador não garante o mesmo tempo de entrega em repouso na One UI.

### Repetir a validação

1. Instale o ambiente indicado no [README](../README.md).
2. Em um emulador de teste sem dados pessoais, execute os comandos de compilação e validação descritos no [guia de release](RELEASE.md).
3. Para o teste do seletor, use uma cópia de teste. Com o seletor do Android em primeiro plano, execute `adb shell am kill br.com.thiagojose.flamingo.debug`, confirme o destino e conte as datas exportadas. Repita durante a escolha de um arquivo para restaurar.
4. Consulte a [matriz de dados Samsung](SAMSUNG.md) e o [roteiro de aceite físico](https://github.com/thiagojosetj/flamingo-android/issues/16). Separe os testes no Galaxy das simulações. Não envie dados corporais para o GitHub.
