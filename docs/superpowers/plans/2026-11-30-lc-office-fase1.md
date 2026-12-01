# LC OFFICE — Fase 1: o andar vivo

> **Para quem executa:** SUB-SKILL OBRIGATÓRIA: use `superpowers:subagent-driven-development`
> (recomendado) ou `superpowers:executing-plans` para implementar tarefa a tarefa. Os passos
> usam caixa de seleção (`- [ ]`) para acompanhamento.

**Objetivo:** abrir uma janela 3D que mostra as conversas recentes do Claude Code do projeto
`C:\PROJETOS` como salas de escritório, com um boneco por agente reagindo ao vivo ao que
está acontecendo.

**Arquitetura:** quatro camadas isoladas — `leitor` faz *tail* dos arquivos `.jsonl` do
Claude Code e emite eventos; `mundo` converte eventos num retrato imutável do prédio;
`cena` desenha esse retrato com jMonkeyEngine; `app` liga as pontas e trata o clique.
O leitor não conhece 3D e a cena não abre arquivo.

**Pilha:** Java 21, Maven, jMonkeyEngine 3.9.0-stable (`jme3-core`, `jme3-desktop`,
`jme3-lwjgl3`, `jme3-plugins`), Jackson 2.19.4, JUnit 5.14.5.

**Spec:** `docs/superpowers/specs/2026-11-30-lc-office-design.md`

## Restrições globais

- Java 21 (Temurin 21.0.12, em `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot`). O `JAVA_HOME` global desta máquina
  é Java 8: **toda** sessão de trabalho começa apontando `JAVA_HOME` para esse JDK 21.
- Não existe Maven instalado nesta máquina. O build usa o **Maven Wrapper já commitado no
  repositório** (`mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, Maven 3.9.9): todo
  comando de build é `.\mvnw.cmd ...`, nunca `mvn ...`. Não criar nem alterar esses arquivos.
- Nenhuma chamada de rede em tempo de execução. O app só lê disco local.
- Acesso a `C:\Users\ruanl\.claude\projects` é **somente leitura**. Nenhum teste lê esse
  diretório: testes usam fixtures em `src/test/resources` e diretórios temporários.
- Estado de domínio imutável: `record` e cópias; nada de *setter* em `mundo`.
- Arquivo com no máximo 400 linhas. Passou disso, divide.
- Cobertura mínima de 80% em `leitor` e `mundo`.
- Nomes de classes, métodos e testes em português, como no resto dos projetos da casa.
- Todo commit termina com:
  `Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>`

## Mapa de arquivos

```
pom.xml
src/main/java/br/com/lcsistemas/office/
  leitor/   EventoBruto, TipoEvento, Origem, ParserLinha, TailArquivo,
            FonteSessao, DescobridorSessoes, LeitorEscritorio
  mundo/    Predio, Andar, Sala, Trabalhador, Papel, Atividade, Fala, TipoFala,
            EventoResumo, RegrasAtividade, Mundo, PublicadorMundo, CicloLeitura
  cena/     AplicacaoEscritorio, MontadorSala, BonecoCapsula, BalaoFala,
            PainelHud, SeletorPorClique
  app/      Principal, Config
src/main/resources/office-assets/models/furniture/*.glb
src/test/java/br/com/lcsistemas/office/...
```

Os testes não usam arquivos de fixture: montam o cenário em `@TempDir` e com JSON embutido
no próprio teste, para que nada dependa do disco do usuário.

---

### Tarefa 1: Esqueleto Maven e spike da janela 3D

**Arquivos:**
- Criar: `pom.xml`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/SpikeJanela.java`
- Criar: `src/main/resources/office-assets/models/furniture/desk.glb`
- Criar: `docs/decisoes/001-engine-e-janela.md`

**Interfaces:**
- Consome: nada.
- Produz: projeto Maven compilável e a certeza de qual versão do jME usar.

- [ ] **Passo 1: Criar o `pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <groupId>br.com.lcsistemas</groupId>
  <artifactId>lc-office</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <packaging>jar</packaging>

  <properties>
    <maven.compiler.release>21</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <jme.version>3.9.0-stable</jme.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.jmonkeyengine</groupId>
      <artifactId>jme3-core</artifactId>
      <version>${jme.version}</version>
    </dependency>
    <dependency>
      <groupId>org.jmonkeyengine</groupId>
      <artifactId>jme3-desktop</artifactId>
      <version>${jme.version}</version>
    </dependency>
    <dependency>
      <groupId>org.jmonkeyengine</groupId>
      <artifactId>jme3-lwjgl3</artifactId>
      <version>${jme.version}</version>
    </dependency>
    <dependency>
      <groupId>org.jmonkeyengine</groupId>
      <artifactId>jme3-plugins</artifactId>
      <version>${jme.version}</version>
    </dependency>
    <dependency>
      <groupId>com.fasterxml.jackson.core</groupId>
      <artifactId>jackson-databind</artifactId>
      <version>2.19.4</version>
    </dependency>
    <dependency>
      <groupId>org.junit.jupiter</groupId>
      <artifactId>junit-jupiter</artifactId>
      <version>5.14.5</version>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-surefire-plugin</artifactId>
        <version>3.5.2</version>
      </plugin>
    </plugins>
  </build>
</project>
```

- [ ] **Passo 2: Apontar o JDK 21 e baixar as dependências**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q -DskipTests compile
```

Esperado: `BUILD SUCCESS`. O wrapper já está no repositório e o Maven 3.9.9 já foi
baixado para `C:\Users\ruanl\.m2\wrapper`; não é preciso instalar nada.

- [ ] **Passo 3: Baixar um móvel para o spike**

```powershell
New-Item -ItemType Directory -Force src\main\resources\office-assets\models\furniture | Out-Null; curl.exe -L -o src\main\resources\office-assets\models\furniture\desk.glb https://raw.githubusercontent.com/iamlukethedev/Hermes3D/main/public/office-assets/models/furniture/desk.glb
```

Esperado: arquivo com mais de 10 KB.

- [ ] **Passo 4: Escrever o spike**

```java
package br.com.lcsistemas.office.cena;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import com.jme3.scene.plugins.gltf.GlbLoader;
import com.jme3.system.AppSettings;

/** Protótipo descartável: prova que a janela abre, carrega .glb e roda fluido. */
public final class SpikeJanela extends SimpleApplication {

    public static void main(String[] args) {
        SpikeJanela app = new SpikeJanela();
        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE - spike");
        cfg.setResolution(1280, 800);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        assetManager.registerLoader(GlbLoader.class, "glb");
        viewPort.setBackgroundColor(new ColorRGBA(0.08f, 0.09f, 0.12f, 1f));
        flyCam.setMoveSpeed(12f);
        cam.setLocation(new Vector3f(3f, 3f, 5f));
        cam.lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        Spatial mesa = assetManager.loadModel("office-assets/models/furniture/desk.glb");
        rootNode.attachChild(mesa);

        DirectionalLight sol = new DirectionalLight();
        sol.setDirection(new Vector3f(-0.5f, -1f, -0.3f).normalizeLocal());
        rootNode.addLight(sol);
        rootNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.4f)));
    }
}
```

- [ ] **Passo 5: Rodar o spike**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.cena.SpikeJanela"
```

Esperado: janela abre, a mesa aparece, o contador de quadros no canto marca 60 ou mais.
Se a janela não abrir ou o LWJGL reclamar, trocar `<jme.version>` para `3.8.1-stable` e
repetir. Se ainda falhar, parar e relatar — o plano inteiro depende disto.

> `exec:java` precisa do plugin. Se o Maven reclamar que não encontra `exec`, rodar
> `.\mvnw.cmd org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=..."`.

- [ ] **Passo 6: Registrar a decisão**

Criar `docs/decisoes/001-engine-e-janela.md` com: versão do jME que funcionou, versão do
JDK, placa de vídeo, quadros por segundo observados, e a frase "canvas Swing adiado para a
fase 3".

- [ ] **Passo 7: Commit**

```bash
git add pom.xml src docs/decisoes
git commit -m "chore: esqueleto maven e spike da janela 3D

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 2: Evento bruto e parser de linha

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/TipoEvento.java`
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/Origem.java`
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/EventoBruto.java`
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/ParserLinha.java`
- Teste: `src/test/java/br/com/lcsistemas/office/leitor/ParserLinhaTest.java`

**Interfaces:**
- Consome: nada.
- Produz: `EventoBruto(TipoEvento tipo, Instant momento, String sessaoId, String projeto,
  Origem origem, String agenteId, JsonNode payload)` e
  `ParserLinha.analisar(String linha, String projeto, Origem origem, String agenteId)`
  devolvendo `Optional<EventoBruto>`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ParserLinhaTest {

    private final ParserLinha parser = new ParserLinha();

    @Test
    void reconhece_linha_de_usuario() {
        // Arrange
        String linha = """
            {"type":"user","sessionId":"s1","timestamp":"2026-11-30T18:11:17.219Z",
             "message":{"role":"user","content":"ola"}}""".replace("\n", "");

        // Act
        Optional<EventoBruto> evento = parser.analisar(linha, "C--PROJETOS", Origem.PRINCIPAL, null);

        // Assert
        assertTrue(evento.isPresent());
        assertEquals(TipoEvento.USUARIO, evento.get().tipo());
        assertEquals("s1", evento.get().sessaoId());
        assertEquals(Instant.parse("2026-11-30T18:11:17.219Z"), evento.get().momento());
    }

    @Test
    void tipo_desconhecido_vira_evento_generico() {
        String linha = "{\"type\":\"atis-latch\",\"sessionId\":\"s1\"}";

        Optional<EventoBruto> evento = parser.analisar(linha, "p", Origem.PRINCIPAL, null);

        assertTrue(evento.isPresent());
        assertEquals(TipoEvento.DESCONHECIDO, evento.get().tipo());
    }

    @Test
    void linha_corrompida_e_descartada_sem_excecao() {
        Optional<EventoBruto> evento = parser.analisar("{isso nao e json", "p", Origem.PRINCIPAL, null);

        assertTrue(evento.isEmpty());
    }

    @Test
    void linha_sem_timestamp_vem_com_momento_nulo() {
        String linha = "{\"type\":\"custom-title\",\"customTitle\":\"Hermes3D\",\"sessionId\":\"s1\"}";

        EventoBruto evento = parser.analisar(linha, "p", Origem.PRINCIPAL, null).orElseThrow();

        assertEquals(TipoEvento.TITULO, evento.tipo());
        assertNull(evento.momento());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=ParserLinhaTest"
```
Esperado: erro de compilação — `ParserLinha` não existe.

