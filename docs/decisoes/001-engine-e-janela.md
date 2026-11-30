# 001 - Engine e janela

Status: aceita (spike da Tarefa 1).

## Decisao

- Engine: jMonkeyEngine **3.9.0-stable** (jme3-core, jme3-desktop, jme3-lwjgl3, jme3-plugins). O fallback 3.8.1-stable nao foi necessario.
- JDK: Temurin 21.0.12 (compilacao com `maven.compiler.release=21`).
- Build: Maven Wrapper 3.9.9 (`mvnw.cmd`).
- Modelos 3D em `.glb`, carregados com `GlbLoader` (spike carregou `desk.glb`, 15048 bytes, sem excecao).

## Observado ao rodar o spike (SpikeJanela)

- jME 3.9.0-stable (git f44d59a, build 2026-01-20) iniciou; LWJGL 3.3.6 criou o contexto na thread "jME3 Main".
- Renderer: Intel(R) RaptorLake-S Mobile Graphics Controller, OpenGL 3.2.0 (Core), GLSL 1.50.
- Audio OpenAL Soft iniciou. Avisos nao fatais: OGGLoader ausente; framebuffer sem sRGB (jME habilita mesmo assim).
- Nenhuma excecao nem erro no log em ~28 s de execucao.

## Nao verificavel sem tela

- Quadros por segundo observados.
- Aparencia da mesa na tela (so se confirma que o carregamento nao lancou excecao).

## Adiamento

Canvas Swing adiado para a fase 3.
