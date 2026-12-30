# Samsung Health Data SDK no Flamingo

O APK público sincroniza pelo [Health Connect](SAMSUNG.md). Para completar informações, você pode [ler uma captura ou colar o texto da medição](LEITURA.md) e importar o histórico por CSV. A integração direta é uma opção de compilação privada. Com o acesso direto autorizado, o diário pode receber a massa de músculo esquelético junto das demais medidas publicadas pelo Samsung Health. A presença desses dados depende da medição que o relógio sincronizou com o celular.

## Antes de compilar

- O [Samsung Health Data SDK 1.1.0](https://developer.samsung.com/health/data/release-note.html) requer um celular físico com Android 10 ou posterior, Samsung Health 6.30.2 ou posterior e Java 17 para a compilação. O emulador não é compatível com o provedor direto.
- Obtenha a biblioteca apenas pelo [portal da Samsung](https://developer.samsung.com/health/data/overview.html), se estiver autorizado a aceitar os termos. O [acordo da Samsung](https://developer.samsung.com/health/sensor/sdk-license-partner-service-agreement.html), no apêndice 1, seções 3.1 e 3.4, restringe o uso interno e a redistribuição do SDK. Mantenha o AAR fora do repositório, das publicações e dos artefatos de CI.
- Para distribuir uma versão com o SDK, siga o [processo de parceria](https://developer.samsung.com/health/data/process.html). A Samsung verifica o [pacote e o SHA-256 do certificado de assinatura](https://developer.samsung.com/health/data/guide/app-verification.html) e o escopo autorizado. A leitura de composição requer `BODY_COMPOSITION` com `READ`. O pacote de debug tem o sufixo `.debug` e assinatura própria. A autorização de testes não habilita uma distribuição pública.
- Em dezembro de 2026, o formulário de parceria do Data SDK pediu uma conta empresarial do Samsung Developer, verificação do cadastro e aceite da licença. O portal avisa que converter uma conta pessoal exclui dados como histórico, favoritos e downloads. Para um projeto independente, confirme com o [suporte do Data SDK](https://developer.samsung.com/health/data/developer-support.html) a elegibilidade do titular e o canal de distribuição antes de converter a conta. Um chamado de suporte e o download da biblioteca, por si sós, não autorizam a publicação.
- O AAR não acompanha este projeto. A compilação pública e os testes com dados sintéticos não comprovam a compatibilidade binária com a biblioteca licenciada. A validação completa requer o AAR oficial, um aplicativo autorizado e um aparelho configurado.

## Compilação local

O [guia de configuração](https://developer.samsung.com/health/data/guide/hello-sdk/app-module.html) usa um AAR local. Passe o caminho absoluto do arquivo extraído da pasta `libs` do SDK em uma única invocação do Gradle. Ajuste o nome do arquivo conforme o pacote recebido.

```powershell
.\gradlew.bat :app:assembleDebug "-PflamingoSamsungAar=C:\SDKs\SamsungHealth\libs\samsung-health-data-api.aar"
```

A propriedade seleciona `app/src/samsung/kotlin`, inclui a biblioteca, Gson e Parcelize, eleva a API mínima dessa compilação para 29 e separa o APK em `app/build/private-samsung/outputs/apk/debug/`. Um caminho ausente, interno ao projeto ou sem a extensão `.aar` interrompe a configuração. Evite persistir a propriedade em configurações globais da máquina.

Sem a propriedade, o Gradle usa `app/src/public/kotlin`, mantém a API mínima 28 e gera a saída pública habitual. O botão de autorização direta fica ausente. Nenhuma dessas variantes solicita gravação de dados de saúde.

## Funcionamento e privacidade

Em **Ajustes → Samsung Health**, escolha **Autorizar leitura direta**. O [pedido de permissão](https://developer.samsung.com/health/data/guide/hello-sdk/permission-request.html) é explícito e independente do Health Connect. Para revogar, abra **Samsung Health → Configurações → Apps → Flamingo**. Gerencie separadamente as permissões do Health Connect. Revogar o acesso não apaga dados já importados.

**Sincronizar agora** mostra a origem e uma prévia. **Sincronizar ao abrir** é opcional, importa sem a prévia e funciona com o app em primeiro plano. Cada importação usa apenas uma fonte. Se o provedor direto falhar ou perder permissão, o Flamingo tenta o Health Connect com as permissões que você concedeu ao app. Uma consulta direta válida sem registros é um resultado vazio e não dispara troca de fonte.

O leitor direto [filtra a origem Samsung Health](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data/-data-source/index.html) e os últimos 30 dias. Agrupa os registros por dia no fuso da medição ou no fuso local se ausente. Para cada instante, considera a revisão válida mais recente. Em seguida, escolhe o último valor válido de cada indicador no dia e revalida o consentimento ao concluir a leitura.

**A composição é um resumo diário.** Se o relógio medir a composição pela manhã e você registrar só o peso à tarde, a primeira sincronização já traz a composição da manhã e o peso da tarde. A conversão de percentual em kg ou de kg em percentual na importação usa o peso da própria medição. O diário descarta componentes que excedam o peso final e preserva os valores já salvos quando faltam campos na leitura. Em **Corpo**, cada indicador mostra sua origem e os percentuais calculados na tela usam o peso salvo para o dia.

Uma edição manual tem prioridade. A leitura direta pode atualizar valores do Health Connect. Se você revogar o acesso direto ou o provedor falhar, o Health Connect ainda pode preencher campos vazios e atualizar os próprios valores. Os campos já obtidos diretamente permanecem protegidos. A sincronização automática por qualquer fonte ignora dias excluídos. O banco mantém o esquema 1 e continua lendo o código histórico `samsung` do Health Connect. O código `samsung_direct` identifica cada campo recebido diretamente.

| Indicador | [Campo da Samsung](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-body-composition-type/index.html) | Tratamento |
| --- | --- | --- |
| Peso | `WEIGHT` | kg, obrigatório |
| Gordura | `BODY_FAT` | Percentual. Se ausente, pode usar `BODY_FAT_MASS` em kg e o peso da mesma medição. |
| Músculo esquelético | `SKELETAL_MUSCLE_MASS` | kg. Se ausente, pode usar `SKELETAL_MUSCLE` em % e o peso da mesma medição. |
| Água | `TOTAL_BODY_WATER` | Litros, convertidos com a aproximação de 1 kg/L, como no CSV. |
| Massa magra | `FAT_FREE_MASS` | kg, mantida separada do músculo esquelético |

## Verificação

1. Sem a propriedade, rode `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` e confira o fluxo normal do Health Connect. Os testes cobrem permissão parcial, revogação durante a consulta, falha de uma fonte, cancelamento, datas, unidades e exclusões.
2. Na compilação privada autorizada, negue o acesso direto. Verifique se o diário manual e o Health Connect continuam independentes. Depois, com o Health Connect desligado, autorize a leitura direta e compare uma medição conhecida do Samsung Health com a prévia e o registro importado.
3. Ative a sincronização ao abrir. Edite um peso à mão, exclua outro dia e retorne ao app. Confira a preservação das alterações. Revogue o acesso direto e confira se uma nova leitura usa apenas o Health Connect autorizado ou indica falta de acesso.
4. Se a leitura direta ficar indisponível, confira se o Samsung Health está instalado, atualizado, ativado e configurado. Se o problema persistir, o responsável pela distribuição deve verificar a parceria, o pacote, o certificado cadastrado e o escopo de leitura autorizado pela Samsung. Consulte as [orientações da Samsung sobre o erro 2003](https://developer.samsung.com/health/data/faq.html) e o [suporte oficial](https://developer.samsung.com/support). Mantenha dados de saúde, chaves e identificadores pessoais fora dos relatórios públicos.
