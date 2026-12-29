# Estado do Flamingo

| Campo | Registro |
| --- | --- |
| Objetivo | Diário corporal Android em português com registro matinal, comparação por datas, altura e IMC, composição, integração Samsung e avisos diários. Distribuição por APK assinado. |
| Referência | 29/12/2026. Código do app em [`7dacfff`](https://github.com/thiagojosetj/flamingo-android/commit/7dacfffdc02390044addfc150df4b85029d9afc4) na `main`. A [release v1.0.0](https://github.com/thiagojosetj/flamingo-android/releases/tag/v1.0.0) identifica a revisão de distribuição. |
| Entrega | Os módulos `:core` e `:app` e os scripts de verificação, assinatura e instalação estão documentados no [README](../README.md) e no [guia de release](RELEASE.md). |
| Evidência | [Validação](VALIDACAO.md) com 100 testes JVM, 40 instrumentados em dois sistemas, lint, R8, verificação do pacote e fluxos manuais em emulador. Consulte o [CI da main](https://github.com/thiagojosetj/flamingo-android/actions/workflows/android.yml?query=branch%3Amain). |
| Pendência externa | [#16](https://github.com/thiagojosetj/flamingo-android/issues/16) acompanha o aceite físico na One UI e o compartilhamento real do Galaxy Watch. APK independente, sem publicação em loja. Não houve teste com dispositivo físico. |
| Retomada | Com um aparelho de teste disponível, conferir os passos da #16. Registrar somente resultados e versões. Se houver falha reproduzível, vinculá-la a uma issue e validar a correção em um PR antes de integrar. |

## Prompt para o próximo chat

> Retome o Flamingo no repositório thiagojosetj/flamingo-android. Leia as instruções locais e docs/ESTADO.md. Confira o Git, a release mais recente e a issue #16. Se o Galaxy estiver disponível para teste, valide instalação, permissões, campos do Health Connect e avisos em repouso. Preserve o diário pessoal e registre evidências sem dados de saúde.
