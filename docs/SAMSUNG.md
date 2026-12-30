# Samsung Health no Flamingo

O relógio envia as medições ao Samsung Health do celular. O Flamingo lê o que esse aplicativo compartilha com o **Health Connect**. A sincronização ao abrir funciona sem CSV. Para completar uma medida ausente, use uma captura ou cole o texto no leitor local.

## Configurar no Galaxy S24+

1. Abra o **Samsung Health** no celular e confira se a medição do relógio aparece em **Composição corporal**. Se necessário, atualize a tela inicial deslizando para baixo. A sincronização pode demorar.
2. No Samsung Health, entre em **Configurações → Health Connect → Permissões de apps → Samsung Health**. Permita que o Samsung Health **grave** peso e gordura corporal. Se houver outros indicadores de composição que você deseja usar, permita a gravação deles também.
3. No Flamingo, vá a **Ajustes → Samsung Health → Conectar ao Health Connect** e selecione os dados que o Flamingo poderá **ler**. A pesagem manual funciona mesmo sem nenhuma permissão.
4. Toque em **Sincronizar agora**. Confira os valores e as datas na prévia e confirme a importação. No Android, confira a origem em **Health Connect → Dados e acesso**.
5. Ative **Sincronizar ao abrir**. Da próxima vez que a medição aparecer no telefone, abra ou retorne ao Flamingo. A sincronização consulta os últimos 30 dias sem prévia e preserva os campos manuais e os dias excluídos.
6. Consulte a aba **Corpo**. Se faltar músculo ou água, abra a composição de hoje no Samsung Health e tire uma captura. Na barra da captura ou na Galeria, toque em **Compartilhar → Flamingo**. Confira os campos, toque em **Preencher** e depois em **Salvar registro**. O atalho **Ajustes → Samsung Health → Ler medidas de hoje** também permite escolher uma imagem ou colar texto. [Veja como revisar a leitura](LEITURA.md).

