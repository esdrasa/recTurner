# Changelog

Todas as mudanças notáveis do projeto **recTurner** são documentadas neste arquivo.

O formato segue o padrão [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o versionamento segue [Semantic Versioning](https://semver.org/lang/pt-BR/) (`MAJOR.MINOR.PATCH`), controlado centralmente em [`version.properties`](version.properties).

## [Unreleased]

## [1.4.1] - 2026-11-29
### Melhorado
- Silhueta do metrônomo redesenhada em formato arredondado orgânico (estilo Wittner Taktell Piccolo com topo em domo suave, laterais curvas, pezinhos cilíndricos e placa frontal prateada).
- Arraste do peso deslizante na haste totalmente livre e contínuo (corrigido o reinício do gesto a cada step de BPM).
- Auto-play imediato ao empurrar, puxar ou tocar no pêndulo, continuando a oscilação exatamente do ângulo em que o dedo soltou (`startFromAngle`).
- Transição de **slide lateral** ao alternar entre os modos `TUNER` e `REC`.
- Transição com **efeito de morph** ao abrir e fechar o metrônomo a partir do botão no canto superior direito ao círculo central.

## [1.4.0] - 2026-11-29
### Adicionado
- Metrônomo analógico vintage (formato piramidal Wittner/Hoseyin com acabamento industrial Teenage Engineering) acessível por um pequeno botão minimalista com ícone de metrônomo no canto superior direito ao círculo central em ambos os modos (`TUNER` e `REC`).
- Pêndulo interativo com física harmônica real: arraste o peso deslizante verticalmente na haste para ajustar o BPM (`40`–`208`) e empurre o pêndulo lateralmente para iniciar ou centralize para parar.
- Controles finos de tempo (`-5`, `-1`, `+1`, `+5`, digitação exata de BPM, `TAP TEMPO`) e seletor de compasso (`1/4` a `7/8`).
- **Modo Bolso (Vibração)**: feedback háptico silencioso distinguindo tempo forte e tempo fraco, permitindo usar o celular no bolso como metrônomo.
- Gravação simultânea com metrônomo no modo `REC` quando fones de ouvido estão conectados (com detecção automática de fones via `AudioManager` e silenciamento preventivo quando sem fones).
- Testes unitários de física do metrônomo em `MetronomeEngineTest`.

## [1.3.0] - 2026-11-28
### Adicionado
- Motor DSP em tempo real (`AudioEffectProcessor`) com 4 filtros de voz e áudio integrados ao `ScratchAudioPlayer`: **Voz de Robô** (*ring modulation* + *comb filter*), **DJ Mixer** (filtro biquad ressonante com LFO + *echo* dub), **Lo-Fi Vinil** (passa-banda quente + saturação + chiado/estalos + *wow & flutter*) e **Autotune Básico** (YIN + *pitch shifter* granular).
- Modal `AUDIO FX // FILTROS` e badge clicável `FX` no visor OLED para alternar efeitos ao vivo durante a reprodução.
- Menu dropdown (`⋮`) nos cards da `TAPE LIBRARY` e no card do take ativo com as 4 ações (`Filtros FX`, `Renomear`, `Compartilhar`, `Excluir`).
- Testes unitários dos 4 filtros DSP e da quantização cromática do autotune em `ScratchAndRecorderTest`.

### Alterado
- Removido o texto `"SEGURE E GIRE A RODA PARA DJ SCRATCH"` da tela do gravador quando já há áudio carregado.

### Corrigido
- Eliminado o efeito de fade-in no início das gravações priorizando `AudioSource.UNPROCESSED` / `VOICE_RECOGNITION` (evitando AGC agressivo do `MIC`).
- Eliminado o arranque lento/fade-in ao iniciar a reprodução normal no `ScratchAudioPlayer` (suavização de velocidade mantida apenas no *DJ Scratch*) e ativado modo de baixa latência no `AudioTrack`.
- Movida a inicialização do `MediaRecorder` para `Dispatchers.IO` com proteção contra duplo clique para reduzir o atraso ao pressionar `REC`.

## [1.2.0] - 2026-11-27
### Adicionado
- Renomeação segura de arquivos gravados (`.m4a`) com sanitização de caracteres inválidos, validação de nomes vazios/duplicados e modal `RENAME TAKE`.
- Compartilhamento nativo de gravações de áudio via `FileProvider` (`Intent.ACTION_SEND`) tanto na `TAPE LIBRARY` quanto nos atalhos rápidos do deck.
- Leitura de fallback do bitrate real via `MediaMetadataRetriever` para preservar a exibição do bitrate mesmo após renomear o arquivo.
- Controle de versionamento centralizado via `version.properties`, `BuildConfig.VERSION_NAME`/`VERSION_CODE` exibidos no app e tasks Gradle (`printVersion`, `bumpPatch`, `bumpMinor`, `bumpMajor`).
- Testes unitários para sanitização e renomeação de arquivos em `ScratchAndRecorderTest`.

## [1.1.0] - 2026-11-27
### Adicionado
- Renomeação do aplicativo para **recTurner** com seletor físico de modo `TUNER` / `REC`.
- Gravador de áudio AAC (`.m4a`) com opções configuráveis de bitrate: `64`, `128`, `192`, `256` e `320 kbps`.
- Roda central motorizada inspirada no Teenage Engineering TP-7 com rotação contínua durante gravação/reprodução e **efeito de DJ Scratch em tempo real** (avanço, reverso, velocidade variável e freio ao tocar com o dedo).
- Biblioteca de gravações (`TAPE LIBRARY`) com duração, bitrate, tamanho real e exclusão.
- Testes unitários do motor de resampling de DJ Scratch (`ScratchResampler`).

### Alterado
- Redesenho completo da interface para estética industrial tátil inspirada na Teenage Engineering (chassi em alumínio anodizado fosco, grade de alto-falante, parafusos usinados, visor OLED embutido, teclas táteis com LEDs e paleta laranja/azul/verde).
- Remoção das referências à rosa dos ventos no mostrador do afinador.

## [1.0.0] - 2026-11-27
### Adicionado
- Versão inicial do afinador Android em Kotlin + Jetpack Compose.
- Motor de detecção de pitch baseado no algoritmo **YIN** com interpolação parabólica e suavização analógica.
- Afinações pré-configuradas: Padrão (Standard), Open D, Open G, Open E, Open A, Open C, DADGAD, Drop D, Double Drop D, Drop C, Meio Tom Abaixo (Eb), Um Tom Abaixo (D Std) e Cromático (Livre).
- Síntese de tom de referência acústico por corda (`ReferenceTonePlayer`) e calibração de `A4` (`430`–`450 Hz`).
- Testes unitários do detector de pitch e correspondência de notas (`TunerEngineTest`).
