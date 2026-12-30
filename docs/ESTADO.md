# Estado do Flamingo

| Campo | Registro |
| --- | --- |
| Objetivo | Diário corporal Android para registro matinal, comparação por data, altura, IMC, composição, integração com Galaxy Watch e lembretes locais. |
| Distribuição | Série 1.1. Consulte a [última versão publicada](https://github.com/thiagojosetj/flamingo-android/releases/latest), o [workflow da main](https://github.com/thiagojosetj/flamingo-android/actions/workflows/android.yml?query=branch%3Amain) e o [guia de instalação](INSTALACAO.md). A tag da release identifica a revisão exata do APK. |
| Samsung Health | O APK público sincroniza ao abrir pelo [Health Connect](SAMSUNG.md). Para completar campos ausentes, envie uma captura por [Compartilhar → Flamingo](LEITURA.md) ou cole o texto. A prévia é local e requer confirmação. |
| Atualizações | A [atualização do próprio APK](ATUALIZACOES.md) requer consentimento, autorização do sistema e uma versão pública compatível. A verificação ao abrir e o download manual continuam independentes. |
| Rastreabilidade | [Marco 1.1](https://github.com/thiagojosetj/flamingo-android/milestone/2), [integração direta](https://github.com/thiagojosetj/flamingo-android/issues/19), [leitor local](https://github.com/thiagojosetj/flamingo-android/issues/20), [compartilhamento](https://github.com/thiagojosetj/flamingo-android/issues/31), [consulta de versões](https://github.com/thiagojosetj/flamingo-android/issues/21), [distribuição](https://github.com/thiagojosetj/flamingo-android/issues/22) e [instalação automática](https://github.com/thiagojosetj/flamingo-android/issues/28). |
| Validação | Confira a CI da tag, os relatórios anexados aos PRs e o [histórico de validação](VALIDACAO.md). O guia de [release](RELEASE.md) inclui os testes locais de assinatura e das regras de atualização. |
| Dependências externas | A [variante com SDK direto](SAMSUNG-DIRETO.md) precisa do AAR licenciado e de autorização da Samsung para distribuição. O [aceite físico no Galaxy S24+ e Galaxy Watch](https://github.com/thiagojosetj/flamingo-android/issues/16) continua separado dos testes em emulador. |

## Prompt para o próximo chat

> Retome o Flamingo em thiagojosetj/flamingo-android. Confira as instruções locais, docs/ESTADO.md, a main, a CI e a última release. Consulte #19 e #16. Confira o estado da parceria com a Samsung antes de iniciar outro pedido. Com o AAR licenciado, valide o adaptador conforme docs/SAMSUNG-DIRETO.md. Em um Galaxy autorizado, confira músculo esquelético, gordura e água ao abrir após uma medição do relógio e uma pesagem posterior sem composição. Verifique o peso manual, as permissões, a atualização sem desinstalar e a prévia de uma captura compartilhada pela One UI. Mantenha a biblioteca fora do Git. Registre somente versões e resultados sem dados pessoais. Vincule eventuais correções a issues e PRs revisados.
