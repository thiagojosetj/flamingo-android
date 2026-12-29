# Flamingo

Diário de peso e composição corporal para Android. Feito em Kotlin e Jetpack Compose, com armazenamento local, comparações por data, integração opcional com o Samsung Health e lembretes de rotina.

Acompanhe as [entregas do projeto](https://github.com/thiagojosetj/flamingo-android/issues) e as [revisões](https://github.com/thiagojosetj/flamingo-android/pulls).

## Desenvolvimento

Use JDK 21, Android SDK 37.1 e Build Tools 36.0.0. Defina `ANDROID_HOME` ou `sdk.dir` em `local.properties`. No Windows, use `.\gradlew.bat` no lugar de `./gradlew`.

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

O módulo `:core` concentra as regras em Kotlin/JVM. O módulo `:app` integra Android, armazenamento, notificações, sensores de saúde compartilhados e interface.

## Privacidade

Use apenas dados fictícios em testes, capturas, descrições de issues e pull requests. O aplicativo é um diário pessoal de bem-estar. A leitura das medidas é informativa e não substitui avaliação profissional.
