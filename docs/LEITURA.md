# Ler as medidas de um dia

Se músculo ou água não aparecerem pelo Health Connect, o Flamingo pode preencher o formulário a partir de uma captura ou do texto de uma medição do Samsung Health. A leitura funciona no próprio celular, sem exportação de CSV.

1. No Samsung Health, abra a composição corporal do dia. Faça uma captura da área de resultados com os nomes, números e unidades. Se possível, recorte gráficos, metas e variações. Se preferir, use a [Seleção IA do Galaxy](https://www.samsung.com/br/support/mobile-devices/how-to-use-ai-select-on-your-galaxy-phone-and-tablet/) e escolha **Texto → Copiar**.
2. Na barra de ferramentas da captura ou na Galeria, abra **Compartilhar → Flamingo**. Escolha só uma imagem. O Flamingo abre **Conferir medidas** para o dia de hoje. No primeiro uso, conclua as boas-vindas para chegar à prévia.
3. Confira a data no topo e compare a prévia com o original. Corrija leituras imprecisas ou apague os valores que quiser ignorar. **Cancelar** descarta a prévia.
4. Toque em **Preencher** para voltar ao formulário. Complete o peso se for uma nova pesagem e confira tudo antes de tocar em **Salvar registro**.

Se estiver editando um registro ou conferindo uma importação, conclua ou cancele essa operação e depois compartilhe de novo. O app preserva o que já estava aberto. Para ler uma imagem **dentro de uma pesagem**, inclusive de outro dia, selecione a data correta e use **Composição corporal → Ler medidas**. Você também pode abrir **Ajustes → Samsung Health → Ler medidas de hoje** e tocar em **Escolher captura de tela** ou **Colar**.

O leitor preserva os campos preenchidos e as medidas removidas de um registro salvo. Se você digitou um novo valor e o apagou no rascunho, use **Incluir na prévia** para voltar a receber uma sugestão nesse campo. As medidas confirmadas entram como registros manuais na data escolhida no formulário.

Confira principalmente as vírgulas decimais, percentuais, unidades e a data. O reconhecimento de imagem pode interpretar um dígito errado. Se necessário, ajuste o texto antes de revisar os campos. A análise de uma captura é uma ação pontual e não ativa a sincronização automática.

Durante a leitura da captura, aguarde ou toque em **Cancelar**. O app espera até 15 segundos pela entrega do arquivo. O reconhecimento do texto pode levar mais algum tempo. Quando a leitura da imagem ou a colagem falha, **Preencher** fica desativado. Tente novamente ou toque em **Retomar leitura anterior** para recuperar a prévia com suas correções. Alterar o texto de origem gera outra prévia.

Você pode girar a tela durante a leitura ou a revisão. O Flamingo mantém a prévia em memória enquanto a janela está aberta. Ao cancelar ou aceitar, ela é descartada. Se o Android encerrar o app, envie a imagem novamente.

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
- Datas completas reconhecidas devem coincidir com o registro. O leitor confere dia/mês/ano, ano-mês-dia e o mês em português por extenso ou abreviado na mesma linha, como `9 de novembro de 2026` ou `9 nov 2026`. A ordem mês/dia/ano só é reconhecida quando o dia passa de 12.
- Cabeçalhos curtos como `26/03`, `26/03 às 07:40` e `9 de nov.` precisam coincidir com o dia e o mês do registro. Uma fração isolada como `1/2` não identifica uma data. Confira sempre o ano e, se possível, inclua a data completa.

A organização da tela e a seleção de texto podem variar conforme o aparelho e a versão do Samsung Health. Se faltar uma medida na prévia, preencha o campo diretamente no editor. Consulte as [orientações da Samsung sobre composição corporal](https://www.samsung.com/br/support/mobile-devices/meca-sua-composicao-corporal-com-a-serie-galaxy-watch/).

## Privacidade

O [seletor de fotos do Android](https://developer.android.com/training/data-storage/shared/photopicker) dá acesso à imagem escolhida. Em **Compartilhar**, o Android concede acesso temporário à imagem enviada. O Flamingo lê seus pixels em memória com o [Tesseract](CREDITOS.md), sem enviar ou manter uma cópia da captura. A imagem original continua na galeria e pode participar da sincronização de fotos que você configurou. Os formatos aceitos são PNG, JPEG e WebP estático, com até 12 MiB e 16 megapixels. Para uma captura longa, recorte a parte que contém a composição.

O botão **Colar** solicita apenas o texto copiado. O Flamingo não monitora a área de transferência nem grava o texto de origem no diário. O conteúdo copiado pode continuar no histórico da área de transferência do aparelho. Remova-o por lá se desejar.
