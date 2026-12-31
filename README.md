# GoDest

Aplicativo Android de navegação GPS automotiva, open-source. Interface mínima em Jetpack Compose e Material 3, pensada para uso no carro e não para parecer um painel genérico.

O app busca um endereço, calcula a rota de carro, desenha o caminho no mapa, acompanha a posição do aparelho e anuncia as próximas manobras por voz, com as instruções também escritas na tela. A navegação vale com o app em primeiro plano.

## Stack

- Kotlin, Jetpack Compose com Material 3
- MapLibre Native Android com os estilos claro (Positron) e escuro (dark) do OpenFreeMap conforme o tema, sobre dados OpenStreetMap, sem chave de API
- Busca de endereços no Nominatim (OpenStreetMap)
- Roteamento no Valhalla, pela instância pública de demonstração da OSM Deutschland
- Voz Piper pt-BR Faber Medium, executada no aparelho via sherpa-onnx
- Gradle com Kotlin DSL e catálogo de versões (`gradle/libs.versions.toml`)
- Android SDK 37, mínimo Android 8.0 (API 26)
- Namespace e application ID: `br.com.godest`

## Estrutura

```
app/src/main/java/br/com/godest/
  MainActivity.kt                  Ponto de entrada, tema e navegação de telas
  core/geo/                        Ponto geográfico, distâncias e progresso na rota
  core/location/                   Posição do aparelho via LocationManager do Android
  core/search/                     Busca de endereços no Nominatim
  core/routing/                    Rota no Valhalla e tradução das manobras
  core/voice/                      Voz Piper: download do modelo e síntese com sherpa-onnx
  ui/theme/                        Tema Material 3 e preferência de aparência
  ui/navigation/                   NavHost e rotas (mapa, ajustes)
  ui/map/                          Mapa, busca, prévia da rota e navegação guiada
  ui/settings/                     Ajustes de aparência
app/src/main/java/com/k2fsa/sherpa/onnx/
  Tts.kt                           API Kotlin do sherpa-onnx (arquivo upstream, Apache 2.0)
app/src/main/jniLibs/              Bibliotecas nativas do sherpa-onnx (arm64-v8a e x86_64)
app/src/main/res/
  drawable-nodpi/logo_godest.png   Símbolo GoDest usado na tela inicial
  mipmap-*/ic_launcher_foreground  Ícone do app, derivado de logos/simbolo.png
logos/                             Arquivos originais da identidade visual
```

Os originais em `logos/` ficam no repositório como fonte da marca. O símbolo usado no app e no ícone é derivado de `logos/simbolo.png`, com transparência, para acompanhar o tema claro ou escuro.

## Como funciona

1. Você digita o destino. A busca usa o Nominatim e lista endereços reais do OpenStreetMap.
2. Com a sua posição, o app calcula a rota no Valhalla (carro), desenha o caminho no mapa e mostra distância e tempo estimado.
3. Em "Iniciar navegação", a câmera acompanha o carro, a próxima manobra fica em destaque na tela e é anunciada por voz. Ao chegar perto do destino, o app avisa e encerra.

## Permissões

- `INTERNET` e `ACCESS_NETWORK_STATE`: baixar tiles do mapa, buscar endereços, calcular rotas e, na primeira navegação, baixar a voz.
- `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION`: saber onde o carro está. O pedido aparece só quando você toca no alvo de localização ou escolhe um destino sem posição conhecida. Sem permissão, mapa e busca funcionam; a rota precisa da posição.

## Voz

Na primeira navegação, o app baixa o modelo Piper pt_BR Faber Medium (~65 MB) do release oficial do sherpa-onnx e guarda no aparelho. As próximas aberturas usam o modelo já baixado, sem rede. Se o download falhar, a navegação continua com as instruções escritas na tela.

## Serviços públicos usados

Mapa, busca e rota usam serviços públicos mantidos pela comunidade OpenStreetMap, sem chave. Eles são compartilhados e têm limites de uso pensados para desenvolvimento e demonstração. Antes de distribuir o app emvolume, troque os endereços em `PlaceSearchRepository` e `ValhallaRoutingRepository` por instâncias próprias. O código de cada cliente está isolado justamente para essa troca ser simples.

## Requisitos

- Android Studio atual, com o SDK Platform 37 instalado
- JDK 17 ou superior (o Android Studio usa o JDK embutido)
- Aparelho ou emulador arm64 (ou x86_64 no emulador): o sherpa-onnx é distribuído apenas para essas arquiteturas, como registrado em `abiFilters` no `app/build.gradle.kts`
- Nenhuma conta ou chave de API

## Compilar

Abra a pasta do projeto no Android Studio e aguarde o Gradle Sync. Para compilar pela linha de comando:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

O APK de debug sai em `app/build/outputs/apk/debug/`. Ele fica perto de 100 MB porque carrega o MapLibre e as bibliotecas nativas de voz para duas arquiteturas.

## Tema

O padrão é seguir o tema do sistema. Em Ajustes é possível fixar o tema claro ou o escuro. A preferência fica salva no aparelho e vale nas próximas aberturas.

## Atribuições

Dados de mapa, busca e rotas © OpenStreetMap contributors (ODbL). O botão de atribuição do mapa e a seção Atribuições em Ajustes creditam OpenStreetMap, OpenFreeMap, Natural Earth, Nominatim, Valhalla, MapLibre, sherpa-onnx e a voz Piper. Detalhes e licenças em `THIRD_PARTY_NOTICES.md`.

Consulte o `AGENTS.md` para as convenções e decisões permanentes do projeto.
