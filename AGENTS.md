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

Valhalla, Piper e MapLibre ainda não foram integrados. Não criar stubs, interfaces ou implementações vazias fingindo essas integrações. Quando cada integração entrar, ela ganha o próprio pacote e código real:

- mapa: dentro da feature de mapa (`ui/map/` cresce ou vira feature própria, conforme o tamanho)
- roteamento: pacote próprio fora da UI, consumido pela tela de navegação
- localização: pacote próprio fora da UI, sem acoplar sensor a composable
- voz: pacote próprio fora da UI, com os arquivos do modelo Piper fora do código-fonte versionado quando forem grandes

## Arquitetura

- Uma activity, Compose em toda a UI, navegação com Navigation Compose em `ui/navigation/`.
- Sem abstrações desnecessárias: sem camada de repositório para dado que não existe, sem ViewModel enquanto o estado cabe onde está. Abstrair quando houver segunda implementação real ou regra de negócio que precise de teste isolado.
- Telas por feature em `ui/<feature>/`. Tema em `ui/theme/`.
- `compileSdk`/`targetSdk` 37 e `minSdk` 26, definidos em `app/build.gradle.kts`.

## Tema

- Padrão `SYSTEM`: acompanha o tema do sistema. Ajustes permite fixar claro ou escuro.
- Esquema monocromático preto e branco derivado do logotipo: fundo claro com símbolo escuro, fundo escuro com símbolo claro. Sem cores dinâmicas do aparelho e sem matiz de marca inventada.
- Preferência persistida com `SharedPreferences` em `ThemePreferenceRepository`, apenas para a enum de tema.

## Permissões

- Mínimo necessário, declaradas somente quando a funcionalidade que as usa for implementada.
- Nesta etapa o app não declara nenhuma permissão. `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` e `INTERNET` só entram junto com localização e mapa, respectivamente, com uso real no código.
- Nada de permissão preventiva "para o futuro".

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

- Commits em inglês, no formato Conventional Commits, por exemplo `chore: initialize GoDest Android project`.
- Não versionar `local.properties`, `.idea/`, builds nem APKs. Ver `.gitignore`.
