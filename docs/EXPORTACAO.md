# Cópia local das medidas

Use a exportação do Flamingo para guardar suas medidas ou transferi-las para outro aparelho. Escolha uma pasta privada e confira o destino no seletor do Android. **O CSV contém dados de saúde em texto simples.** Quem tiver acesso ao arquivo poderá lê-los. Não envie cópias reais para issues, relatórios de erro ou repositórios públicos.

O arquivo contém apenas datas, peso, gordura, músculo esquelético, água e massa magra. Altura, metas, preferências, lembretes, identificadores e fontes das leituras ficam de fora. Apagar o diário no app preserva as cópias que você salvou em outros locais.

## Restaurar

Selecione o CSV original gerado pelo Flamingo. Se precisar consultar a planilha, abra uma cópia para evitar que o editor altere as datas ou a precisão dos números. Para arquivos do Samsung Health, siga o [guia de integração da Samsung](SAMSUNG.md).

O Flamingo verifica o arquivo inteiro antes da restauração. Se encontrar um formato inválido, uma data repetida ou uma medida fora dos [limites aceitos](METRICAS.md), o app recusa o arquivo inteiro. O aviso de erro não reproduz o conteúdo das linhas.

Uma cópia válida acrescenta os dias ausentes e preenche somente campos vazios. Por exemplo, se o diário já tem o peso de um dia e a cópia traz um peso diferente e a quantidade de água, o peso do diário é preservado. Se a quantidade de água exceder esse peso, o app ignora a combinação incompatível daquele dia. Restaurar o mesmo arquivo duas vezes mantém um único registro por dia.

## Formato

Exemplo com dados fictícios. Na primeira linha de medidas, o peso está ausente e o percentual de gordura foi informado.

```csv
Data;Peso (kg);Gordura (%);Músculo esquelético (kg);Água (kg);Massa magra (kg)
2024-02-29;;18,5;;41,01;
2024-03-01;72,3456789;17,5;32,02;41,5;59,684321
```

- Codificação UTF-8, seis colunas na ordem acima e ponto e vírgula como separador.
- Datas locais em ordem crescente no formato `AAAA-MM-DD`. Cada data aparece uma única vez. A restauração aceita de 1º de janeiro de 1900 até hoje.
- Se uma viagem fizer o calendário voltar um dia, a exportação preserva a data original das medições. Para restaurar o arquivo, aguarde o calendário local alcançar a última data.
- Valores decimais usam vírgula. A exportação preserva a precisão das medidas armazenadas e dispensa arredondamentos de tela. Um campo vazio representa ausência e um zero representa um valor informado.
- A escrita usa CRLF. A leitura aceita CRLF ou LF, com ou sem quebra final e com ou sem marca BOM no início do arquivo.
- Cada linha deve conter pelo menos uma medida. Apenas o cabeçalho representa um diário vazio. Aspas, fórmulas, sinais, separadores de milhares e colunas adicionais são recusados.
- A leitura limita cada linha a 2.048 caracteres e o arquivo a 100.000 registros.

## Verificação

Execute `./gradlew :core:test --tests '*DiaryCsvTest'` ou `.\gradlew.bat :core:test --tests '*DiaryCsvTest'` no Windows. Para verificar a integração, use um perfil de teste com dados fictícios.

1. Exporte um dia completo e outro só com composição corporal. Confira o cabeçalho e os campos vazios.
2. Restaure em um diário com um peso diferente para uma das datas. Verifique que o peso local foi mantido e os campos vazios compatíveis foram preenchidos.
3. Restaure outra vez. Confirme que o histórico permaneceu igual.
4. Duplique uma linha no fim de uma cópia do CSV e tente restaurá-la. Verifique que o arquivo é recusado e o diário permanece intacto.
