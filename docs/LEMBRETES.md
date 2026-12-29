# Lembretes diários

O Flamingo oferece quatro horários independentes no relógio local do celular. Todos começam desligados. Você pode mudar cada horário ou desligar um deles sem afetar os demais.

| Lembrete | Horário inicial | Ao tocar no aviso |
| --- | --- | --- |
| Pesagem | 07h00 | Abrir o registro de peso |
| Café da manhã | 08h00 | Abrir o app |
| Almoço | 12h30 | Abrir o app |
| Jantar | 19h00 | Abrir o app |

Se o diário já contém um peso de hoje, o Flamingo dispensa o aviso de pesagem do dia e remove o que estiver na área de notificações. O lembrete de amanhã continua ativo. Se você excluir a pesagem antes do horário, o aviso de hoje volta à agenda. Depois do horário, o próximo aviso será amanhã. A prévia de teste e os lembretes de refeições continuam independentes.

No Android 13 ou mais recente, conceda a [permissão de notificações](https://developer.android.com/develop/ui/compose/notifications/notification-permission) quando decidir usar os lembretes. O registro de peso continua disponível se você negar a permissão. O Android também permite silenciar [categorias de notificações](https://developer.android.com/develop/ui/compose/notifications/channels) separadamente. O Flamingo usa uma para pesagem e outra para alimentação.

Os avisos de alimentação trazem sugestões gerais, como incluir uma fruta no café da manhã ou reservar tempo para comer com calma. A referência é o [Guia Alimentar para a População Brasileira, do Ministério da Saúde](https://bvsms.saude.gov.br/bvs/publicacoes/guia_alimentar_populacao_brasileira_versao_resumida.pdf#page=46).

## Horários e privacidade

O agendamento usa [alarmes inexatos](https://developer.android.com/develop/background-work/services/alarms). O Android pode atrasar a entrega, principalmente quando há restrições de bateria. O horário indica a partir de quando o aviso pode chegar. Com mais de duas horas de atraso, o app descarta o aviso daquela ocasião e mantém a agenda. Isso evita, por exemplo, um lembrete de café da manhã na hora do almoço.

O app recalcula o próximo horário pelo calendário do aparelho após cada disparo, [reinício ou mudança de hora e fuso](https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions), ao ser atualizado e quando é aberto. Se o Android interromper o app por uma parada forçada, abra o Flamingo novamente para restaurar a agenda.

Se o celular ficou desligado por um dia e foi ligado às 07h05, um lembrete ativo das 07h ainda pode chegar naquela manhã. Os avisos vencidos de dias anteriores não se acumulam. Uma mudança de horário vale para a próxima ocorrência futura.

Os lembretes usam preferências privadas no dispositivo. Elas guardam os horários, o estado ligado ou desligado, o instante previsto, a data já atendida e a data da dispensa de pesagem. O agendador recebe apenas a informação de que há ou não pesagem hoje. Nenhuma notificação contém valores de peso, altura ou dados do relógio. Para aparelhos configurados para ocultar conteúdo privado, o Flamingo fornece uma [versão genérica do aviso](https://developer.android.com/develop/ui/compose/notifications/create-notification).

## Verificação

Execute `./gradlew :app:testDebugUnitTest --tests '*DailyScheduleTest'` ou `.\gradlew.bat :app:testDebugUnitTest --tests '*DailyScheduleTest'` no Windows. A suíte cobre os quatro horários, atrasos, cancelamento, troca de fuso e mudanças de horário de verão.

Em um aparelho de teste, valide também os seguintes casos.

1. Negue a permissão. Confirme que ainda é possível usar o diário e que o teste de notificação não indica envio.
2. Autorize as notificações e teste a pesagem. Toque no aviso com o app aberto e depois com ele fechado. Confira se o registro de peso abre sem duplicar telas.
3. Ligue pesagem e almoço. Faça o teste com o aplicativo em segundo plano. Verifique se o alerta nunca aparece antes da hora e se o aviso seguinte fica programado.
4. Silencie apenas a categoria de alimentação nas configurações do aparelho. Confira se a pesagem continua disponível.
5. Altere o fuso, reinicie o aparelho e desbloqueie a tela. Confira os horários locais. Desligue uma opção e confirme que seu alarme e os avisos correspondentes desaparecem.
6. Salve um peso para hoje antes do horário do aviso. Reabra o app e confira que a pesagem está agendada para amanhã. Apague o registro antes do horário e confira que a agenda voltou para hoje. Repita o teste depois do horário e confirme que o próximo aviso permanece para amanhã.
7. Apague os dados pelo app e verifique que a agenda voltou ao estado inicial, sem alarmes ou notificações pendentes.
