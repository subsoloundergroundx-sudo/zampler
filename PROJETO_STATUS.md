# PadSampler (repo: zampler) - Status e próximos passos

## Como trabalhar neste projeto (para novas conversas)
- Acesso ao computador via MCP **Desktop Commander** (PowerShell, leitura/escrita de arquivos, git).
- Pasta do projeto: `C:\Users\Administrator\zampler 2`
- Repositório: `https://github.com/subsoloundergroundx-sudo/zampler` (branch principal, git local já configurado com o usuário `subsoloundergroundx-sudo`).
- Ler arquivos grandes em partes (`read_file` com offset/length). Escrever arquivos em blocos de ~30 linhas.
- A estética visual veio do AI Studio (pasta `public/assets/aistudio` tem as imagens de referência). Não trocar o visual sem pedido explícito.

## O que é o app
- Nome interno: **PadSampler** (`metadata.json`).
- Descrição: sampler de 8 bits retrô-futurista com processador de masterização, motor de áudio em C++ (Oboe).
- Referência de produto: "um Koala, só que mais aprimorado". Usa termos do Koala Sampler (Casinha/Pattern Blocks, Sidechain, pop-up contextual).
- Plataforma: Android (Kotlin + Jetpack Compose + JNI/C++), com integração de Gemini via API (`majorCapabilities: SERVER_SIDE_GEMINI_API`).

## Estrutura principal
- `app/src/main/cpp/`: motor de áudio (`engine.cpp`, `AudioEngine.cpp`, `dsp_modules.h`, `DspEffects.h`, `LockFreeQueue.h`, `jni_bridge.cpp`, `NativeBridge.cpp`).
- `app/src/main/java/com/example/`: `MainActivity.kt`, `NativeEngine.kt`.
- `audio/`: decodificação (`AudioDecoder`), gravação, monitor de rota de saída (Bluetooth/fio/USB), sintetizador.
- `project/`: salvar/carregar projetos (`ProjectManager`, `ProjectModel`).
- `ui/screens/`: Perform, Sample, Sequence.
- `ui/components/`: Mixer, PadEditView, PadInlineEditor, PianoRollView, SequencerView, EffectsRack, WaveformViewer, MixerPluginCatalog e outros.
- `viewmodel/SamplerViewModel.kt`.
- `assets/presets/`: 5 presets (ambient_space, clean_studio, dub_echo, lofi_grit, punchy_club).
- `app/src/test/.../ChecklistVerificationTest.kt`: testes de layout (Robolectric) e de fluxo.

## Já feito (pelo código existente)
- Grade 4x4 de pads quadrada, com alvos de toque de 48dp.
- Editor inline de pad com abas Sample e Mix (EQ paramétrico 3 bandas, seleção de bus).
- Stretch por beats por pad.
- Mixer de 10 canais x 10 slots de plugin, com faders de volume/pan, mute/solo e tela principal (MAIN).
- Catálogo de plugins de mixer: FILTER, EQ 3, COMP, SATUR, CRUSH, DELAY, REVERB, CHORUS, A-PAN, LIMIT, SIDECHAIN (ids 0 a 11).
- Pop-up flutuante de plugin (sidechain com modos duck/mask/dual, bypass, expandir, trocar plugin).
- Sequenciador com 16 blocos de padrão ("Casinha") paginados, piano roll com menu de contexto, SHIFT (FL-style, +70%), undo/redo, duração em ticks.
- Monitor de rota de áudio com aviso de latência para Bluetooth (recomenda fio).
- Salvar e carregar projeto (JSON) com pads, EQ, mixer, padrões e bank; testes de ida e volta existem.
- Velocity fixa com limite entre 0.1 e 1.0.
- Histórico git: 2 commits (`Initial commit` e `feat(core): initialize PadSampler Android project structure`).

## Pendências e pontos a validar
- Confirmar que os testes `ChecklistVerificationTest` passam (não foram executados nesta análise).
- Plugins do catálogo: verificar quais têm DSP real no C++ e quais estão só na UI (SIDECHAIN, A-PAN, LIMIT, CHORUS etc.).
- Motor de áudio: revisar o estado de `dsp_modules.h` e `engine.cpp` antes de qualquer alteração de DSP.
- `data_extraction_rules.xml` tem TODO de backup (baixa prioridade).
- Projeto ainda sem README; este arquivo passa a ser a referência.

## Próximos passos (a definir com o usuário)
- Aprimorar plugins do mixer e outros recursos, mantendo a estética atual.
- Antes de editar DSP ou UI, ler o arquivo correspondente e os testes relacionados.
- Ao concluir uma tarefa, atualizar a seção "Já feito" deste arquivo.

## Log de altera��es
- fix/sequencer-lag: loop de 33 ms do MainActivity s� atualiza patternBank quando as notas mudam (evita recomposi��o da tela inteira). Compilado e montado no GitHub Actions (run 49926122111, sucesso: compileDebugKotlin e assembleDebug).
- ci: workflow .github/workflows/build.yml roda no push. Gera debug.keystore padr�o (n�o est� no repo) e compila o APK debug. N�o altera o build.gradle.kts (gerado pelo AI Studio).
