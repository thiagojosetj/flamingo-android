# Como o Flamingo calcula as medidas

## Pesagens e comparações

Cada data local pode ter uma pesagem e dados de composição corporal. O resumo considera só
pesos válidos até hoje. Uma leitura de composição sem peso continua disponível no diário,
sem entrar nas médias. O cálculo usa a data local fornecida pelo app e dispensa uma conexão.

| Indicador | Como ler |
| --- | --- |
| Último peso | Pesagem válida mais recente e sua data, mesmo se ocorreu antes de hoje. |
| Variação desde a anterior | Último peso menos a pesagem anterior. A distância em dias usa as duas datas. |
| Variação desde ontem | Peso de hoje menos o de ontem. Fica indisponível se faltar uma das duas pesagens. |
| Média de 7 ou 30 dias | Soma dos pesos no intervalo dividida pelo número de dias com pesagem. Hoje faz parte do intervalo. |
| Variação no período | Último peso menos o primeiro no intervalo. Exige duas datas com pesagem. |

Por exemplo, se houve registros de 70 kg na segunda e 71 kg na quinta da mesma semana,
a variação entre as pesagens é de +1 kg em três dias. Com apenas esses dois registros,
a média semanal é de 70,5 kg. Na quinta, a comparação com ontem fica em branco.

Uma edição substitui o valor do dia. Datas sem pesagem não entram na contagem.
Um sinal positivo ou negativo descreve a direção da mudança, sem julgamento sobre saúde.
Os cálculos usam valores decimais antes do arredondamento para exibição.

## Índice de massa corporal

O IMC divide o peso em quilogramas pela altura em metros ao quadrado.
O app usa a altura atual do perfil e a última pesagem disponível.
Com 70 kg e 175 cm, por exemplo, o resultado é 70 ÷ 1,75² ≈ 22,9 kg/m².

O índice não distingue gordura de massa muscular. A interpretação depende da fase da vida,
inclusive da idade e de uma possível gestação. O Flamingo mostra o número sem classificar
o usuário, definir um peso ideal ou substituir uma avaliação profissional.
Veja a [fórmula do Sisvan](https://bvsms.saude.gov.br/bvs/publicacoes/orientacoes_basicas_sisvan.pdf#page=23),
os [critérios por fase da vida](https://bvsms.saude.gov.br/bvs/publicacoes/matriz_organizacao_cuidados_alimentacao_aps.pdf#page=44)
e as [limitações do IMC](https://www.gov.br/saude/pt-br/acesso-a-informacao/participacao-social/chamamentos-publicos/2024/chamamento-publico-no-2-2024-saps/documento-orientador#page=71)
publicados pelo Ministério da Saúde.

## Composição corporal

- Para converter uma massa de músculo esquelético, água ou massa magra em percentual,
  o app divide essa massa pelo peso do mesmo registro e multiplica por 100.
- Para expressar a gordura em kg, multiplica o peso pelo percentual de gordura e divide por 100.
- Se faltar o peso ou o valor de origem, o cálculo fica indisponível. O app não usa um peso de outra data.
- Massa magra e músculo esquelético são medidas distintas. O app não estima músculo a partir da massa magra.

Com 80 kg de peso, 32 kg de músculo esquelético correspondem a 40% e 44 kg de água a 55%.
Se a gordura for 20%, isso equivale a 16 kg. Esses percentuais se sobrepõem porque
[os músculos também contêm água](https://www.usgs.gov/water-science-school/science/water-you-water-and-human-body).
Somá-los como partes de um único gráfico de pizza distorceria a leitura.

As medidas do relógio são estimativas para acompanhamento pessoal. Consulte a
[orientação da Samsung sobre a bioimpedância](https://www.samsung.com/br/support/mobile-devices/measure-body-composition-heart-rate-stress-blood-oxygen-galaxy-watch/)
para conhecer as precauções, as limitações e os modelos compatíveis.

## Entrada e validação

As faixas abaixo são limites técnicos do Flamingo. Seus extremos não definem metas de saúde.
Digite até quatro algarismos antes do separador e até duas casas decimais, usando vírgula ou ponto.
Por exemplo, use `175` para a altura em centímetros e `72,35` para o peso em kg.
Não inclua unidades, sinais ou separadores de milhares. Valores importados podem ter mais casas decimais.

| Medida | Intervalo aceito, incluindo os extremos |
| --- | --- |
| Altura | 50 a 300 cm |
| Peso | 10 a 1.000 kg |
| Gordura corporal | 0 a 100% |
| Músculo esquelético, água e massa magra | 0 a 1.000 kg por medida, até o peso do registro quando informado |

O componente ausente permanece sem valor. O cálculo diferencia um campo ausente de um zero
explícito válido. Medidas parciais são validadas separadamente para preservar os dados disponíveis.
