# 001 - Engine e janela

Status: aceita (spike da Tarefa 1; janela abriu, mesa renderizada na captura, folga de
desempenho confirmada por medicao pontual).

## Decisao

- Engine: jMonkeyEngine **3.9.0-stable** (jme3-core, jme3-desktop, jme3-lwjgl3, jme3-plugins). O fallback 3.8.1-stable nao foi necessario.
- JDK: Temurin 21.0.12 (compilacao com `maven.compiler.release=21`).
- Build: Maven Wrapper 3.9.9 (`mvnw.cmd`).
- Modelos 3D em `.glb`, carregados com `GlbLoader` (spike carregou `desk.glb`, 15048 bytes, sem excecao).

## Observado ao rodar o spike (SpikeJanela)

- jME 3.9.0-stable (git f44d59a, build 2026-01-20) iniciou; LWJGL 3.3.6 criou o contexto na thread "jME3 Main".
- Renderer: Intel(R) RaptorLake-S Mobile Graphics Controller, OpenGL 3.2.0 (Core), GLSL 1.50, driver Intel build 32.0.101.7088.
- Audio OpenAL Soft iniciou. Avisos nao fatais: OGGLoader ausente; framebuffer sem sRGB (jME habilita mesmo assim).
- Nenhuma excecao na inicializacao nem durante a execucao (log `spike.log.err`, primeira
  rodada, encerrada a mao).

## Comprovacao (spike autoprovado)

- O spike conta quadros em `simpleUpdate`: no quadro 120 grava a captura, no 180 imprime `QUADROS_POR_SEGUNDO` e encerra sozinho.
- Quadros por segundo: duas leituras pontuais, **105** (HUD do jME no quadro 120) e **127,07**
  (`getTimer().getFrameRate()` no quadro 180, cerca de 1,4 s apos o inicio). Nao houve media
  em janela fixa nem repeticao, e o estado do vsync nao foi registrado. Serve para mostrar
  folga sobre os 60 exigidos, nao como numero de referencia.
- No encerramento da rodada de medicao (`spike2.err`) aparece uma `InterruptedException` da
  thread de limpeza do LWJGL, disparada pelo proprio `stop()`. Nao fatal: o processo saiu
  com codigo 0.
- Captura: `.superpowers/sdd/spike-captura1.png` (13193 bytes, 1280x800). A mesa `desk.glb` aparece iluminada, com tampo, gaveta e pernas, sobre fundo escuro; fica no canto superior da imagem (enquadramento da camera do spike, nao ajustado).

## Adiamento

Canvas Swing adiado para a fase 3.
