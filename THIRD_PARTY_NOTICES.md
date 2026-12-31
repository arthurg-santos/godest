# Avisos de terceiros

O GoDest usa dados, serviços e código de terceiros. Este arquivo lista os créditos e as licenças correspondentes.

## Dados geográficos e serviços

- **OpenStreetMap contributors** — dados do mapa, da busca de endereços e das rotas exibidas no app. Licença Open Database License (ODbL). Créditos completos em <https://www.openstreetmap.org/copyright>.
- **OpenFreeMap** — estilos claro (Positron) e escuro do mapa e tiles vetoriais servidos em tiles.openfreemap.org, com dados derivados do OpenStreetMap sob ODbL. Veja <https://openfreemap.org>.
- **OpenMapTiles** — esquema e tiles vetoriais derivados do OpenStreetMap.
- **Natural Earth** — relevo sombreado (camada raster do estilo do mapa). Dados em domínio público, <https://www.naturalearthdata.com/>.
- **Nominatim (OSM Deutschland)** — serviço público de busca de endereços usado em tempo de execução. Veja a política de uso em <https://nominatim.org/>.
- **Valhalla (OSM Deutschland)** — serviço público de roteamento usado em tempo de execução. Código do motor em <https://github.com/valhalla/valhalla> (licença MIT).

## Código e bibliotecas

- **MapLibre Native Android** — SDK de renderização do mapa. Licença BSD. <https://github.com/maplibre/maplibre-native>
- **sherpa-onnx** — motor de síntese de voz executado no aparelho. Licença Apache 2.0. O arquivo Kotlin da API em `app/src/main/java/com/k2fsa/sherpa/onnx/Tts.kt` e as bibliotecas nativas em `app/src/main/jniLibs/` (versão 1.13.8) vêm dessa distribuição. <https://github.com/k2-fsa/sherpa-onnx>
- **ONNX Runtime** — runtime de inferência usado pelo sherpa-onnx, distribuído dentro dos pacotes nativos acima. Licença Apache 2.0. <https://github.com/microsoft/onnxruntime>
- **Apache Commons Compress** — descompactação do modelo de voz baixado. Licença Apache 2.0. <https://commons.apache.org/proper/commons-compress/>
- **Voz Piper pt_BR Faber Medium** — modelo de síntese de voz baixado na primeira navegação a partir do release oficial do sherpa-onnx, originalmente publicado em <https://github.com/rhasspy/piper-voices>. Licença CC0.

Os textos integrais das licenças Apache 2.0 e BSD estão disponíveis nos repositórios indicados acima.
