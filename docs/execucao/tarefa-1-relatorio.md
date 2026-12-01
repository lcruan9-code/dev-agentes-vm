# Relatorio Tarefa 1

## Feito
- pom.xml (conforme briefing), SpikeJanela.java, desk.glb (15048 bytes, cabecalho glTF valido), docs/decisoes/001-engine-e-janela.md.

## Comandos
- `.\mvnw.cmd -q -DskipTests compile` com JAVA_HOME=JDK 21 -> exit 0.
- Spike: `.\mvnw.cmd compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=...SpikeJanela` em segundo plano, ~28 s, depois encerrado pelo PID do java.exe filho (36500) e do wrapper.
- Observacao: o log do jME saiu em stderr, logo em `spike.log.err` (stdout em `spike.log` so tem o download do plugin exec).

## Trecho do log (spike.log.err)
```
INFORMACOES: Running on jMonkeyEngine 3.9.0-stable (Git Hash: f44d59a, Build Date: 2026-01-20)
INFORMACOES: LWJGL 3.3.6+1 context running on thread jME3 Main
 * Graphics Adapter: GLFW 3.5.0 Win32 WGL ...
INFORMACOES: OpenGL Renderer Information
 * Vendor: Intel
 * Renderer: Intel(R) RaptorLake-S Mobile Graphics Controller
 * OpenGL Version: 3.2.0 - Build 32.0.101.7088 / Profile: Core
ADVERTENCIA: Cannot find loader com.jme3.audio.plugins.OGGLoader
INFORMACOES: Audio Renderer Information - OpenAL Soft 1.1 ALSOFT 1.24.1
```
Sem Exception/Error. 3.9.0-stable funcionou; fallback 3.8.1 nao usado.

## Decisoes / limites
- FPS e aparencia visual da mesa: nao verificavel sem tela.
- Aviso OGGLoader: nao fatal (audio nao e usado).

## Correcao da revisao
- SpikeJanela agora se autoprova: ScreenshotAppState em .superpowers/sdd/ (prefixo spike-captura), captura no quadro 120, imprime QUADROS_POR_SEGUNDO e chama stop() no quadro 180.
- Comando: `.\mvnw.cmd -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=br.com.lcsistemas.office.cena.SpikeJanela` (exit 0, encerrou sozinho).
- Saida: `QUADROS_POR_SEGUNDO=127.066414`.
- PNG: `.superpowers/sdd/spike-captura1.png`, 13193 bytes; mostra a mesa iluminada (no canto superior da imagem).
- stderr tem so um InterruptedException de thread de limpeza de buffers do LWJGL no encerramento (ruido de shutdown); saidas em spike2.out / spike2.err.
- Doc de decisao: GLSL 1.50, OpenAL e aviso de sRGB confirmados no log (mantidos); driver Intel 32.0.101.7088 adicionado; status "aceita" com FPS e captura; BOM removido.
- `.\mvnw.cmd -q -DskipTests compile` -> exit 0.
