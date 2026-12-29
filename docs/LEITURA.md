# Ler as medidas de um dia

O Flamingo pode preencher o formulário a partir do texto de uma medição do Samsung Health. A leitura funciona no próprio celular e não precisa de CSV.

1. No Samsung Health, abra a composição corporal do dia. Se o Galaxy oferecer a [Seleção IA](https://www.samsung.com/br/support/mobile-devices/how-to-use-ai-select-on-your-galaxy-phone-and-tablet/), selecione só os resultados e escolha **Texto → Copiar**. Inclua o nome de cada medida, o valor e a unidade.
2. No Flamingo, abra a pesagem da mesma data. Em **Composição corporal**, toque em **Ler medidas** e depois em **Colar**.
3. Confira a data no topo e compare a prévia com o original. Corrija leituras imprecisas ou apague os valores que quiser ignorar. **Cancelar** descarta a prévia.
4. Toque em **Preencher** para voltar ao formulário. Complete o peso se for uma nova pesagem e confira tudo antes de tocar em **Salvar registro**.

O leitor preserva os campos preenchidos e as medidas removidas de um registro salvo. Se você digitou um novo valor e o apagou no rascunho, use **Incluir na prévia** para voltar a receber uma sugestão nesse campo. As medidas confirmadas entram como registros manuais na data escolhida no formulário.

Quando a colagem falha, **Preencher** fica desativado. Cole novamente ou toque em **Retomar leitura anterior** para recuperar a prévia com suas correções. Alterar o texto de origem gera outra prévia.

## Exemplo com dados fictícios

```text
Peso 78,25 kg
Músculo esquelético 32,9 kg
Gordura corporal 20 %
Água corporal 42,1 L
```

## O que o Flamingo reconhece

- Rótulos em português ou inglês, com vírgula ou ponto e até duas casas decimais. O nome, o valor e a unidade podem vir em linhas consecutivas.
- Peso, músculo esquelético, água corporal e massa magra em kg. Para água corporal em litros, a prévia indica a aproximação de 1 kg por litro.
- Gordura corporal em %. O app ignora gordura em kg e percentuais de músculo ou água. Músculo esquelético e massa magra precisam ter seus próprios rótulos.
- A leitura ignora valores sem identificação, sinais de variação, unidades incompatíveis e zeros. Ela para ao encontrar uma seção de histórico, metas ou variações. Se aparecerem dois resultados diferentes para um mesmo campo, selecione uma única medição.
- Datas completas no formato dia/mês/ano ou ano-mês-dia devem coincidir com o registro. A ordem mês/dia/ano só é reconhecida quando o dia passa de 12.
- Cabeçalhos curtos como `26/03` e `26/03 às 07:40` precisam coincidir com o dia e o mês do registro. Uma fração isolada como `1/2` não identifica uma data. Confira sempre o ano e, se possível, inclua a data completa.

A organização da tela e a seleção de texto podem variar conforme o aparelho e a versão do Samsung Health. Se faltar uma medida na prévia, preencha o campo diretamente no editor. Consulte as [orientações da Samsung sobre composição corporal](https://www.samsung.com/br/support/mobile-devices/meca-sua-composicao-corporal-com-a-serie-galaxy-watch/).

## Privacidade

O botão **Colar** solicita apenas o texto copiado. O Flamingo não monitora a área de transferência nem grava o texto de origem no diário. O conteúdo copiado pode continuar no histórico da área de transferência do aparelho. Remova-o por lá se desejar.
