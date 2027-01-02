# AGENTS.md — Convenções do GoDest

Este arquivo registra as decisões permanentes do projeto. Mudanças nelas exigem decisão explícita, não substituição silenciosa durante uma tarefa.

## Produto

- GoDest é um app Android de navegação GPS automotiva, open-source, com interface minimalista voltada ao uso no carro.
- Não inventar funcionalidades não especificadas. Tela sem função real não entra no app.
- Não usar dados cartográficos, rotas, endereços ou resultados fictícios como se fossem reais.
- Textos visíveis ao usuário em português brasileiro, em `res/values/strings.xml`.

## Stack fechada

- Kotlin, Jetpack Compose, Material 3, Gradle com Kotlin DSL e catálogo de versões em `gradle/libs.versions.toml`.
- Namespace e application ID permanentes: `br.com.godest`.
- MapLibre Native Android para o mapa, com OpenStreetMap como fonte de dados geográficos.
- Valhalla como motor de roteamento.
- Piper, voz Faber Medium em português brasileiro, para síntese de voz.

Não substituir essas tecnologias por alternativas, inclusive opções proprietárias. Não depender de APIs pagas nem de serviços proprietários obrigatórios.

Integração atual:

- Mapa: MapLibre 13.6.1 no artefato OpenGL ES (`android-sdk-opengl`), estilos claro (`positron`) e escuro (`dark`) hospedados pelo OpenFreeMap, escolhidos conforme o tema efetivo em `MapController.setDarkStyle`, tiles vetoriais do OpenMapTiles sem chave. O crash de abertura num Moto G24 (SIGSEGV em `MapRenderer::render` nos dois backends, Vulkan e OpenGL) era do nosso ciclo de vida: o `DisposableEffect` do `GoDestMap` destruía o `MapView` em uso. O `MapView` vive em `remember`, sem estado do Compose, e só é destruído ao sair da composição. Não voltar ao padrão chaveado por estado sem teste em aparelho.
- Busca de endereços: Nominatim público, em `PlaceSearchRepository`. Uso leve, de desenvolvimento; para volume, trocar a base para instância própria.
- Rota: Valhalla público da OSM Deutschland (`https://valhalla1.openstreetmap.de`), custo `auto`, shape polyline6. Para volume, trocar a base para um servidor próprio; o contrato é o mesmo.
- Voz: Piper pt_BR Faber Medium executado no aparelho via sherpa-onnx. Arquivo Kotlin upstream vendorizado em `com/k2fsa/sherpa/onnx/Tts.kt`, bibliotecas nativas em `app/src/main/jniLibs/` (arm64-v8a e x86_64, únicas ABIs publicadas), modelo baixado na primeira navegação para o armazenamento interno. Sem modelo ou sem rede, a navegação segue só com texto na tela. Manobras são anunciadas com antecedência aos ~300m e ~100m ("Em 300 metros, vire..."), nunca só no ponto da curva. Saída da rota por mais de ~60m por 5 segundos dispara recálculo automático a partir da posição atual, com no mínimo 15s entre tentativas.

## Arquitetura

- Uma activity, Compose em toda a UI, navegação de telas com Navigation Compose em `ui/navigation/`.
- Lógica de navegação fora de composables: `core/` concentra geo, localização (`LocationManager` do Android, sem serviços proprietários), busca, roteamento e voz. HTTP com `HttpURLConnection` e JSON com `org.json`, sem cliente HTTP novo.
- Estado da tela de mapa em `NavigationViewModel`, exposto como `StateFlow`. `MapController` traduz estado para camadas do MapLibre (rota, destino, posição) e câmera.
- Telas por feature em `ui/<feature>/`. Tema em `ui/theme/`.
- `compileSdk`/`targetSdk` 37 e `minSdk` 26, definidos em `app/build.gradle.kts`.

## Interface (Material 3)

- Tela do mapa segue os componentes do Material 3, não campos e cartões montados à mão: `SearchBar` do Material 3 com resultados em tela cheia expansível e `ListItem` por resultado, botão flutuante pequeno para localização, e folha inferior persistente na prévia da rota, na navegação e na chegada.
- A folha inferior usa os tokens da especificação: container `surfaceContainerLow`, cantos superiores de 28dp, elevação 1 e drag handle de 32x4dp centrado no topo.
- A paleta monocromática é expressa pelos papéis tonais do Material 3 (`surfaceContainerLow` a `Highest`, `surfaceDim`/`surfaceBright`), não com superfícies em preto ou branco puro fora desses papéis.
- Tema claro/escuro/sistema em `SingleChoiceSegmentedButtonRow`. Ícones pelos pacotes oficiais (`material-icons-core`), sem desenhar vetor à mão quando o ícone já existe no conjunto.
- A versão atual do Material 3 no projeto (1.3.2 via BOM) usa a sobrecarga clássica do `SearchBar` (query/active), hoje marcada deprecated em favor da API com estado do 1.4+. Trocar de API somente junto com a atualização do BOM, testando em aparelho.

## Tema

- Padrão `SYSTEM`: acompanha o tema do sistema. Ajustes permite fixar claro ou escuro.
- Cor dinâmica (Material You) ligada por padrão no Android 12+: o esquema vem do papel de parede do aparelho (`dynamicLightColorScheme`/`dynamicDarkColorScheme`). Desligar em Ajustes volta ao esquema monocromático preto e branco derivado do logotipo, que também é o padrão abaixo do Android 12. A cor primária do tema tinge rota, destino e posição no mapa.
- Preferência persistida com `SharedPreferences` em `ThemePreferenceRepository`, apenas para a enum de tema.

## Permissões

- Mínimo necessário, pedidas em tempo de execução somente quando a ação do usuário precisa delas (alvo de localização e cálculo de rota pedem localização; o restante funciona sem).
- Declaradas: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`.

## Identidade visual

- Arquivos originais em `logos/`: `simbolo.png` e `texto.png` têm transparência; os arquivos `-bg` têm fundo branco.
- O app usa o símbolo com transparência (`res/drawable-nodpi/logo_godest.png`), tingido com a cor de texto do tema, para funcionar nos dois temas.
- O ícone do launcher é adaptativo: fundo branco (`@color/ic_launcher_background`) e símbolo preto centralizado em `mipmap-xxxhdpi/ic_launcher_foreground.png`, com a mesma arte na camada monocromática para ícones temáticos.
- Se a identidade mudar, regenerar os derivados a partir dos originais em `logos/`, não redesenhar à mão em cada lugar.

## Validação

Antes de considerar uma mudança pronta:

```bash
./gradlew assembleDebug testDebugUnitTest
```

Corrigir erros de Kotlin, Gradle e configuração até compilar. Não declarar sucesso com a compilação vermelha.

## Git

- Commits em inglês, no formato Conventional Commits, por exemplo `feat: integrate MapLibre navigation map`.
- Não versionar `local.properties`, `.idea/`, builds nem APKs. Ver `.gitignore`.