- [ ] **Passo 3: Escrever a implementação mínima**

```java
package br.com.lcsistemas.office.leitor;

/** De onde veio a linha. */
public enum Origem { PRINCIPAL, SUBAGENTE }
```

```java
package br.com.lcsistemas.office.leitor;

/** Tipos de linha que o escritório entende. */
public enum TipoEvento {
    USUARIO, ASSISTENTE, TITULO, SISTEMA, CUSTO, FERRAMENTAS_USADAS, FILA, DESCONHECIDO;

    static TipoEvento de(String bruto) {
        return switch (bruto == null ? "" : bruto) {
            case "user" -> USUARIO;
            case "assistant" -> ASSISTENTE;
            case "custom-title", "ai-title", "agent-name" -> TITULO;
            case "system" -> SISTEMA;
            case "cost-state" -> CUSTO;
            case "tools-used" -> FERRAMENTAS_USADAS;
            case "queue-operation" -> FILA;
            default -> DESCONHECIDO;
        };
    }
}
```

```java
package br.com.lcsistemas.office.leitor;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

/** Uma linha do .jsonl já desserializada, sem interpretação de negócio. */
public record EventoBruto(
        TipoEvento tipo,
        Instant momento,
        String sessaoId,
        String projeto,
        Origem origem,
        String agenteId,
        JsonNode payload) {

    /** Identidade do trabalhador que produziu a linha. */
    public String trabalhadorId() {
        return origem == Origem.PRINCIPAL ? "principal" : agenteId;
    }
}
```

```java
package br.com.lcsistemas.office.leitor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/** Converte uma linha de texto em EventoBruto. Linha ruim é descartada, nunca explode. */
public final class ParserLinha {

    private final ObjectMapper mapper = new ObjectMapper();

    public Optional<EventoBruto> analisar(String linha, String projeto, Origem origem, String agenteId) {
        if (linha == null || linha.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode no = mapper.readTree(linha);
            if (!no.isObject()) {
                return Optional.empty();
            }
            return Optional.of(new EventoBruto(
                    TipoEvento.de(texto(no, "type")),
                    momento(texto(no, "timestamp")),
                    texto(no, "sessionId"),
                    projeto,
                    origem,
                    agenteId,
                    no));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static String texto(JsonNode no, String campo) {
        JsonNode valor = no.get(campo);
        return valor == null || valor.isNull() ? null : valor.asText();
    }

    private static Instant momento(String bruto) {
        if (bruto == null) {
            return null;
        }
        try {
            return Instant.parse(bruto);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=ParserLinhaTest"
```
Esperado: 4 testes, 0 falhas.

- [ ] **Passo 5: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/leitor src/test/java/br/com/lcsistemas/office/leitor
git commit -m "feat(leitor): parser de linha do transcript

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 3: Leitura incremental do arquivo (tail)

> **Correção aplicada depois da revisão — não reexecute o código abaixo como está.**
> A implementação deste passo tem um defeito crítico: quando uma linha é maior que
> `BLOCO_MAXIMO` (4 MB), nenhum `\n` aparece no bloco lido, o offset não avança e o tail
> trava para sempre naquele arquivo, em silêncio. Transcripts reais passam de 4 MB em
> `tool_result` e `attachment`. A versão em `git` varre adiante em blocos até achar a
> quebra, pula a linha e conta em `linhasIgnoradas()` se ela passar de `LINHA_MAXIMA`
> (64 MB), valida o byte anterior ao offset para detectar troca de arquivo, e preenche o
> buffer em laço no `doFim`. Veja `TailArquivo.java` no repositório, não este trecho.

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/TailArquivo.java`
- Teste: `src/test/java/br/com/lcsistemas/office/leitor/TailArquivoTest.java`

**Interfaces:**
- Consome: nada.
- Produz: `TailArquivo(Path arquivo, long offsetInicial)`,
  `TailArquivo.doFim(Path arquivo, int ultimasLinhas)`,
  `List<String> lerNovasLinhas()`, `long offset()`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.leitor;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TailArquivoTest {

    @TempDir Path pasta;

    private Path arquivoCom(String conteudo) throws IOException {
        Path arquivo = pasta.resolve("sessao.jsonl");
        Files.writeString(arquivo, conteudo, UTF_8);
        return arquivo;
    }

    private void acrescentar(Path arquivo, String texto) throws IOException {
        Files.writeString(arquivo, texto, UTF_8, StandardOpenOption.APPEND);
    }

    @Test
    void le_apenas_o_que_chegou_depois() throws IOException {
        Path arquivo = arquivoCom("a\nb\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("a", "b"), tail.lerNovasLinhas());

        acrescentar(arquivo, "c\n");
        assertEquals(List.of("c"), tail.lerNovasLinhas());
    }

    @Test
    void nao_entrega_linha_sem_quebra_final() throws IOException {
        Path arquivo = arquivoCom("a\nparcial");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("a"), tail.lerNovasLinhas());

        acrescentar(arquivo, "-completa\n");
        assertEquals(List.of("parcial-completa"), tail.lerNovasLinhas());
    }

    @Test
    void preserva_acento_e_emoji() throws IOException {
        Path arquivo = arquivoCom("migração ✅\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("migração ✅"), tail.lerNovasLinhas());
    }

    @Test
    void arquivo_truncado_volta_do_inicio() throws IOException {
        Path arquivo = arquivoCom("linha1\nlinha2\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);
        tail.lerNovasLinhas();

        Files.writeString(arquivo, "novo\n", UTF_8);

        assertEquals(List.of("novo"), tail.lerNovasLinhas());
    }

    @Test
    void do_fim_pega_so_as_ultimas_linhas() throws IOException {
        Path arquivo = arquivoCom("1\n2\n3\n4\n5\n");
        TailArquivo tail = TailArquivo.doFim(arquivo, 2);

        acrescentar(arquivo, "6\n");

        assertEquals(List.of("4", "5", "6"), tail.lerNovasLinhas());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=TailArquivoTest"
```
Esperado: erro de compilação — `TailArquivo` não existe.

- [ ] **Passo 3: Escrever a implementação**

```java
package br.com.lcsistemas.office.leitor;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.READ;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Lê um arquivo que cresce, entregando só linhas completas.
 * Guarda o offset já consumido; nunca devolve linha sem quebra final.
 */
public final class TailArquivo {

    private static final int BLOCO_MAXIMO = 4 * 1024 * 1024;
    private static final byte QUEBRA = (byte) '\n';

    private final Path arquivo;
    private long offset;

    public TailArquivo(Path arquivo, long offsetInicial) {
        this.arquivo = arquivo;
        this.offset = Math.max(0, offsetInicial);
    }

    /** Começa a ler como se as últimas N linhas acabassem de chegar. */
    public static TailArquivo doFim(Path arquivo, int ultimasLinhas) throws IOException {
        long tamanho = Files.size(arquivo);
        long posicao = tamanho;
        int encontradas = 0;
        int bloco = 8192;
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            while (posicao > 0 && encontradas <= ultimasLinhas) {
                long inicio = Math.max(0, posicao - bloco);
                int tamanhoLeitura = (int) (posicao - inicio);
                ByteBuffer buffer = ByteBuffer.allocate(tamanhoLeitura);
                canal.position(inicio);
                canal.read(buffer);
                byte[] dados = buffer.array();
                for (int i = tamanhoLeitura - 1; i >= 0; i--) {
                    if (dados[i] == QUEBRA) {
                        encontradas++;
                        if (encontradas > ultimasLinhas) {
                            return new TailArquivo(arquivo, inicio + i + 1);
                        }
                    }
                }
                posicao = inicio;
            }
        }
        return new TailArquivo(arquivo, 0);
    }

    public long offset() {
        return offset;
    }

    /** Devolve as linhas completas que apareceram desde a última chamada. */
    public List<String> lerNovasLinhas() throws IOException {
        if (!Files.exists(arquivo)) {
            return List.of();
        }
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            long tamanho = canal.size();
            if (tamanho < offset) {
                offset = 0;
            }
            if (tamanho == offset) {
                return List.of();
            }
            int aLer = (int) Math.min(tamanho - offset, BLOCO_MAXIMO);
            ByteBuffer buffer = ByteBuffer.allocate(aLer);
            canal.position(offset);
            int lidos = canal.read(buffer);
            if (lidos <= 0) {
                return List.of();
            }
            byte[] dados = Arrays.copyOf(buffer.array(), lidos);
            int ultimaQuebra = ultimaQuebraEm(dados);
            if (ultimaQuebra < 0) {
                return List.of();
            }
            String texto = new String(dados, 0, ultimaQuebra + 1, UTF_8);
            offset += ultimaQuebra + 1;
            return texto.lines().filter(linha -> !linha.isBlank()).toList();
        }
    }

    private static int ultimaQuebraEm(byte[] dados) {
        for (int i = dados.length - 1; i >= 0; i--) {
            if (dados[i] == QUEBRA) {
                return i;
            }
        }
        return -1;
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=TailArquivoTest"
```
Esperado: 5 testes, 0 falhas.

