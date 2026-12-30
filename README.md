# GoDest

Aplicativo Android de navegação GPS automotiva, open-source. Interface mínima em Jetpack Compose e Material 3, pensada para uso no carro e não para parecer um painel genérico.

Este repositório está na etapa de fundação. O app abre na tela inicial com a identidade GoDest e permite alternar o tema entre sistema, claro e escuro. Mapa, roteamento, localização e voz ainda não foram integrados. As decisões dessas etapas estão registradas no `AGENTS.md`.

## Stack

- Kotlin
- Jetpack Compose com Material 3
- Gradle com Kotlin DSL e catálogo de versões (`gradle/libs.versions.toml`)
- Android SDK 37, mínimo Android 8.0 (API 26)
- Namespace e application ID: `br.com.godest`

## Estrutura

```
app/src/main/java/br/com/godest/
  MainActivity.kt                  Ponto de entrada, tema e navegação
  ui/theme/                        Tema Material 3 e preferência de aparência
  ui/navigation/                   NavHost e rotas (mapa, ajustes)
  ui/map/                          Tela inicial do app
  ui/settings/                     Ajustes de aparência
app/src/main/res/
  drawable-nodpi/logo_godest.png   Símbolo GoDest usado na tela inicial
  mipmap-*/ic_launcher_foreground  Ícone do app, derivado de logos/simbolo.png
logos/                             Arquivos originais da identidade visual
```

Os originais em `logos/` ficam no repositório como fonte da marca. O símbolo usado no app e no ícone é derivado de `logos/simbolo.png`, com transparência, para acompanhar o tema claro ou escuro.

## Requisitos

- Android Studio atual, com o SDK Platform 37 instalado
- JDK 17 ou superior (o Android Studio usa o JDK embutido)
- Nenhuma conta, chave de API ou serviço pago

O projeto não declara permissões nesta etapa. `INTERNET` e localização só entram quando o mapa e a busca por posição forem integrados, porque ainda não há nada no app que precise delas.

## Compilar

Abra a pasta do projeto no Android Studio e aguarde o Gradle Sync. Para compilar pela linha de comando:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

O APK de debug sai em `app/build/outputs/apk/debug/`.

## Tema

O padrão é seguir o tema do sistema. Em Ajustes é possível fixar o tema claro ou o escuro. A preferência fica salva no aparelho e vale nas próximas aberturas.

## Próximas etapas

Mapa com MapLibre Native sobre dados OpenStreetMap, roteamento com Valhalla e voz com Piper versão Faber Medium em português brasileiro. Nada disso está implementado ainda, e nenhum dado fictício entra no lugar enquanto não estiver integrado de verdade.

Consulte o `AGENTS.md` para as convenções e decisões permanentes do projeto.
