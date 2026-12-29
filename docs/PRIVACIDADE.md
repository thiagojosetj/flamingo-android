# Privacidade no Flamingo

O diário funciona sem conta, conexão com a internet ou anúncios. O Flamingo calcula o IMC e as tendências no celular, sem enviar medidas a servidores.

## O que fica no celular

O app guarda em espaço privado as medidas com data e origem, o perfil, as preferências, os lembretes e o horário da última consulta ao Health Connect. Altura e meta são opcionais. O backup automático pelo Android fica desativado. O histórico permanece até você apagá-lo ou desinstalar o app.

## Samsung Health e permissões

A conexão é opcional. Você escolhe se libera a leitura de peso, gordura corporal, água corporal e massa magra. Com o app aberto, o Flamingo consulta pelo Health Connect só o que o Samsung Health compartilhou nos **últimos 30 dias**. Para músculo esquelético, use o [leitor local](LEITURA.md), a entrada manual ou o CSV de peso da Samsung. A [integração direta](SAMSUNG-DIRETO.md) exige uma compilação separada e autorização da Samsung.

**Sincronizar agora** mostra uma prévia. **Sincronizar ao abrir** importa sem prévia ao ativar a opção e ao voltar ao app. Ambas preservam os valores digitados e os registros originais.

Revogue o acesso em **Health Connect → Permissões de apps → Flamingo**. Isso interrompe novas leituras e mantém as cópias já importadas.

## Atualizações pelo GitHub

Em **Ajustes → Atualizações**, **Verificar agora** consulta a [última versão pública do Flamingo](https://api.github.com/repos/thiagojosetj/flamingo-android/releases/latest). **Verificar ao abrir** começa desligado. Ao ativar a opção e ao voltar ao app, o Flamingo faz a consulta se já passaram 24 horas desde a última tentativa ou se ainda não houve consulta. Você pode desligar a opção a qualquer momento e continuar verificando manualmente.

A permissão de internet permite essa consulta por HTTPS. O GitHub recebe o endereço IP da conexão e cabeçalhos técnicos comuns, incluindo o nome do aplicativo. O Flamingo não envia medidas, perfil, identificadores do aparelho, tokens ou a versão instalada. A comparação acontece no celular. O app guarda em espaço privado a opção de verificação, a hora da tentativa e os dados públicos da versão encontrada, como tamanho e soma de verificação do APK quando disponível.

Se você desligar **Verificar ao abrir**, o Flamingo cancela a consulta automática em andamento. Ao sair da última janela ativa ou apagar os dados, ele também cancela consultas manuais. O app aguarda uma resposta por até 20 segundos. Você pode tentar de novo na mesma tela.

Ao tocar em **Baixar APK**, você pede ao Android para abrir o link no navegador ou no aplicativo associado ao GitHub. Se nenhum app abrir o endereço, você poderá copiá-lo. O Android controla a instalação. O atalho opcional para o Obtainium compartilha o endereço público do repositório com ele. O navegador e os demais aplicativos têm configurações próprias.

### Instalação automática opcional

**Atualizar automaticamente** começa desligado e exige consentimento separado. A permissão especial do Android para instalar apps de fontes externas confere capacidade de instalação à fonte autorizada. O Flamingo restringe seu uso ao próprio pacote com o certificado da distribuição. Ele não solicita acesso privilegiado de instalação, leitura da lista de aplicativos nem acesso ao armazenamento compartilhado.

Durante a [atualização automática](ATUALIZACOES.md), o sistema verifica as condições de rede e de inatividade. O app pode consultar o GitHub em segundo plano e baixar o APK pelo serviço de distribuição do próprio GitHub. Os servidores recebem o endereço IP e os dados técnicos da requisição, incluindo a versão pública solicitada. O arquivo temporário fica em armazenamento privado. O app guarda o consentimento, a situação da instalação e a versão em processamento. Não há envio de dados de saúde.

Desligar a opção cancela o agendamento. Uma instalação que o Android já recebeu pode terminar. A autorização do sistema é independente e pode ser revogada em **Instalar apps desconhecidos → Flamingo**.

## Arquivos e lembretes

O seletor do Android libera a captura ou o CSV que você escolher. Em **Compartilhar → Flamingo**, o Android concede ao app acesso temporário à imagem enviada. O Flamingo não pede acesso à galeria inteira nem conserva a permissão de leitura do arquivo. O leitor de imagens processa os pixels no próprio celular e não guarda a captura. O app só lê o texto copiado quando você toca em **Colar**. A foto original e o histórico da área de transferência são controlados pelo aparelho. **O CSV exportado contém datas e medidas em texto simples.** Prefira uma pasta privada. Se escolher a nuvem, o serviço poderá receber o arquivo.

Os avisos locais de pesagem e refeições começam desligados e não mostram medidas. Controle-os em **Ajustes → Lembretes**.

## Como apagar

- Em **Evolução**, abra o dia e toque em **Excluir registro**. O diário mantém só a data para impedir a reimportação automática. Uma importação confirmada pode restaurar o dia.
- **Ajustes → Cópias e privacidade → Apagar todos os dados locais** remove o diário, as datas excluídas, o perfil, as preferências e os dados da última verificação de versão. Também desliga os lembretes, a sincronização e as opções de atualização automática. Gerencie arquivos exportados, downloads, o Obtainium e permissões do Android separadamente.

## Contato

Para relatar uma vulnerabilidade, use o [canal privado de segurança do repositório](https://github.com/thiagojosetj/flamingo-android/security/advisories/new). Em relatos de falhas, use exemplos fictícios, sem arquivos, capturas ou registros pessoais.
