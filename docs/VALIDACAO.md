# Validação da versão 1.0.0

Os testes e as capturas usam dados fictícios. A referência do código Android é o [merge do PR #17](https://github.com/thiagojosetj/flamingo-android/commit/7dacfffdc02390044addfc150df4b85029d9afc4). As entregas de documentação e distribuição preservam esse código.

## Evidências reproduzíveis

| Verificação | Resultado |
| --- | --- |
| Kotlin puro em `:core` | 35 testes, sem falhas ou casos ignorados |
| JVM em `:app` | 65 testes, sem falhas ou casos ignorados |
| Instrumentação no Android 15, API 35 | 40 testes no [GitHub Actions](https://github.com/thiagojosetj/flamingo-android/actions/runs/52511686707), zero falhas e zero casos ignorados |
| Instrumentação no Android 17, API 37 | Os mesmos 40 testes em emulador local, zero falhas e zero casos ignorados |
| Lint Android | Nenhuma ocorrência no relatório de debug. Verificação vital de release aprovada |
| Distribuição | R8, alinhamento, manifesto, assinatura APK v3 e impressão digital verificadas. O verificador rejeitou o APK debug e as tentativas com versão ou certificado divergentes |

Os testes instrumentados são os mesmos em duas versões do sistema. O total é de **140 testes distintos**. Os testes Compose usam estado sintético e os de persistência usam bancos isolados.

O [CI](../.github/workflows/android.yml) executa a variante debug e verifica o pacote release sem precisar de segredos. Baixe os relatórios de cada execução na área de artefatos enquanto estiverem disponíveis. Veja também o [PR das telas](https://github.com/thiagojosetj/flamingo-android/pull/14) e a [revisão das ferramentas de distribuição](https://github.com/thiagojosetj/flamingo-android/pull/17).

## Teste funcional no Android 17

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

## Repetir a validação

1. Instale o ambiente indicado no [README](../README.md).
2. Em um emulador de teste sem dados pessoais, execute os comandos de compilação e validação descritos no [guia de release](RELEASE.md).
3. Para o teste do seletor, use uma cópia de teste. Com o seletor do Android em primeiro plano, execute `adb shell am kill br.com.thiagojose.flamingo.debug`, confirme o destino e conte as datas exportadas. Repita durante a escolha de um arquivo para restaurar.
4. Consulte a [matriz de dados Samsung](SAMSUNG.md) e o [roteiro de aceite físico](https://github.com/thiagojosetj/flamingo-android/issues/16). Separe os testes no Galaxy das simulações. Não envie dados corporais para o GitHub.
