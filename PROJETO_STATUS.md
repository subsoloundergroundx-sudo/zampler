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

## Análise dos vídeos de teste (17/12/2026)
Gravados em 16/12 entre 23:49 e 23:52, no Xiaomi (23129RA5FL), no build anterior às últimas correções. Análise feita pelos quadros, sem áudio (sem transcrição disponível), então a narração não foi considerada.

- **Vídeo 1 (16s), editor de sample:** o editor de sample abre com forma de onda, botões TRIM/STRETCH e pads carregados em ciano. Não apareceu problema visível.
- **Vídeo 2 (43s), SEQUENCE / piano roll:** o piano roll fica vazio do início ao fim. O usuário toca no grid e **nenhuma nota aparece**. Isso precisa ser investigado: pode ser o toque de colocar nota (modo lápis) ou o pattern não estar associado a um pad carregado.
- **Vídeo 3 (16s), seleção:** o retângulo de seleção funciona: as notas ficam em destaque e aparece a barra de grupo com "4 NOTAS" e os botões <</>>, VOL, ENCAIXAR. A faixa de shift mostra SHIFT/VEL do alvo.
- **Vídeo 4 (42s), shift:** o usuário arrasta e desloca notas no piano roll. Pelos quadros não dá para confirmar se todas as notas selecionadas se movem juntas: é exatamente a reclamação do usuário ("só mexe uma nota"). **Não confirmado.**
- **Vídeo 5 (26s), FX e MIXER:** mostra a aba FX (cadeia de efeitos master) e a aba MIXER com canais Ch 1 a 10 e o indicador de CPU. O analisador FFT do EQ **não aparece** em nenhum dos vídeos.

### O que está resolvido (código no repositório, nem sempre testado no aparelho)
- Seleção por retângulo (long press + arrastar) no piano roll: visto funcionando no vídeo 3.
- Barra de grupo: VOL -/+, <</>>, ENCAIXAR, X.
- Botão SEL ALL no topo do piano roll (commit 35df435).
- Shift +70%, 0% e knob, velocity e LEN passam a aplicar em todas as notas selecionadas (commit ddfc955).
- Projeto começa vazio: pattern demo removido e pads/padrão do motor limpos no primeiro start. **Os vídeos são de antes desse fix**, então precisa ser reconfirmado.
- Analisador FFT real do master no painel de EQ (commit 53d7224). **Não aparece nos vídeos**, então ainda não foi testado.
- Menu ⋮ no topo esquerdo com Edit Layout, que liga e desliga o modo de edição (branch feat/layout-editor-step1).

### O que NÃO está resolvido
1. **Notas não aparecem ao tocar no grid** (vídeo 2). Prioridade alta, é bloqueio para o uso.
2. **Shift em grupo ainda não confirmado** (vídeo 4). Se as notas continuam se mexendo sozinhas, o bug persiste.
3. **FFT do EQ não foi testado** nos vídeos. Precisa de um vídeo com um pad tocando e o EQ aberto.
4. **Editor de layout só tem o passo 1.** Falta: arrastar os blocos (sample, mixer, pads), snap magnético, salvar o layout no projeto e o editor de DPI.
5. **Projeto começar vazio**: precisa de um vídeo novo para confirmar.

### Próximos passos (em ordem)
1. Investigar por que tocar no grid não cria nota (piano roll, modo lápis). Começar por PianoRollView.kt, no handler de detectTapGestures do pr_grid_canvas.
2. Confirmar o shift em grupo no piano roll com um teste guiado.
3. Passo 2 do layout: arrastar blocos com snap em grade.
4. Passo 3 do layout: salvar a posição no projeto.
5. Passo 4: editor de DPI.

### Como pedir o próximo vídeo
Para cada teste, gravar mostrando: o que você tocou, o que esperava e o que aconteceu. Se possível, narrar em texto ou escrever o passo no chat, porque a narração não consegue ser transcrita aqui.
## Resumo da conversa sobre os vídeos (17/12/2026)
- Os vídeos não têm narração transcrita: a análise foi só pelas imagens. Explicações faladas precisam ser escritas no chat.
- Os vídeos são de 16/12, antes das últimas correções. Por isso o "projeto começar vazio" e o shift em grupo ainda precisam de um teste novo.
- Bloqueio principal: notas não aparecem ao tocar no grid do piano roll (vídeo 2).
- Shift em grupo: a seleção e a barra de grupo funcionam (vídeo 3). Se o shift ainda mexe em uma nota só, é bug a corrigir, não algo já feito.
- O FFT do EQ não aparece em nenhum vídeo: não foi testado.
- Editor de layout: só o menu ⋮ com Edit Layout existe. O resto é próximo passo.
## Investigação: notas não aparecem ao tocar no grid (17/12/2026)
Reproduzido pelo adb no Xiaomi (23129RA5FL), com o app instalado como com.zampler.xx:
- Com a pattern 5 (1 BAR) aberta no piano roll, a barra de grupo mostra "21 NOTAS" e os pixels das notas estão na tela. Ou seja, notas existem e são desenhadas quando carregadas do projeto.
- Um toque em linha vazia do grid (pencil mode) NÃO apareceu como nota selecionada: a faixa de shift/VEL do alvo sumiu.
- No mesmo teste, o piano roll fechou e o app voltou para a aba SAMPLE, sem crash no logcat do PadForge (só crashes do serviço MIUI).
- Hipóteses ainda abertas: (a) o toque no grid cai numa área que fecha o dialog; (b) a nota é criada e apagada logo em seguida pela captura do motor (loop de 33 ms do MainActivity, que substitui o patternBank pelo que o motor devolve); (c) o pattern carregado do projeto não casa com o pad.
- Próximo passo: adicionar log (Log.d) no handler de toque do pr_grid_canvas e no commitPatternSlot, reinstalar e repetir o toque com logcat aberto.
- Status: NÃO corrigido.
## Layout passo 2 (protótipo de troca) - 17/12/2026, branch feat/layout-swap-prototype
- Testado no Xiaomi em retrato, aba SAMPLE: com Edit Layout ligado, o botão "EDITOR EM CIMA: TROCAR" inverte a ordem entre o editor de sample e a grade de pads.
- Medido pelo uiautomator: antes, grade embaixo (pad 01 em y=1165) e editor em cima (1-SHOT em y=823); depois, grade em cima (pad 01 em y=654) e editor embaixo (1-SHOT em y=2118).
- Limitações: só vale na aba SAMPLE e em retrato. Não tem arrastar livre nem snap magnético. O estado do modo Edit Layout se perde ao girar a tela (estado não salvo).
- Próximo passo: arrastar com snap e salvar a ordem no projeto.
## Persistência da troca (validada no Xiaomi, 17/12/2026)
- Ordem salva em SharedPreferences (padforge_layout / pads_on_top).
- Teste: troca feita para PADS EM CIMA, app fechado com force-stop, reaberto. Após reabrir, o botão mostra PADS EM CIMA e a grade continua em cima (pad 01 em y=654).
- Ordem é por aparelho, não por projeto. Arrastar livre com snap continua pendente.