- [ ] **Passo 5: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/leitor/TailArquivo.java src/test/java/br/com/lcsistemas/office/leitor/TailArquivoTest.java
git commit -m "feat(leitor): tail incremental com linha parcial e truncamento

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 4: Descoberta de sessões e subagentes

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/FonteSessao.java`
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/DescobridorSessoes.java`
- Teste: `src/test/java/br/com/lcsistemas/office/leitor/DescobridorSessoesTest.java`

**Interfaces:**
- Consome: `Origem` da Tarefa 2.
- Produz: `FonteSessao(Path arquivo, String projeto, String sessaoId, Origem origem,
  String agenteId, Instant modificadoEm)` e
  `DescobridorSessoes.descobrir(Path raiz, Duration janela, Instant agora)` →
  `List<FonteSessao>`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DescobridorSessoesTest {

    @TempDir Path raiz;

    private final Instant agora = Instant.parse("2026-11-30T12:00:00Z");

    private Path criar(String caminho, Instant modificado) throws IOException {
        Path arquivo = raiz.resolve(caminho);
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, "{}\n");
        Files.setLastModifiedTime(arquivo, FileTime.from(modificado));
        return arquivo;
    }

    @Test
    void acha_sessao_principal_e_subagente_do_mesmo_projeto() throws IOException {
        criar("C--PROJETOS/s1.jsonl", agora.minus(Duration.ofHours(1)));
        criar("C--PROJETOS/s1/subagents/agent-a99.jsonl", agora.minus(Duration.ofMinutes(5)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertEquals(2, fontes.size());
        FonteSessao principal = fontes.stream()
                .filter(f -> f.origem() == Origem.PRINCIPAL).findFirst().orElseThrow();
        assertEquals("C--PROJETOS", principal.projeto());
        assertEquals("s1", principal.sessaoId());
        assertNull(principal.agenteId());

        FonteSessao sub = fontes.stream()
                .filter(f -> f.origem() == Origem.SUBAGENTE).findFirst().orElseThrow();
        assertEquals("s1", sub.sessaoId());
        assertEquals("agent-a99", sub.agenteId());
    }

    @Test
    void ignora_arquivo_fora_da_janela() throws IOException {
        criar("C--PROJETOS/antigo.jsonl", agora.minus(Duration.ofDays(9)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertTrue(fontes.isEmpty());
    }

    @Test
    void raiz_inexistente_devolve_lista_vazia() {
        List<FonteSessao> fontes = DescobridorSessoes.descobrir(
                raiz.resolve("nao-existe"), Duration.ofHours(24), agora);

        assertTrue(fontes.isEmpty());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=DescobridorSessoesTest"
```
Esperado: erro de compilação.

- [ ] **Passo 3: Escrever a implementação**

```java
package br.com.lcsistemas.office.leitor;

import java.nio.file.Path;
import java.time.Instant;

/** Um arquivo .jsonl que vale a pena acompanhar. */
public record FonteSessao(
        Path arquivo,
        String projeto,
        String sessaoId,
        Origem origem,
        String agenteId,
        Instant modificadoEm) {

    public String chave() {
        return projeto + "/" + sessaoId + "/" + (agenteId == null ? "principal" : agenteId);
    }
}
```

```java
package br.com.lcsistemas.office.leitor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Varre a pasta de projetos do Claude Code e lista os arquivos dentro da janela de tempo. */
public final class DescobridorSessoes {

    private DescobridorSessoes() {
    }

    public static List<FonteSessao> descobrir(Path raiz, Duration janela, Instant agora) {
        if (!Files.isDirectory(raiz)) {
            return List.of();
        }
        Instant corte = agora.minus(janela);
        List<FonteSessao> fontes = new ArrayList<>();
        try (Stream<Path> projetos = Files.list(raiz)) {
            projetos.filter(Files::isDirectory).forEach(projeto -> {
                fontes.addAll(principaisDe(projeto, corte));
                fontes.addAll(subagentesDe(projeto, corte));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(fontes);
    }

    private static List<FonteSessao> principaisDe(Path projeto, Instant corte) {
        try (Stream<Path> arquivos = Files.list(projeto)) {
            return arquivos
                    .filter(a -> a.getFileName().toString().endsWith(".jsonl"))
                    .filter(a -> dentroDaJanela(a, corte))
                    .map(a -> new FonteSessao(
                            a,
                            projeto.getFileName().toString(),
                            semExtensao(a),
                            Origem.PRINCIPAL,
                            null,
                            modificadoEm(a)))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static List<FonteSessao> subagentesDe(Path projeto, Instant corte) {
        List<FonteSessao> fontes = new ArrayList<>();
        try (Stream<Path> sessoes = Files.list(projeto)) {
            sessoes.filter(Files::isDirectory).forEach(pastaSessao -> {
                Path subagentes = pastaSessao.resolve("subagents");
                if (!Files.isDirectory(subagentes)) {
                    return;
                }
                try (Stream<Path> arquivos = Files.list(subagentes)) {
                    arquivos.filter(a -> a.getFileName().toString().endsWith(".jsonl"))
                            .filter(a -> dentroDaJanela(a, corte))
                            .forEach(a -> fontes.add(new FonteSessao(
                                    a,
                                    projeto.getFileName().toString(),
                                    pastaSessao.getFileName().toString(),
                                    Origem.SUBAGENTE,
                                    semExtensao(a),
                                    modificadoEm(a))));
                } catch (IOException ignorado) {
                    // pasta sumiu entre a listagem e a leitura: ignora
                }
            });
        } catch (IOException e) {
            return List.of();
        }
        return fontes;
    }

    private static boolean dentroDaJanela(Path arquivo, Instant corte) {
        return modificadoEm(arquivo).isAfter(corte);
    }

    private static Instant modificadoEm(Path arquivo) {
        try {
            return Files.getLastModifiedTime(arquivo).toInstant();
        } catch (IOException e) {
            return Instant.EPOCH;
        }
    }

    private static String semExtensao(Path arquivo) {
        String nome = arquivo.getFileName().toString();
        return nome.substring(0, nome.length() - ".jsonl".length());
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=DescobridorSessoesTest"
```
Esperado: 3 testes, 0 falhas.

- [ ] **Passo 5: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/leitor src/test/java/br/com/lcsistemas/office/leitor/DescobridorSessoesTest.java
git commit -m "feat(leitor): descoberta de sessoes e subagentes por janela de tempo

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 5: Leitor do escritório (junta descoberta e tail)

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/leitor/LeitorEscritorio.java`
- Teste: `src/test/java/br/com/lcsistemas/office/leitor/LeitorEscritorioTest.java`

**Interfaces:**
- Consome: `DescobridorSessoes`, `TailArquivo`, `ParserLinha`.
- Produz: `LeitorEscritorio(Path raiz, Duration janela, int ultimasLinhas)` e
  `List<EventoBruto> coletar(Instant agora)`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeitorEscritorioTest {

    @TempDir Path raiz;

    private static final String LINHA_USUARIO =
            "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n";
    private static final String LINHA_ASSISTENTE =
            "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:05Z\"}\n";

    @Test
    void coleta_so_o_que_e_novo_a_cada_chamada() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, LINHA_USUARIO);

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);
        Instant agora = Instant.now();

        List<EventoBruto> primeira = leitor.coletar(agora);
        assertEquals(1, primeira.size());
        assertEquals(TipoEvento.USUARIO, primeira.get(0).tipo());

        assertTrue(leitor.coletar(agora).isEmpty());

        Files.writeString(arquivo, LINHA_ASSISTENTE, StandardOpenOption.APPEND);
        List<EventoBruto> terceira = leitor.coletar(agora);
        assertEquals(1, terceira.size());
        assertEquals(TipoEvento.ASSISTENTE, terceira.get(0).tipo());
    }

    @Test
    void marca_a_origem_do_subagente() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1/subagents/agent-a7.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, LINHA_ASSISTENTE);

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

        EventoBruto evento = leitor.coletar(Instant.now()).get(0);
        assertEquals(Origem.SUBAGENTE, evento.origem());
        assertEquals("agent-a7", evento.agenteId());
        assertEquals("agent-a7", evento.trabalhadorId());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=LeitorEscritorioTest"
```
Esperado: erro de compilação.

- [ ] **Passo 3: Escrever a implementação**

```java
package br.com.lcsistemas.office.leitor;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Orquestra a leitura: descobre os arquivos da janela, mantém um tail por arquivo
 * e devolve os eventos novos em ordem de chegada.
 */
public final class LeitorEscritorio {

    private final Path raiz;
    private final Duration janela;
    private final int ultimasLinhas;
    private final ParserLinha parser = new ParserLinha();
    private final Map<String, TailArquivo> tails = new HashMap<>();

    public LeitorEscritorio(Path raiz, Duration janela, int ultimasLinhas) {
        this.raiz = raiz;
        this.janela = janela;
        this.ultimasLinhas = ultimasLinhas;
    }

    public List<EventoBruto> coletar(Instant agora) {
        List<EventoBruto> novos = new ArrayList<>();
        for (FonteSessao fonte : DescobridorSessoes.descobrir(raiz, janela, agora)) {
            TailArquivo tail = tails.computeIfAbsent(fonte.chave(), chave -> abrir(fonte));
            if (tail == null) {
                continue;
            }
            try {
                for (String linha : tail.lerNovasLinhas()) {
                    parser.analisar(linha, fonte.projeto(), fonte.origem(), fonte.agenteId())
                            .map(evento -> comSessao(evento, fonte))
                            .ifPresent(novos::add);
                }
            } catch (IOException e) {
                // arquivo pode estar sendo gravado agora: tenta de novo no próximo ciclo
            }
        }
        novos.sort(Comparator.comparing(EventoBruto::momento,
                Comparator.nullsFirst(Comparator.naturalOrder())));
        return List.copyOf(novos);
    }

    private TailArquivo abrir(FonteSessao fonte) {
        try {
            return TailArquivo.doFim(fonte.arquivo(), ultimasLinhas);
        } catch (IOException e) {
            return null;
        }
    }

    /** A linha do subagente não traz o sessionId do pai; o caminho traz. */
    private static EventoBruto comSessao(EventoBruto evento, FonteSessao fonte) {
        if (evento.sessaoId() != null && fonte.origem() == Origem.PRINCIPAL) {
            return evento;
        }
        return new EventoBruto(evento.tipo(), evento.momento(), fonte.sessaoId(),
                evento.projeto(), evento.origem(), evento.agenteId(), evento.payload());
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=LeitorEscritorioTest"
```
Esperado: 2 testes, 0 falhas.

- [ ] **Passo 5: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/leitor/LeitorEscritorio.java src/test/java/br/com/lcsistemas/office/leitor/LeitorEscritorioTest.java
git commit -m "feat(leitor): coleta incremental de todas as sessoes da janela

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 6: Modelo de domínio e regras de atividade

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Atividade.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Papel.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/TipoFala.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Fala.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/EventoResumo.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Trabalhador.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Sala.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Andar.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Predio.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/RegrasAtividade.java`
- Teste: `src/test/java/br/com/lcsistemas/office/mundo/RegrasAtividadeTest.java`

**Interfaces:**
- Consome: `EventoBruto` da Tarefa 2.
- Produz: os `record` acima e
  `RegrasAtividade.interpretar(EventoBruto)` → `Optional<RegrasAtividade.Leitura>`,
  onde `Leitura(Atividade atividade, String falaReal, String subagenteDespachado,
  String subagenteConcluido)`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.ParserLinha;
import org.junit.jupiter.api.Test;

class RegrasAtividadeTest {

    private final ParserLinha parser = new ParserLinha();

    private EventoBruto evento(String json) {
        return parser.analisar(json, "C--PROJETOS", Origem.PRINCIPAL, null).orElseThrow();
    }

    private String assistenteComFerramenta(String nome) {
        return "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"" + nome
                + "\",\"input\":{}}]}}";
    }

    @Test
    void bash_vira_rodando_comando() {
        RegrasAtividade.Leitura leitura =
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Bash"))).orElseThrow();

        assertEquals(Atividade.RODANDO_COMANDO, leitura.atividade());
    }

    @Test
    void read_vira_lendo() {
        assertEquals(Atividade.LENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Read")))
                        .orElseThrow().atividade());
    }

    @Test
    void edit_vira_escrevendo() {
        assertEquals(Atividade.ESCREVENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Edit")))
                        .orElseThrow().atividade());
    }

    @Test
    void ferramenta_de_navegador_vira_telefone() {
        assertEquals(Atividade.NO_TELEFONE,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("WebFetch")))
                        .orElseThrow().atividade());
    }

    @Test
    void agent_despacha_subagente_com_o_briefing_no_balao() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Agent\",\"id\":\"t1\","
                + "\"input\":{\"description\":\"Ler repo\",\"subagent_type\":\"web-fetch\"}}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.DESPACHANDO, leitura.atividade());
        assertEquals("web-fetch", leitura.subagenteDespachado());
        assertTrue(leitura.falaReal().contains("Ler repo"));
    }

    @Test
    void texto_do_assistente_vira_fala_real_cortada() {
        String longo = "a".repeat(400);
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"" + longo + "\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.FALANDO, leitura.atividade());
        assertTrue(leitura.falaReal().length() <= RegrasAtividade.LIMITE_FALA + 1);
    }

    @Test
    void thinking_vira_pensando_sem_texto() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"thinking\",\"thinking\":\"segredo\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.PENSANDO, leitura.atividade());
        assertNull(leitura.falaReal());
    }

    @Test
    void tipo_desconhecido_nao_produz_leitura() {
        assertTrue(RegrasAtividade.interpretar(
                evento("{\"type\":\"atis-latch\",\"sessionId\":\"s1\"}")).isEmpty());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=RegrasAtividadeTest"
```
Esperado: erro de compilação.

- [ ] **Passo 3: Escrever os tipos do domínio**

```java
package br.com.lcsistemas.office.mundo;

/** O que o boneco está fazendo agora. */
public enum Atividade {
    LENDO, ESCREVENDO, RODANDO_COMANDO, NO_TELEFONE, DESPACHANDO,
    PENSANDO, FALANDO, ESPERANDO, OCIOSO
}
```

```java
package br.com.lcsistemas.office.mundo;

public enum Papel { PRINCIPAL, SUBAGENTE }
```

```java
package br.com.lcsistemas.office.mundo;

/** REAL veio do transcript; AMBIENTE é enfeite gerado pelo app. */
public enum TipoFala { REAL, AMBIENTE }
```

```java
package br.com.lcsistemas.office.mundo;

import java.time.Instant;

public record Fala(String texto, TipoFala tipo, Instant em) {

    public static Fala real(String texto, Instant em) {
        return new Fala(texto, TipoFala.REAL, em);
    }

    public boolean expirou(Instant agora, java.time.Duration duracao) {
        return em == null || em.plus(duracao).isBefore(agora);
    }
}
```

```java
package br.com.lcsistemas.office.mundo;

import java.time.Instant;

/** Linha do histórico mostrada no painel lateral. */
public record EventoResumo(Instant momento, Atividade atividade, String texto) {
}
```

```java
package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record Trabalhador(
        String id,
        String nome,
        Papel papel,
        Atividade atividade,
        Fala fala,
        Instant ultimoEvento,
        List<EventoResumo> historico) {

    public static final int LIMITE_HISTORICO = 200;

    public static Trabalhador principal(Instant em) {
        return new Trabalhador("principal", "principal", Papel.PRINCIPAL,
                Atividade.ESPERANDO, null, em, List.of());
    }

    public static Trabalhador subagente(String id, String nome, Instant em) {
        return new Trabalhador(id, nome, Papel.SUBAGENTE,
                Atividade.ESPERANDO, null, em, List.of());
    }

    public Trabalhador com(Atividade novaAtividade, Fala novaFala, Instant em) {
        List<EventoResumo> novo = new ArrayList<>(historico);
        novo.add(new EventoResumo(em, novaAtividade, novaFala == null ? null : novaFala.texto()));
        while (novo.size() > LIMITE_HISTORICO) {
            novo.remove(0);
        }
        return new Trabalhador(id, nome, papel, novaAtividade,
                novaFala == null ? fala : novaFala, em, List.copyOf(novo));
    }

    public Trabalhador comAtividade(Atividade novaAtividade) {
        return new Trabalhador(id, nome, papel, novaAtividade, fala, ultimoEvento, historico);
    }
}
```

```java
package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.List;

public record Sala(
        String sessaoId,
        String titulo,
        Instant ultimoEvento,
        List<Trabalhador> trabalhadores) {

    public Trabalhador principal() {
        return trabalhadores.stream()
                .filter(t -> t.papel() == Papel.PRINCIPAL)
                .findFirst()
                .orElseThrow();
    }
}
```

```java
package br.com.lcsistemas.office.mundo;

import java.util.List;

public record Andar(String id, String nome, List<Sala> salas) {
}
```

```java
package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.List;

public record Predio(Instant atualizadoEm, List<Andar> andares) {

    public static Predio vazio() {
        return new Predio(Instant.EPOCH, List.of());
    }

    public int totalDeSalas() {
        return andares.stream().mapToInt(a -> a.salas().size()).sum();
    }
}
```

- [ ] **Passo 4: Escrever as regras**

```java
package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.TipoEvento;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;

/** Traduz uma linha do transcript no que o boneco passa a fazer. Tabela da spec, seção 4. */
public final class RegrasAtividade {

    public static final int LIMITE_FALA = 160;

    /** Resultado da leitura de um evento. Campos nulos significam "nada a dizer". */
    public record Leitura(
            Atividade atividade,
            String falaReal,
            String subagenteDespachado,
            String subagenteConcluido) {
    }

    private RegrasAtividade() {
    }

    public static Optional<Leitura> interpretar(EventoBruto evento) {
        return switch (evento.tipo()) {
            case USUARIO, FILA -> Optional.of(new Leitura(
                    Atividade.ESPERANDO, cortar(textoDoUsuario(evento)), null, null));
            case ASSISTENTE -> doAssistente(evento);
            default -> Optional.empty();
        };
    }

    private static Optional<Leitura> doAssistente(EventoBruto evento) {
        JsonNode conteudo = evento.payload().path("message").path("content");
        if (!conteudo.isArray()) {
            return Optional.empty();
        }
        Leitura ultima = null;
        for (JsonNode bloco : conteudo) {
            String tipo = bloco.path("type").asText("");
            ultima = switch (tipo) {
                case "thinking" -> new Leitura(Atividade.PENSANDO, null, null, null);
                case "text" -> new Leitura(Atividade.FALANDO,
                        cortar(bloco.path("text").asText("")), null, null);
                case "tool_use" -> deFerramenta(bloco);
                default -> ultima;
            };
        }
        return Optional.ofNullable(ultima);
    }

    private static Leitura deFerramenta(JsonNode bloco) {
        String nome = bloco.path("name").asText("");
        if (nome.equals("Agent") || nome.equals("Task")) {
            String tipoAgente = bloco.path("input").path("subagent_type").asText("general-purpose");
            String descricao = bloco.path("input").path("description").asText(nome);
            return new Leitura(Atividade.DESPACHANDO,
                    cortar(tipoAgente + ": " + descricao), tipoAgente, null);
        }
        Atividade atividade = atividadeDe(nome);
        return new Leitura(atividade, cortar(rotuloDe(nome, bloco)), null, null);
    }

    private static Atividade atividadeDe(String nome) {
        if (nome.startsWith("mcp__Claude_Browser") || nome.startsWith("mcp__claude-in-chrome")
                || nome.equals("WebFetch") || nome.equals("WebSearch")) {
            return Atividade.NO_TELEFONE;
        }
        return switch (nome) {
            case "Read", "Grep", "Glob", "NotebookRead" -> Atividade.LENDO;
            case "Write", "Edit", "NotebookEdit" -> Atividade.ESCREVENDO;
            case "Bash", "PowerShell" -> Atividade.RODANDO_COMANDO;
            default -> Atividade.FALANDO;
        };
    }

    private static String rotuloDe(String nome, JsonNode bloco) {
        JsonNode entrada = bloco.path("input");
        if (entrada.hasNonNull("description")) {
            return nome + ": " + entrada.get("description").asText();
        }
        if (entrada.hasNonNull("file_path")) {
            return nome + ": " + entrada.get("file_path").asText();
        }
        return nome;
    }

    private static String textoDoUsuario(EventoBruto evento) {
        JsonNode conteudo = evento.payload().path("message").path("content");
        if (conteudo.isTextual()) {
            return conteudo.asText();
        }
        if (conteudo.isArray()) {
            for (JsonNode bloco : conteudo) {
                if (bloco.path("type").asText("").equals("text")) {
                    return bloco.path("text").asText("");
                }
            }
        }
        return evento.payload().path("content").asText("nova tarefa");
    }

    private static String cortar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.replaceAll("\\s+", " ").trim();
        return limpo.length() <= LIMITE_FALA ? limpo : limpo.substring(0, LIMITE_FALA) + "…";
    }
}
```

- [ ] **Passo 5: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=RegrasAtividadeTest"
```
Esperado: 8 testes, 0 falhas.

- [ ] **Passo 6: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/mundo src/test/java/br/com/lcsistemas/office/mundo
git commit -m "feat(mundo): modelo imutavel e regras de atividade

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 7: O mundo que aplica os eventos

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/Mundo.java`
- Teste: `src/test/java/br/com/lcsistemas/office/mundo/MundoTest.java`

**Interfaces:**
- Consome: `EventoBruto`, `RegrasAtividade`, os `record` da Tarefa 6.
- Produz: `Mundo(Duration tempoParaOcioso)`, `void aplicar(List<EventoBruto>)`,
  `void avancarRelogio(Instant)`, `Predio retrato()`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.ParserLinha;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MundoTest {

    private final ParserLinha parser = new ParserLinha();
    private final Instant t0 = Instant.parse("2026-11-30T11:00:00Z");

    private EventoBruto principal(String json) {
        return parser.analisar(json, "C--PROJETOS", Origem.PRINCIPAL, null).orElseThrow();
    }

    private EventoBruto doSubagente(String json, String agente) {
        return parser.analisar(json, "C--PROJETOS", Origem.SUBAGENTE, agente).orElseThrow();
    }

    @Test
    void primeiro_evento_cria_andar_sala_e_principal() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        Predio predio = mundo.retrato();
        assertEquals(1, predio.andares().size());
        assertEquals("C--PROJETOS", predio.andares().get(0).id());
        assertEquals(1, predio.totalDeSalas());
        assertEquals(Papel.PRINCIPAL, predio.andares().get(0).salas().get(0)
                .trabalhadores().get(0).papel());
    }

    @Test
    void titulo_vira_placa_da_sala() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(
                principal("{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}"),
                principal("{\"type\":\"custom-title\",\"customTitle\":\"Projeto A\",\"sessionId\":\"s1\"}")));

        assertEquals("Projeto A", mundo.retrato().andares().get(0).salas().get(0).titulo());
    }

    @Test
    void linha_de_subagente_cria_o_segundo_trabalhador() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(
                principal("{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}"),
                doSubagente("{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:02Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Read\",\"input\":{}}]}}",
                        "agent-a7")));

        Sala sala = mundo.retrato().andares().get(0).salas().get(0);
        assertEquals(2, sala.trabalhadores().size());
        Trabalhador sub = sala.trabalhadores().stream()
                .filter(t -> t.papel() == Papel.SUBAGENTE).findFirst().orElseThrow();
        assertEquals("agent-a7", sub.id());
        assertEquals(Atividade.LENDO, sub.atividade());
    }

    @Test
    void sem_evento_o_trabalhador_fica_ocioso() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        mundo.avancarRelogio(t0.plus(Duration.ofMinutes(11)));

        assertEquals(Atividade.OCIOSO,
                mundo.retrato().andares().get(0).salas().get(0).principal().atividade());
    }

    @Test
    void retrato_e_estavel_entre_chamadas_sem_evento() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        Predio primeiro = mundo.retrato();
        Predio segundo = mundo.retrato();

        assertSame(primeiro, segundo);
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=MundoTest"
```
Esperado: erro de compilação.

- [ ] **Passo 3: Escrever a implementação**

```java
package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.TipoEvento;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Guarda o estado do escritório e publica um retrato imutável.
 * Só esta classe muda estado; tudo que sai dela é cópia.
 */
public final class Mundo {

    private final Duration tempoParaOcioso;
    private final Map<String, Map<String, SalaEmConstrucao>> andares = new LinkedHashMap<>();
    private Predio retrato = Predio.vazio();
    private boolean sujo = true;
    private Instant relogio = Instant.EPOCH;

    public Mundo(Duration tempoParaOcioso) {
        this.tempoParaOcioso = tempoParaOcioso;
    }

    public void aplicar(List<EventoBruto> eventos) {
        for (EventoBruto evento : eventos) {
            aplicarUm(evento);
        }
    }

    public void avancarRelogio(Instant agora) {
        relogio = agora;
        for (Map<String, SalaEmConstrucao> salas : andares.values()) {
            for (SalaEmConstrucao sala : salas.values()) {
                if (sala.marcarOciosos(agora, tempoParaOcioso)) {
                    sujo = true;
                }
            }
        }
    }

    public Predio retrato() {
        if (!sujo) {
            return retrato;
        }
        List<Andar> lista = new ArrayList<>();
        andares.forEach((id, salas) -> {
            List<Sala> salasProntas = salas.values().stream().map(SalaEmConstrucao::congelar).toList();
            lista.add(new Andar(id, nomeLegivel(id), salasProntas));
        });
        retrato = new Predio(relogio, List.copyOf(lista));
        sujo = false;
        return retrato;
    }

    private void aplicarUm(EventoBruto evento) {
        if (evento.sessaoId() == null || evento.projeto() == null) {
            return;
        }
        Instant em = evento.momento() == null ? relogio : evento.momento();
        if (em.isAfter(relogio)) {
            relogio = em;
        }
        SalaEmConstrucao sala = andares
                .computeIfAbsent(evento.projeto(), p -> new LinkedHashMap<>())
                .computeIfAbsent(evento.sessaoId(), s -> new SalaEmConstrucao(s, em));

        if (evento.tipo() == TipoEvento.TITULO) {
            sala.titulo(tituloDe(evento));
            sujo = true;
            return;
        }
        RegrasAtividade.interpretar(evento).ifPresent(leitura -> {
            String quem = evento.origem() == Origem.PRINCIPAL ? "principal" : evento.agenteId();
            sala.aplicar(quem, evento.origem(), leitura, em);
            sujo = true;
        });
    }

    private static String tituloDe(EventoBruto evento) {
        for (String campo : List.of("customTitle", "aiTitle", "agentName")) {
            if (evento.payload().hasNonNull(campo)) {
                return evento.payload().get(campo).asText();
            }
        }
        return null;
    }

    private static String nomeLegivel(String idProjeto) {
        return idProjeto.replace("--", ":\\").replace('-', '\\');
    }

    /** Estado mutável interno; nunca escapa. */
    private static final class SalaEmConstrucao {
        private final String sessaoId;
        private final Map<String, Trabalhador> trabalhadores = new LinkedHashMap<>();
        private String titulo;
        private Instant ultimoEvento;

        SalaEmConstrucao(String sessaoId, Instant em) {
            this.sessaoId = sessaoId;
            this.titulo = sessaoId;
            this.ultimoEvento = em;
            trabalhadores.put("principal", Trabalhador.principal(em));
        }

        void titulo(String novo) {
            if (novo != null && !novo.isBlank()) {
                this.titulo = novo;
            }
        }

        void aplicar(String quem, Origem origem, RegrasAtividade.Leitura leitura, Instant em) {
            Trabalhador atual = trabalhadores.computeIfAbsent(quem, id ->
                    origem == Origem.PRINCIPAL
                            ? Trabalhador.principal(em)
                            : Trabalhador.subagente(id, id, em));
            Fala fala = leitura.falaReal() == null ? null : Fala.real(leitura.falaReal(), em);
            trabalhadores.put(quem, atual.com(leitura.atividade(), fala, em));
            if (leitura.subagenteDespachado() != null) {
                String id = "despachado-" + leitura.subagenteDespachado();
                trabalhadores.putIfAbsent(id,
                        Trabalhador.subagente(id, leitura.subagenteDespachado(), em));
            }
            ultimoEvento = em;
        }

        boolean marcarOciosos(Instant agora, Duration limite) {
            boolean mudou = false;
            for (Map.Entry<String, Trabalhador> entrada : trabalhadores.entrySet()) {
                Trabalhador t = entrada.getValue();
                boolean passouDoTempo = t.ultimoEvento() != null
                        && t.ultimoEvento().plus(limite).isBefore(agora);
                if (passouDoTempo && t.atividade() != Atividade.OCIOSO) {
                    entrada.setValue(t.comAtividade(Atividade.OCIOSO));
                    mudou = true;
                }
            }
            return mudou;
        }

        Sala congelar() {
            return new Sala(sessaoId, titulo, ultimoEvento, List.copyOf(trabalhadores.values()));
        }
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=MundoTest"
```
Esperado: 5 testes, 0 falhas.

- [ ] **Passo 5: Rodar a suíte inteira e conferir cobertura por inspeção**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test
```
Esperado: todos os testes passam. Se alguma classe de `leitor` ou `mundo` não tiver teste,
escrever antes de seguir.

- [ ] **Passo 6: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/mundo/Mundo.java src/test/java/br/com/lcsistemas/office/mundo/MundoTest.java
git commit -m "feat(mundo): aplicacao de eventos, ociosidade e retrato imutavel

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 8: Publicador e ciclo de leitura

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/PublicadorMundo.java`
- Criar: `src/main/java/br/com/lcsistemas/office/mundo/CicloLeitura.java`
- Criar: `src/main/java/br/com/lcsistemas/office/app/Config.java`
- Teste: `src/test/java/br/com/lcsistemas/office/mundo/CicloLeituraTest.java`

**Interfaces:**
- Consome: `LeitorEscritorio`, `Mundo`, `Predio`.
- Produz: `PublicadorMundo.ultimo()` → `Predio`, `PublicadorMundo.publicar(Predio)`;
  `CicloLeitura(LeitorEscritorio, Mundo, PublicadorMundo)` com `void tick(Instant)`,
  `void iniciar(Duration intervalo)` e `void parar()`;
  `Config.raizPadrao()`, `Config.JANELA_PADRAO`, `Config.OCIOSO_PADRAO`,
  `Config.INTERVALO_PADRAO`, `Config.ULTIMAS_LINHAS`.

- [ ] **Passo 1: Escrever o teste que falha**

```java
package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CicloLeituraTest {

    @TempDir Path raiz;

    @Test
    void um_tick_le_o_arquivo_e_publica_o_predio() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo,
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n");

        PublicadorMundo publicador = new PublicadorMundo();
        CicloLeitura ciclo = new CicloLeitura(
                new LeitorEscritorio(raiz, Duration.ofDays(3650), 200),
                new Mundo(Duration.ofMinutes(10)),
                publicador);

        assertEquals(0, publicador.ultimo().totalDeSalas());

        ciclo.tick(Instant.parse("2026-11-30T11:00:01Z"));

        assertEquals(1, publicador.ultimo().totalDeSalas());
    }
}
```

- [ ] **Passo 2: Rodar e ver falhar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=CicloLeituraTest"
```
Esperado: erro de compilação.

- [ ] **Passo 3: Escrever a implementação**

```java
package br.com.lcsistemas.office.mundo;

import java.util.concurrent.atomic.AtomicReference;

/** Ponte entre a thread que lê e a thread que desenha. Troca por referência, sem trava. */
public final class PublicadorMundo {

    private final AtomicReference<Predio> atual = new AtomicReference<>(Predio.vazio());

    public Predio ultimo() {
        return atual.get();
    }

    public void publicar(Predio predio) {
        atual.set(predio);
    }
}
```

```java
package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Lê, aplica e publica em intervalo fixo, fora da thread de render. */
public final class CicloLeitura {

    private final LeitorEscritorio leitor;
    private final Mundo mundo;
    private final PublicadorMundo publicador;
    private ScheduledExecutorService executor;

    public CicloLeitura(LeitorEscritorio leitor, Mundo mundo, PublicadorMundo publicador) {
        this.leitor = leitor;
        this.mundo = mundo;
        this.publicador = publicador;
    }

    public void tick(Instant agora) {
        mundo.aplicar(leitor.coletar(agora));
        mundo.avancarRelogio(agora);
        publicador.publicar(mundo.retrato());
    }

    public void iniciar(Duration intervalo) {
        executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "lc-office-leitor");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(
                () -> {
                    try {
                        tick(Instant.now());
                    } catch (RuntimeException e) {
                        System.err.println("falha no ciclo de leitura: " + e.getMessage());
                    }
                },
                0, intervalo.toMillis(), TimeUnit.MILLISECONDS);
    }

    public void parar() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
```

```java
package br.com.lcsistemas.office.app;

import java.nio.file.Path;
import java.time.Duration;

/** Parâmetros do app num lugar só. */
public final class Config {

    public static final Duration JANELA_PADRAO = Duration.ofHours(24);
    public static final Duration OCIOSO_PADRAO = Duration.ofMinutes(10);
    public static final Duration INTERVALO_PADRAO = Duration.ofMillis(500);
    public static final int ULTIMAS_LINHAS = 200;
    public static final int MAXIMO_DE_SALAS_VISIVEIS = 12;

    private Config() {
    }

    /** Pasta de projetos do Claude Code; pode ser trocada por -Dlcoffice.raiz=... */
    public static Path raizPadrao() {
        String informada = System.getProperty("lcoffice.raiz");
        if (informada != null && !informada.isBlank()) {
            return Path.of(informada);
        }
        return Path.of(System.getProperty("user.home"), ".claude", "projects");
    }
}
```

- [ ] **Passo 4: Rodar e ver passar**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=CicloLeituraTest"
```
Esperado: 1 teste, 0 falhas.

- [ ] **Passo 5: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/mundo/PublicadorMundo.java src/main/java/br/com/lcsistemas/office/mundo/CicloLeitura.java src/main/java/br/com/lcsistemas/office/app/Config.java src/test/java/br/com/lcsistemas/office/mundo/CicloLeituraTest.java
git commit -m "feat(mundo): ciclo de leitura em thread propria com publicacao atomica

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 9: A sala em 3D

**Arquivos:**
- Criar: `src/main/resources/office-assets/models/furniture/` (17 modelos)
- Criar: `assets/TERCEIROS.md`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/BonecoCapsula.java`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/BalaoFala.java`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/MontadorSala.java`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/AplicacaoEscritorio.java`

**Interfaces:**
- Consome: `Predio`, `Sala`, `Trabalhador`, `Atividade`, `PublicadorMundo`.
- Produz: `MontadorSala.montar(AssetManager, Sala, int indice)` → `Node` com userData
  `"sessaoId"`; `BonecoCapsula.criar(AssetManager, Trabalhador)` → `Node` com userData
  `"trabalhadorId"`; `BalaoFala.criar(AssetManager, Fala)` → `Node`;
  `AplicacaoEscritorio(PublicadorMundo)`.

- [ ] **Passo 1: Baixar os móveis**

```powershell
$modelos = @('bookcaseClosed','chairDesk','chairModernCushion','computerScreen','desk','deskCorner','kitchenCabinet','kitchenCoffeeMachine','kitchenFridgeSmall','lampRoundFloor','loungeDesignChair','loungeSofa','plantSmall1','pottedPlant','table','tableCoffee','tableRound'); foreach ($m in $modelos) { curl.exe -L -o "src\main\resources\office-assets\models\furniture\$m.glb" "https://raw.githubusercontent.com/iamlukethedev/Hermes3D/main/public/office-assets/models/furniture/$m.glb" }
```

Conferir: `Get-ChildItem src\main\resources\office-assets\models\furniture\*.glb | Measure-Object`
deve indicar 17 arquivos, nenhum com 0 bytes.

> Spec §9 prefere os originais do Kenney. Baixar do Hermes3D é o caminho rápido e é
> permitido pela licença MIT dele; a troca pelos originais pode ser feita depois sem mudar
> uma linha de código, porque os nomes dos arquivos são os mesmos.

- [ ] **Passo 2: Registrar a atribuição**

Criar `assets/TERCEIROS.md`:

```markdown
# Assets de terceiros

## Mobiliário (`office-assets/models/furniture/*.glb`)
Obtidos do projeto Hermes3D (https://github.com/iamlukethedev/Hermes3D), licença MIT,
Copyright (c) 2026 Luke The Dev. A nomenclatura corresponde ao Furniture Kit do Kenney
(https://kenney.nl/assets/furniture-kit), publicado em CC0.
```

- [ ] **Passo 3: Escrever o boneco**

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Papel;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/** O trabalhador da fase 1: cápsula com crachá. */
public final class BonecoCapsula {

    private BonecoCapsula() {
    }

    public static Node criar(AssetManager assetManager, Trabalhador trabalhador) {
        Node no = new Node("boneco-" + trabalhador.id());
        no.setUserData("trabalhadorId", trabalhador.id());

        ColorRGBA cor = corDe(trabalhador);
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", cor);
        material.setColor("Ambient", cor.mult(0.5f));

        Geometry tronco = new Geometry("tronco", new Cylinder(8, 16, 0.22f, 0.8f, true));
        tronco.setMaterial(material);
        tronco.rotate(FastMath.HALF_PI, 0, 0);
        tronco.setLocalTranslation(0, 0.4f, 0);
        no.attachChild(tronco);

        Geometry cabeca = new Geometry("cabeca", new Sphere(12, 12, 0.2f));
        cabeca.setMaterial(material);
        cabeca.setLocalTranslation(0, 0.95f, 0);
        no.attachChild(cabeca);

        no.attachChild(cracha(assetManager, trabalhador));
        return no;
    }

    private static Node cracha(AssetManager assetManager, Trabalhador trabalhador) {
        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.16f);
        texto.setColor(ColorRGBA.White);
        texto.setText(trabalhador.nome());
        texto.setLocalTranslation(-texto.getLineWidth() / 2f, 1.5f, 0);

        Node suporte = new Node("cracha");
        suporte.attachChild(texto);
        suporte.addControl(new BillboardControl());
        return suporte;
    }

    private static ColorRGBA corDe(Trabalhador trabalhador) {
        if (trabalhador.atividade() == Atividade.OCIOSO) {
            return new ColorRGBA(0.35f, 0.35f, 0.40f, 1f);
        }
        return trabalhador.papel() == Papel.PRINCIPAL
                ? new ColorRGBA(0.20f, 0.55f, 0.95f, 1f)
                : new ColorRGBA(0.95f, 0.65f, 0.20f, 1f);
    }
}
```

- [ ] **Passo 4: Escrever o balão**

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Fala;
import br.com.lcsistemas.office.mundo.TipoFala;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Quad;

/** Balão branco para fala real, cinza em itálico para papo de ambiente. */
public final class BalaoFala {

    private BalaoFala() {
    }

    public static Node criar(AssetManager assetManager, Fala fala) {
        Node no = new Node("balao");

        Geometry fundo = new Geometry("fundo", new Quad(2.4f, 0.9f));
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", fala.tipo() == TipoFala.REAL
                ? new ColorRGBA(1f, 1f, 1f, 0.88f)
                : new ColorRGBA(0.45f, 0.45f, 0.45f, 0.55f));
        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        fundo.setMaterial(material);
        fundo.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        fundo.setLocalTranslation(-1.2f, 0f, 0f);
        no.attachChild(fundo);

        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.14f);
        texto.setColor(fala.tipo() == TipoFala.REAL
                ? ColorRGBA.Black
                : new ColorRGBA(0.9f, 0.9f, 0.9f, 1f));
        texto.setBox(new Rectangle(0, 0, 2.3f, 0.85f));
        texto.setText(fala.tipo() == TipoFala.REAL ? fala.texto() : "~ " + fala.texto());
        texto.setLocalTranslation(-1.15f, 0.82f, 0.01f);
        no.attachChild(texto);

        no.setLocalTranslation(0, 1.9f, 0);
        no.addControl(new BillboardControl());
        return no;
    }
}
```

- [ ] **Passo 5: Escrever o montador da sala**

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Sala;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Box;

/** Monta uma sala: piso, placa na porta e uma estação de trabalho por trabalhador. */
public final class MontadorSala {

    private static final float LARGURA = 6f;
    private static final float ESPACO_ENTRE_SALAS = 7.5f;
    private static final int SALAS_POR_FILA = 4;

    private MontadorSala() {
    }

    public static Node montar(AssetManager assetManager, Sala sala, int indice) {
        Node no = new Node("sala-" + sala.sessaoId());
        no.setUserData("sessaoId", sala.sessaoId());
        no.setLocalTranslation(
                (indice % SALAS_POR_FILA) * ESPACO_ENTRE_SALAS,
                0,
                (indice / SALAS_POR_FILA) * ESPACO_ENTRE_SALAS);

        no.attachChild(piso(assetManager, temAlguemAtivo(sala)));
        no.attachChild(placa(assetManager, sala));

        int posicao = 0;
        for (Trabalhador trabalhador : sala.trabalhadores()) {
            Node estacao = new Node("estacao-" + trabalhador.id());
            estacao.setLocalTranslation(-1.8f + posicao * 1.8f, 0, 0);

            Spatial mesa = assetManager.loadModel("office-assets/models/furniture/desk.glb");
            estacao.attachChild(mesa);

            Spatial monitor = assetManager.loadModel(
                    "office-assets/models/furniture/computerScreen.glb");
            monitor.setLocalTranslation(0, 0.75f, 0);
            estacao.attachChild(monitor);

            Node boneco = BonecoCapsula.criar(assetManager, trabalhador);
            boneco.setLocalTranslation(0, 0, 0.9f);
            if (trabalhador.fala() != null) {
                boneco.attachChild(BalaoFala.criar(assetManager, trabalhador.fala()));
            }
            estacao.attachChild(boneco);

            no.attachChild(estacao);
            posicao++;
        }
        return no;
    }

    private static boolean temAlguemAtivo(Sala sala) {
        return sala.trabalhadores().stream()
                .anyMatch(t -> t.atividade() != br.com.lcsistemas.office.mundo.Atividade.OCIOSO);
    }

    private static Geometry piso(AssetManager assetManager, boolean aceso) {
        Geometry chao = new Geometry("piso", new Box(LARGURA / 2f, 0.05f, LARGURA / 2f));
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        ColorRGBA cor = aceso
                ? new ColorRGBA(0.82f, 0.80f, 0.76f, 1f)
                : new ColorRGBA(0.22f, 0.22f, 0.25f, 1f);
        material.setColor("Diffuse", cor);
        material.setColor("Ambient", cor.mult(0.6f));
        chao.setMaterial(material);
        chao.setLocalTranslation(0, -0.05f, 0);
        return chao;
    }

    private static Node placa(AssetManager assetManager, Sala sala) {
        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.3f);
        texto.setColor(new ColorRGBA(0.95f, 0.95f, 1f, 1f));
        texto.setText(sala.titulo());
        texto.setLocalTranslation(-texto.getLineWidth() / 2f, 0, 0);

        Node suporte = new Node("placa");
        suporte.attachChild(texto);
        suporte.setLocalTranslation(new Vector3f(0, 2.8f, -LARGURA / 2f));
        suporte.addControl(new BillboardControl());
        return suporte;
    }
}
```

- [ ] **Passo 6: Escrever a aplicação**

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.app.Config;
import br.com.lcsistemas.office.mundo.Andar;
import br.com.lcsistemas.office.mundo.Predio;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import br.com.lcsistemas.office.mundo.Sala;
import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.plugins.gltf.GlbLoader;
import java.time.Instant;
import java.util.List;

/** Desenha o retrato publicado pelo mundo. Não abre arquivo nem interpreta transcript. */
public class AplicacaoEscritorio extends SimpleApplication {

    private final PublicadorMundo publicador;
    private final Node noDoAndar = new Node("andar");
    private Instant desenhadoEm = Instant.EPOCH;

    public AplicacaoEscritorio(PublicadorMundo publicador) {
        this.publicador = publicador;
    }

    @Override
    public void simpleInitApp() {
        assetManager.registerLoader(GlbLoader.class, "glb");
        viewPort.setBackgroundColor(new ColorRGBA(0.06f, 0.07f, 0.10f, 1f));
        flyCam.setMoveSpeed(18f);
        cam.setLocation(new Vector3f(8f, 12f, 18f));
        cam.lookAt(new Vector3f(6f, 0f, 4f), Vector3f.UNIT_Y);

        DirectionalLight sol = new DirectionalLight();
        sol.setDirection(new Vector3f(-0.5f, -1f, -0.3f).normalizeLocal());
        rootNode.addLight(sol);
        rootNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.45f)));
        rootNode.attachChild(noDoAndar);
    }

    @Override
    public void simpleUpdate(float tpf) {
        Predio predio = publicador.ultimo();
        if (predio.atualizadoEm().equals(desenhadoEm)) {
            return;
        }
        desenhadoEm = predio.atualizadoEm();
        redesenhar(predio);
    }

    private void redesenhar(Predio predio) {
        noDoAndar.detachAllChildren();
        if (predio.andares().isEmpty()) {
            return;
        }
        Andar andar = predio.andares().get(0);
        List<Sala> salas = andar.salas().stream()
                .sorted((a, b) -> b.ultimoEvento().compareTo(a.ultimoEvento()))
                .limit(Config.MAXIMO_DE_SALAS_VISIVEIS)
                .toList();
        for (int i = 0; i < salas.size(); i++) {
            noDoAndar.attachChild(MontadorSala.montar(assetManager, salas.get(i), i));
        }
    }

    /** Usado pelo seletor de clique. */
    public Node andar() {
        return noDoAndar;
    }
}
```

- [ ] **Passo 7: Verificação visual**

Criar `src/test/java/br/com/lcsistemas/office/cena/VisorManual.java` (classe de apoio, não é
teste automático):

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Andar;
import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Fala;
import br.com.lcsistemas.office.mundo.Predio;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import br.com.lcsistemas.office.mundo.Sala;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.system.AppSettings;
import java.time.Instant;
import java.util.List;

/** Abre a janela com um prédio de mentira, para conferir a cena com os olhos. */
public final class VisorManual {

    public static void main(String[] args) {
        Instant agora = Instant.now();
        Trabalhador principal = Trabalhador.principal(agora)
                .com(Atividade.RODANDO_COMANDO, Fala.real("Bash: mvn -q test", agora), agora);
        Trabalhador sub = Trabalhador.subagente("agent-a7", "web-fetch", agora)
                .com(Atividade.LENDO, Fala.real("Read: pom.xml", agora), agora);
        Trabalhador ocioso = Trabalhador.principal(agora).comAtividade(Atividade.OCIOSO);

        Sala sala1 = new Sala("s1", "Projeto A: ajuste no importador", agora, List.of(principal, sub));
        Sala sala2 = new Sala("s2", "Projeto B: correcao do fluxo", agora, List.of(ocioso));
        Predio predio = new Predio(agora, List.of(new Andar("C--PROJETOS", "C:\\PROJETOS",
                List.of(sala1, sala2))));

        PublicadorMundo publicador = new PublicadorMundo();
        publicador.publicar(predio);

        AplicacaoEscritorio app = new AplicacaoEscritorio(publicador);
        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE - visor manual");
        cfg.setResolution(1600, 900);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }
}
```

Rodar:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test-compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.cena.VisorManual" "-Dexec.classpathScope=test"
```

Conferir com os próprios olhos: piso claro na sala ativa e escuro na ociosa, duas mesas na
primeira sala, cápsulas azul (principal) e laranja (subagente), crachá legível, placa na
porta, balão branco por cima. Guardar uma captura em `docs/capturas/fase1-sala.png`.

- [ ] **Passo 8: Commit**

```bash
git add src/main/java/br/com/lcsistemas/office/cena src/main/resources/office-assets assets/TERCEIROS.md docs/capturas
git commit -m "feat(cena): sala, mesas, bonecos e baloes em 3D

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

### Tarefa 10: Clique, painel e ligação ponta a ponta

**Arquivos:**
- Criar: `src/main/java/br/com/lcsistemas/office/cena/PainelHud.java`
- Criar: `src/main/java/br/com/lcsistemas/office/cena/SeletorPorClique.java`
- Modificar: `src/main/java/br/com/lcsistemas/office/cena/AplicacaoEscritorio.java`
- Criar: `src/main/java/br/com/lcsistemas/office/app/Principal.java`
- Criar: `README.md`

**Interfaces:**
- Consome: tudo que veio antes.
- Produz: `Principal.main(String[])` — o aplicativo completo.

- [ ] **Passo 1: Escrever o painel**

```java
package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.EventoResumo;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Quad;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Painel lateral desenhado no guiNode: sem Swing, sem Lemur. */
public final class PainelHud {

    private static final int LARGURA = 420;
    private static final int LINHAS = 50;
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final Node raiz = new Node("painel");
    private final BitmapText corpo;

    public PainelHud(AssetManager assetManager, int larguraTela, int alturaTela) {
        Geometry fundo = new Geometry("fundo-painel", new Quad(LARGURA, alturaTela - 80f));
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", new ColorRGBA(0f, 0f, 0f, 0.72f));
        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        fundo.setMaterial(material);
        fundo.setQueueBucket(Bucket.Gui);
        raiz.attachChild(fundo);

        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        corpo = new BitmapText(fonte);
        corpo.setSize(14f);
        corpo.setColor(ColorRGBA.White);
        corpo.setBox(new Rectangle(12, alturaTela - 100f, LARGURA - 24f, alturaTela - 120f));
        raiz.attachChild(corpo);

        raiz.setLocalTranslation(larguraTela - LARGURA - 20f, 40f, 0f);
        raiz.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
    }

    public Node raiz() {
        return raiz;
    }

    public void mostrar(Trabalhador trabalhador) {
        StringBuilder texto = new StringBuilder();
        texto.append(trabalhador.nome()).append("  [").append(trabalhador.papel()).append("]\n");
        texto.append("agora: ").append(trabalhador.atividade()).append("\n\n");

        List<EventoResumo> historico = trabalhador.historico();
        int inicio = Math.max(0, historico.size() - LINHAS);
        for (EventoResumo resumo : historico.subList(inicio, historico.size())) {
            texto.append(HORA.format(resumo.momento()))
                    .append("  ")
                    .append(resumo.atividade())
                    .append(resumo.texto() == null ? "" : "  " + resumo.texto())
                    .append('\n');
        }
        corpo.setText(texto.toString());
        raiz.setCullHint(com.jme3.scene.Spatial.CullHint.Never);
    }

    public void esconder() {
        raiz.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
    }
}
```

- [ ] **Passo 2: Escrever o seletor por clique**

```java
package br.com.lcsistemas.office.cena;

import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.input.InputManager;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.Optional;
import java.util.function.Consumer;

/** Resolve o clique do mouse no trabalhador mais próximo. */
public final class SeletorPorClique {

    private static final String ACAO = "lc-office-selecionar";

    private SeletorPorClique() {
    }

    public static void instalar(InputManager inputManager, Camera camera, Node alvo,
                                Consumer<String> aoSelecionar, Runnable aoLimpar) {
        inputManager.addMapping(ACAO, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        ActionListener ouvinte = (nome, pressionado, tpf) -> {
            if (pressionado) {
                return;
            }
            Optional<String> id = idSob(inputManager.getCursorPosition(), camera, alvo);
            if (id.isPresent()) {
                aoSelecionar.accept(id.get());
            } else {
                aoLimpar.run();
            }
        };
        inputManager.addListener(ouvinte, ACAO);
    }

    private static Optional<String> idSob(Vector2f cursor, Camera camera, Node alvo) {
        Vector3f origem = camera.getWorldCoordinates(cursor, 0f);
        Vector3f destino = camera.getWorldCoordinates(cursor, 1f);
        Ray raio = new Ray(origem, destino.subtract(origem).normalizeLocal());

        CollisionResults resultados = new CollisionResults();
        alvo.collideWith(raio, resultados);
        if (resultados.size() == 0) {
            return Optional.empty();
        }
        CollisionResult primeiro = resultados.getClosestCollision();
        for (Spatial atual = primeiro.getGeometry(); atual != null; atual = atual.getParent()) {
            Object id = atual.getUserData("trabalhadorId");
            if (id != null) {
                return Optional.of(id.toString());
            }
        }
        return Optional.empty();
    }
}
```

- [ ] **Passo 3: Ligar painel e clique na aplicação**

Em `AplicacaoEscritorio`, acrescentar o campo e a instalação. Trechos a inserir:

```java
    private PainelHud painel;
    private String selecionado;
```

No fim de `simpleInitApp()`:

```java
        painel = new PainelHud(assetManager, settings.getWidth(), settings.getHeight());
        guiNode.attachChild(painel.raiz());
        SeletorPorClique.instalar(inputManager, cam, noDoAndar,
                id -> selecionado = id,
                () -> {
                    selecionado = null;
                    painel.esconder();
                });
```

No fim de `redesenhar(Predio predio)`:

```java
        if (selecionado != null) {
            predio.andares().stream()
                    .flatMap(a -> a.salas().stream())
                    .flatMap(s -> s.trabalhadores().stream())
                    .filter(t -> t.id().equals(selecionado))
                    .findFirst()
                    .ifPresentOrElse(painel::mostrar, painel::esconder);
        }
```

E o clique também precisa atualizar na hora, não só no próximo retrato: trocar o
`id -> selecionado = id` por

```java
                id -> {
                    selecionado = id;
                    desenhadoEm = java.time.Instant.EPOCH;
                },
```

- [ ] **Passo 4: Filtro de salas ativas pelo teclado**

A spec §5 prevê uma barra com três filtros. A fase 1 entrega só o mais útil — esconder as
salas ociosas — por tecla, sem barra. Janela de tempo e troca de andar ficam para a fase 3,
quando houver mais de um andar para filtrar.

Em `AplicacaoEscritorio`, acrescentar o campo:

```java
    private boolean somenteAtivas;
```

No fim de `simpleInitApp()`:

```java
        inputManager.addMapping("lc-office-filtro",
                new com.jme3.input.controls.KeyTrigger(com.jme3.input.KeyInput.KEY_F));
        inputManager.addListener((com.jme3.input.controls.ActionListener) (nome, pressionado, tpf) -> {
            if (!pressionado) {
                somenteAtivas = !somenteAtivas;
                desenhadoEm = java.time.Instant.EPOCH;
            }
        }, "lc-office-filtro");
```

E em `redesenhar(Predio predio)`, trocar o `.sorted(...)` por:

```java
        List<Sala> salas = andar.salas().stream()
                .filter(s -> !somenteAtivas || s.trabalhadores().stream()
                        .anyMatch(t -> t.atividade() != br.com.lcsistemas.office.mundo.Atividade.OCIOSO))
                .sorted((a, b) -> b.ultimoEvento().compareTo(a.ultimoEvento()))
                .limit(Config.MAXIMO_DE_SALAS_VISIVEIS)
                .toList();
```

- [ ] **Passo 5: Escrever o ponto de entrada**

```java
package br.com.lcsistemas.office.app;

import br.com.lcsistemas.office.cena.AplicacaoEscritorio;
import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import br.com.lcsistemas.office.mundo.CicloLeitura;
import br.com.lcsistemas.office.mundo.Mundo;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import com.jme3.system.AppSettings;

/** Sobe o leitor numa thread e a janela 3D na principal. */
public final class Principal {

    private Principal() {
    }

    public static void main(String[] args) {
        PublicadorMundo publicador = new PublicadorMundo();
        CicloLeitura ciclo = new CicloLeitura(
                new LeitorEscritorio(Config.raizPadrao(), Config.JANELA_PADRAO, Config.ULTIMAS_LINHAS),
                new Mundo(Config.OCIOSO_PADRAO),
                publicador);
        ciclo.iniciar(Config.INTERVALO_PADRAO);
        Runtime.getRuntime().addShutdownHook(new Thread(ciclo::parar));

        AplicacaoEscritorio app = new AplicacaoEscritorio(publicador);
        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE");
        cfg.setResolution(1600, 900);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }
}
```

- [ ] **Passo 6: Rodar de verdade**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.app.Principal"
```

Teste de aceite, com a janela aberta:
1. Abrir outra janela do Claude Code em `C:\PROJETOS` e mandar qualquer pedido.
2. Em até 1 segundo, uma sala nova acende no escritório com a placa da conversa.
3. Ao rodar um comando, o boneco muda para `RODANDO_COMANDO` e o balão mostra `Bash: ...`.
4. Clicar no boneco abre o painel com o histórico; clicar no vazio fecha.
5. Deixar parado 11 minutos: o piso escurece e o boneco fica `OCIOSO`.
6. Apertar `F`: as salas ociosas somem; apertar de novo: voltam.

- [ ] **Passo 7: Escrever o README**

Criar `README.md` com: o que é, como rodar (os dois comandos do PowerShell), a tecla `F`,
de onde vêm os dados (somente leitura de `~/.claude/projects`), o que fica para as fases 2
e 3, e a nota de que nada é enviado para fora da máquina.

- [ ] **Passo 8: Rodar a suíte inteira**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test
```
Esperado: tudo verde.

- [ ] **Passo 9: Commit**

```bash
git add src README.md
git commit -m "feat(app): clique, painel lateral e ligacao ponta a ponta

Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>"
```

---

## Depois da fase 1

Itens da spec que a fase 1 deixa de propósito para depois, para não inchar a primeira
entrega:

- barra de filtro completa (janela de tempo e troca de andar) — fase 3; a fase 1 tem só a
  tecla `F`;
- ícone de alerta no evento `system` de erro — fase 2;
- saída do subagente no `tool_result` do `Agent` e a caminhada até a mesa — fase 2;
- balão de ambiente e quadro de produtividade do `cost-state` — fase 3.

A fase 2 (subagente caminhando e entregando relatório) e a fase 3 (prédio com os 10
andares, papo de escritório, quadro de produtividade) ganham planos próprios, escritos
depois que a fase 1 estiver rodando na sua máquina. O que a fase 1 já deixa pronto para
elas: `Origem.SUBAGENTE` no leitor, `Papel.SUBAGENTE` no domínio, `Atividade.DESPACHANDO`
nas regras e `TipoFala.AMBIENTE` no balão.