Os nomes dos menus podem variar com a versão do Android e da One UI. Procure **Conexão Saúde** ou **Health Connect** nas configurações do celular se não encontrar o atalho. O [Health Connect vem integrado ao Android 14 e versões posteriores](https://developer.android.com/health-and-fitness/health-connect/get-started). Em versões anteriores compatíveis, a instalação ou atualização é feita pelo [Google Play](https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata). Consulte o [guia de sincronização da Samsung](https://developer.samsung.com/health/health-connect-faq.html).

## O que pode chegar

| Indicador | Health Connect | CSV de peso do Samsung Health |
| --- | --- | --- |
| Peso | Quilogramas | `weight` em kg |
| Gordura corporal | Percentual | `body_fat` em % |
| Músculo esquelético | Sem tipo próprio | `skeletal_muscle_mass` em kg |
| Água corporal | Massa em kg, se compartilhada | `total_body_water` em L, aproximada em kg usando 1 kg/L |
| Massa magra | Massa em kg, se compartilhada | `fat_free_mass` em kg |

A [demonstração do Galaxy Watch](https://developer.samsung.com/health/blog/en/health/blog/reading-body-composition-data-with-galaxy-watch-via-health-connect-api) documenta o envio de peso e gordura. A [lista de dados sincronizados pela Samsung](https://developer.samsung.com/health/blog/en/accessing-samsung-health-data-through-health-connect) varia conforme a versão. A disponibilidade de um [tipo no Android](https://developer.android.com/health-and-fitness/health-connect/data-types) não garante que o Samsung Health o compartilhe.

Massa magra e músculo esquelético são medidas diferentes. O Flamingo mantém os campos separados. Quando há peso e massa do componente no mesmo dia, a proporção exibida é calculada por `100 × massa / peso`. Os componentes podem se sobrepor e os percentuais não devem ser somados.

O [SDK direto da Samsung](https://developer.samsung.com/health/data/process.html) exige aprovação de parceria para distribuir o aplicativo. Por isso o APK público usa o Health Connect e o leitor local. A [variante de integração direta](SAMSUNG-DIRETO.md) depende do credenciamento e da validação em aparelho real. A permissão do Health Connect sozinha não ativa o SDK da Samsung.

## Importar músculo e água pelo arquivo

1. No Samsung Health, toque em **⋮ → Configurações → Baixar dados pessoais → Baixar**. Siga a [orientação da Samsung](https://www.samsung.com/us/support/answer/ANS10001379/).
2. Em **Meus Arquivos → Downloads**, localize a pasta do Samsung Health. Se o resultado estiver compactado, extraia-o no próprio aparelho.
3. No Flamingo, use a importação de CSV e escolha **somente o arquivo que começa com `com.samsung.health.weight` e termina em `.csv`**. O sufixo do nome costuma conter a data da exportação.
4. Confira a última pesagem no diário. Se a coluna de músculo ou água estiver ausente, você pode completar o registro manualmente com a leitura exibida pelo Samsung Health.

O arquivo pode conter informações pessoais mesmo em colunas que o diário ignora. Guarde-o em um local privado. O Flamingo não precisa de acesso à pasta inteira, de senha da conta Samsung ou de acesso ao relógio por Bluetooth. Para relatar problemas, reproduza-os com um arquivo fictício.

### Exemplo fictício de CSV

```csv
com.samsung.health.weight,53010,1
start_time,time_offset,weight,body_fat,skeletal_muscle_mass,total_body_water,fat_free_mass
2026-09-09 07:00:00.000,UTC-0300,70.3,20.1,29.1,40.2,56.2
2026-09-10 06:57:00.000,UTC-0300,70.0,20.0,29.0,40.0,56.0
```

A exportação pode mudar entre versões. O leitor identifica as [colunas da Samsung](https://developer.samsung.com/health/android/data/api-reference/constant-values.html) pelo nome e interpreta as [unidades de composição](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-body-composition-type/index.html). A entrada deve ser UTF-8 com vírgula ou ponto e vírgula como separador. Valores decimais com vírgula precisam de aspas em um CSV separado por vírgulas.

- `start_time` e `weight` são obrigatórios. Datas locais mantêm o dia informado. Para instantes em milissegundos, o leitor aplica `time_offset` ou o fuso do aparelho.
- O leitor descarta linhas com data anterior a 1900, futura ou inválida, ou com peso inválido. Campos opcionais vazios, nulos ou zerados são tratados como ausentes. Uma composição inválida não elimina um peso válido.
- Se houver várias pesagens no mesmo dia, vale o registro válido mais recente do arquivo. Colunas de observações e identificadores não são incorporadas ao diário.
- O tamanho máximo é de 16.777.216 caracteres no arquivo e 65.536 por linha lógica, com até 256 colunas e 50.002 linhas incluindo cabeçalhos. Estrutura inválida ou limites excedidos cancelam a leitura inteira.

## Privacidade e diagnóstico

A sincronização consulta apenas a origem `com.sec.android.app.shealth`, nos últimos 30 dias, com o app aberto. No Health Connect, o Flamingo pede somente as permissões `READ_WEIGHT`, `READ_BODY_FAT`, `READ_BODY_WATER_MASS` e `READ_LEAN_BODY_MASS`. O leitor considera a última leitura válida de cada indicador no dia, no fuso registrado na medição ou no fuso atual se ausente. Datas diferentes não são combinadas. [O Android documenta os limites de leitura e o filtro de origem](https://developer.android.com/health-and-fitness/health-connect/read-data).

O Flamingo confere as permissões no início e ao terminar a consulta. Se faltar uma das permissões iniciais na conferência final, ele descarta o lote inteiro. Uma nova sincronização considera apenas os indicadores que continuam autorizados. Se você liberar outro indicador durante uma leitura, ele entra na próxima consulta.

| Situação | O que conferir |
| --- | --- |
| Nenhuma medição encontrada | Confirme a data e se o Samsung Health gravou os dados no Health Connect. Verifique também a permissão de leitura do Flamingo. |
| Peso apareceu sem gordura | Confira se o Samsung Health realmente possui e compartilha o percentual dessa data. |
| Faltam músculo ou água | Use **Ler medidas de hoje** com uma captura. Outra opção é completar os campos manualmente ou usar o CSV de peso. |
| Acesso removido | Revise as [permissões do Health Connect](https://support.google.com/android/answer/12201230?hl=pt-BR). Revogar o acesso mantém as cópias já importadas no diário. |
| Arquivo incompatível | Escolha o CSV de peso original após extrair o pacote. Uma planilha salva por outro programa pode ter mudado as datas ou os cabeçalhos. |

Apagar um registro no Flamingo altera apenas a cópia local. A importação não escreve nem exclui dados no Samsung Health ou no Health Connect.

## Como testar

Execute `./gradlew :app:testDebugUnitTest --tests 'br.com.thiagojose.flamingo.health.*'` ou use `.\gradlew.bat` no Windows. Os testes usam leituras e arquivos sintéticos, inclusive permissões parciais, revogação durante a paginação, datas em fusos diferentes e CSV malformado.

Para validar em aparelho real, confira uma pesagem conhecida no Samsung Health, autorize apenas o peso e sincronize. Depois autorize a gordura, sincronize novamente e confira se ambos aparecem no mesmo dia. Verifique se o registro manual está preservado. Revogue a permissão e confirme que a pesagem manual permanece disponível. Esse roteiro depende de um telefone configurado com Samsung Health e medições disponíveis.
