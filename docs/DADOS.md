# Diário local e importações

O Flamingo guarda uma entrada por data local em uma base SQLite privada do aplicativo.
Cada valor de peso, gordura, músculo esquelético, água ou massa magra tem uma origem própria.
A altura fica no perfil. Uma medição de composição sem peso também pode entrar no diário.
As [regras das métricas](METRICAS.md) detalham as unidades, a validação e os cálculos.

## Edição e importação no mesmo dia

Ao corrigir um campo, o app preserva a precisão e a origem dos demais, inclusive se uma
sincronização terminou enquanto o formulário estava aberto. Apagar um campo remove também
sua origem e abre espaço para uma importação futura. Para remover todos os valores de um
dia, use a exclusão do registro.

| Origem do valor recebido | O que pode alterar |
| --- | --- |
| Edição manual ou leitura de captura e texto confirmada no editor | Apenas os campos que a pessoa editou. |
| Samsung Health via Health Connect | Campos vazios, backups, CSV e valores do Health Connect. Preserva edições manuais e leituras diretas. |
| Samsung Health via SDK em compilação autorizada | Campos vazios e valores importados. Preserva edições manuais. |
| CSV do Samsung Health | Valores de um CSV anterior, valores de backup e campos vazios. |
| Backup do Flamingo | Apenas campos vazios, mesmo quando o valor existente veio de outro backup. |

Por exemplo, uma pesagem manual de 80,2 kg continua valendo ao importar uma leitura de 80,5 kg
com gordura de 18%. O diário associa a gordura à origem importada e mantém o peso manual.
Se as duas fontes juntas produzirem uma medida impossível, como massa magra maior que o
peso preservado, o app rejeita a alteração daquele dia e mantém o registro anterior.

## Prévia e confirmação

O armazenamento aceita datas de 1º de janeiro de 1900 até hoje. Verifica a data, a presença de
ao menos uma medida e a validade de cada registro. A prévia calcula o relatório sem gravar
medições. Ao confirmar, o app repete o cálculo dentro de uma única transação com os dados
atuais. O resultado pode mudar se houve uma edição depois da prévia.

- **Inseridos** contam novas datas, inclusive restaurações explícitas de dias excluídos.
- **Atualizados** contam datas existentes em que algum valor ou sua origem mudou.
- **Sem alteração** inclui valores idênticos ou protegidos, dias excluídos ignorados na
  sincronização automática e linhas adicionais consolidadas na mesma data.
- **Rejeitados** incluem entradas inválidas e combinações que falharam na verificação final.

O armazenamento consolida datas repetidas por campo. Em um lote da Samsung vale o último
valor válido de cada campo. Em um lote de backup vale o primeiro. Assim, repetir o mesmo
lote mantém os valores e as origens. Um erro na escrita do SQLite desfaz todas as gravações
da transação, incluindo as que ocorreram antes do erro.

## Exclusão e privacidade

Ao excluir um dia, o app apaga suas medidas e origens e mantém somente a data no banco.
Esse marcador impede que a sincronização automática traga os dados de volta. Uma importação
confirmada pela pessoa ou uma nova edição manual pode recriar a entrada. Limpar o diário
remove também os marcadores. A sincronização automática deve ser desligada antes dessa
limpeza. As ações locais preservam os dados no Samsung Health e os arquivos já exportados.

O [manifesto](../app/src/main/AndroidManifest.xml) desabilita o backup automático e as
[regras de extração](../app/src/main/res/xml/data_extraction_rules.xml) excluem o banco
e as preferências da cópia na nuvem e da transferência entre dispositivos Android.
O armazenamento usa a proteção do sistema Android, sem senha de banco adicional.
O código solicita a opção [secure_delete do SQLite](https://www.sqlite.org/pragma.html#pragma_secure_delete)
para reduzir resíduos nas tabelas. Isso não garante o apagamento físico de todas as cópias
em memória flash. Guarde eventuais arquivos exportados em um local de confiança.

## Verificação técnica

O [código de armazenamento](../app/src/main/java/br/com/thiagojose/flamingo/data)
usa `SQLiteOpenHelper` com esquema na versão 1, data local persistida em dias desde
1970 e colunas pareadas de valor e origem. Alterações futuras no esquema precisam de
migração explícita. Os parâmetros de gravação usam `ContentValues` e as consultas por
data usam argumentos vinculados. A camada de dados não envia telemetria nem registra
medidas em logs.

Execute `./gradlew :app:testDebugUnitTest --tests '*DiaryMergeTest'` para validar os
conflitos entre fontes. Com um emulador disponível, execute
`./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=br.com.thiagojose.flamingo.data.DiaryStoreTest`.
Esses testes usam bases em memória ou arquivos descartáveis com nomes exclusivos e
dados fictícios. Eles verificam a persistência entre aberturas, a exclusão, a prévia,
a revalidação e a reversão de um lote em caso de falha.
