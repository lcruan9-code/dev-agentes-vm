# 001 - Engine e janela

Status: aceita (spike da Tarefa 1; janela, mesa e FPS comprovados por captura e medicao).

## Decisao

- Engine: jMonkeyEngine **3.9.0-stable** (jme3-core, jme3-desktop, jme3-lwjgl3, jme3-plugins). O fallback 3.8.1-stable nao foi necessario.
- JDK: Temurin 21.0.12 (compilacao com `maven.compiler.release=21`).
- Build: Maven Wrapper 3.9.9 (`mvnw.cmd`).
- Modelos 3D em `.glb`, carregados com `GlbLoader` (spike carregou `desk.glb`, 15048 bytes, sem excecao).

## Observado ao rodar o spike (SpikeJanela)

- jME 3.9.0-stable (git f44d59a, build 2026-01-20) iniciou; LWJGL 3.3.6 criou o contexto na thread "jME3 Main".
- Renderer: Intel(R) RaptorLake-S Mobile Graphics Controller, OpenGL 3.2.0 (Core), GLSL 1.50, driver Intel build 32.0.101.7088.
- Audio OpenAL Soft iniciou. Avisos nao fatais: OGGLoader ausente; framebuffer sem sRGB (jME habilita mesmo assim).
- Nenhuma excecao nem erro no log em ~28 s de execucao.

## Comprovacao (spike autoprovado)

- O spike conta quadros em `simpleUpdate`: no quadro 120 grava a captura, no 180 imprime `QUADROS_POR_SEGUNDO` e encerra sozinho.
- Quadros por segundo medidos (`getTimer().getFrameRate()`): **127,07** (o contador na captura mostrou 105 no instante do quadro 120).
- Captura: `.superpowers/sdd/spike-captura1.png` (13193 bytes, 1280x800). A mesa `desk.glb` aparece iluminada, com tampo, gaveta e pernas, sobre fundo escuro; fica no canto superior da imagem (enquadramento da camera do spike, nao ajustado).

## Adiamento

Canvas Swing adiado para a fase 3.
