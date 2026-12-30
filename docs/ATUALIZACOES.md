# Atualizações no Galaxy S24+

O Flamingo é distribuído pelo [GitHub Releases](https://github.com/thiagojosetj/flamingo-android/releases/latest). A primeira instalação é manual. A partir da série 1.1, abra **Ajustes → Atualizações** e escolha como receber as próximas versões.

## Atualizar com o diário fechado

1. No APK oficial, toque em **Atualizar automaticamente**. Confira as condições e escolha **Ativar** se quiser permitir que o próprio Flamingo baixe e instale suas próximas versões.
2. Toque em **Abrir configurações**. Se o Android oferecer a permissão **Instalar apps desconhecidos**, confira se a tela é do **Flamingo** e autorize essa fonte somente se confiar nela. É uma autorização de instalação separada das permissões de saúde e das concedidas ao navegador.
3. Volte ao Flamingo. A tela mostra se o aparelho aguarda o próximo horário ou se a permissão ainda está pendente. Feche ou salve o formulário quando terminar de registrar o peso.
4. Para parar, desligue **Atualizar automaticamente**. Para revogar também a permissão do sistema, pesquise **Instalar apps desconhecidos** nos Ajustes do Android, selecione **Flamingo** e remova a autorização.

Por padrão, o app não agenda consultas. Quando habilitado, o Android agenda uma tentativa aproximadamente a cada seis horas, com o celular ocioso e em rede não tarifada, como o Wi-Fi de casa. Uma pesagem aberta, uma importação em revisão, a economia de bateria ou as regras de rede podem adiar a operação. O sistema pode exigir confirmação a cada instalação. Se isso acontecer, use a opção manual abaixo.

A opção de instalação automática vale para o APK público do GitHub no Android 12 ou posterior. A [API do instalador Android](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction%28int%29) estabelece condições para atualizar o próprio pacote. O [Bloqueador automático da One UI](https://www.samsung.com/br/support/mobile-devices/proteja-seu-dispositivo-galaxy-com-a-nova-funcao-auto-blocker/) pode impedir instalações externas, inclusive atualizações. Respeite as proteções e as regras do aparelho.

## Conferir na hora ou receber um aviso

- **Verificar agora** consulta a última publicação estável. Quando houver uma nova versão, toque em **Baixar APK**, abra o arquivo pelo celular e escolha **Atualizar** no Android.
- **Verificar ao abrir** é uma opção independente. Ela consulta a versão no máximo uma vez por dia quando o app é aberto e mostra um aviso em **Hoje**. Pode ser usada sem permitir instalações pelo Flamingo.
- Quem já usa o [Obtainium](https://wiki.obtainium.imranr.dev/app_tracking/) pode usar **Abrir no Obtainium** ou cadastrar [o repositório](https://github.com/thiagojosetj/flamingo-android) no aplicativo. Prefira usar um único instalador automático.

O painel superior mostra a versão instalada e o resultado da consulta em primeiro plano. A seção **Atualizar automaticamente** informa o andamento do instalador. Se uma nova versão aparecer entre duas verificações automáticas, você pode esperar a próxima tentativa ou tocar em **Baixar APK**.

Mantenha o aplicativo instalado para preservar seus dados e lembretes. Vale guardar uma [cópia das medidas](EXPORTACAO.md) em lugar privado antes de atualizar.

## Se a atualização não terminar

| Aviso | O que fazer |
| --- | --- |
| O Android pediu confirmação | Toque em **Verificar agora** ou, se a consulta falhou, em **Tentar novamente**. Selecione **Baixar APK** e confirme a versão no instalador do Android. O app não repete sozinho o download dessa versão. |
| Instalação interrompida ou recusada | Confira os avisos do Android e do Play Protect. Se houver um bloqueio, respeite a orientação do aparelho. Uma falha transitória permite nova tentativa no próximo horário. |
| Não foi possível concluir a atualização | Confira se a internet está funcionando e se há espaço livre. Toque em **Verificar agora** para consultar a publicação. |

Se a versão instalada já for a mais recente, a confirmação da instalação pode aparecer só ao reabrir o app. O [teste da atualização automática no Android 17](https://github.com/thiagojosetj/flamingo-android/issues/28#issuecomment-8193705238) registra uma interrupção e a tentativa seguinte.

## O que é verificado

O app consulta uma URL fixa da API pública do GitHub. Considera somente uma release estável com um único APK, nome esperado e endereço correspondente à versão do repositório. O download automático é temporário e privado. O instalador confere o tamanho e o SHA-256, o pacote Android, o certificado de distribuição e a progressão da versão e do código. Se a atualização introduzir novas permissões ou não passar nas verificações, confira a publicação antes de considerar a instalação manual.

O Flamingo não envia o conteúdo do diário. Veja [Privacidade](PRIVACIDADE.md) e [como a main gera uma versão](RELEASE.md).
