# LC OFFICE — guia de continuação

> Para o próximo agente (Antigravity ou qualquer outro) que vai seguir este projeto.
> **Leia este arquivo inteiro antes de escrever a primeira linha de código.**
> Ele contém o que não está no código: as decisões, os defeitos encontrados e por que
> o plano original não deve ser seguido ao pé da letra em dois pontos.

> **Atualização de 2026-12-01, fim do dia: a FASE 1 ESTÁ CONCLUÍDA.** As 10 tarefas foram
> entregues, com 94 testes verdes e a janela verificada sobre os dados reais
> (`docs/capturas/fase1-legivel1.png`). Este guia continua valendo para quem for tocar as
> fases 2 e 3: o ambiente, as decisões e os defeitos descritos aqui não mudaram.
> A seção 5.6 traz o que a primeira execução com dados reais ensinou.

Data deste handoff: 2026-12-01. Tarefas 1 a 5 de 10 estão concluídas, revisadas e
verificadas contra dados reais.

---

## 1. O que é o projeto

Aplicação desktop Java que abre uma janela com um escritório em 3D. Cada conversa do
Claude Code vira uma sala; cada agente trabalhando nela vira um boneco. Olhando a tela
dá para ver em que projeto há trabalho acontecendo, o que cada agente está fazendo e o
que foi dito.

A aplicação **só observa**. Lê os arquivos de transcrição que o Claude Code já grava em
disco e desenha. Não escreve nada de volta, não fala com nenhuma API, não abre porta de
rede, não precisa de chave.

Documentos que definem o trabalho:

| Arquivo | O que é |
|---|---|
| `docs/superpowers/specs/2026-11-30-lc-office-design.md` | A spec: decisões de produto e arquitetura |
| `docs/superpowers/plans/2026-11-30-lc-office-fase1.md` | O plano: 10 tarefas, 61 passos, com o código de cada uma |
| `docs/execucao/LEDGER.md` | O que já foi feito, com os defeitos achados e as decisões tomadas |
| `docs/execucao/tarefa-N-relatorio.md` | Relatório de execução de cada tarefa |
| `docs/decisoes/001-engine-e-janela.md` | Registro da decisão de engine, com a evidência |

---

## 2. Ambiente desta máquina (confirmado, não suponha)

- **JDK:** Temurin 21.0.12 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot`.
  O `JAVA_HOME` **global da máquina é Java 8**, então toda sessão de trabalho precisa
  apontar o `JAVA_HOME` antes de buildar. O `java` do PATH já é o 21.
- **Maven:** não existe instalado. O projeto usa o **Maven Wrapper commitado**
  (`mvnw.cmd`, Maven 3.9.9, baixado para `C:\Users\ruanl\.m2\wrapper`).
  Todo comando é `.\mvnw.cmd ...`, **nunca** `mvn ...`.
- **Shell:** PowerShell. O `&&` não existe; use `;` ou `if ($?) { }`.

Comandos padrão:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test
```

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd verify
```

`test` roda os testes. `verify` roda os testes **e** a verificação de cobertura do JaCoCo.

---

## 3. Estado atual

Branch de trabalho: **`fase-1`**. A `master` tem só os documentos iniciais.

| # | Tarefa | Situação | Testes |
|---|---|---|---|
| 1 | Esqueleto Maven e spike da janela 3D | ✅ concluída | — |
| 2 | `EventoBruto` + `ParserLinha` | ✅ concluída | 23 |
| 3 | `TailArquivo` (leitura incremental) | ✅ concluída | 16 |
| 4 | `FonteSessao` + `DescobridorSessoes` | ✅ concluída | 12 |
| 5 | `LeitorEscritorio` | ✅ concluída | 12 |
| 6 | Domínio (`Predio`…`Trabalhador`) + `RegrasAtividade` | ⬜ **próxima** | — |
| 7 | `Mundo` (aplica eventos, ociosidade) | ⬜ | — |
| 8 | `PublicadorMundo` + `CicloLeitura` + `Config` | ⬜ | — |
| 9 | Cena 3D (sala, móveis, bonecos, balões) | ⬜ | — |
| 10 | Clique, painel e ligação ponta a ponta | ⬜ | — |

**O módulo `leitor` está fechado**: 63 testes verdes, 96,3% de cobertura de linhas.
A partir da Tarefa 6 começa o módulo `mundo`, que é domínio puro e não depende de 3D.

---

## 4. Como o trabalho foi conduzido (e deve continuar)

Cada tarefa seguiu este ciclo, e ele achou defeitos sérios que os testes do plano não
pegavam. **Recomendo manter.**

1. **Implementar** a tarefa pelo texto do plano, por TDD: teste primeiro, vê falhar,
   implementa, vê passar, commita.
2. **Revisar** o diff com outro agente, que não implementou, pedindo dois veredictos
   separados: conformidade com o requisito (✅/❌) e qualidade (achados classificados em
   Crítico, Importante, Menor).
3. **Corrigir** os achados Crítico e Importante, com teste que prove a correção.
4. **Re-revisar** e só então fechar a tarefa no `docs/execucao/LEDGER.md`.
5. **Verificar contra dados reais** com as sondas (seção 7), porque teste com arquivo
   de mentira não pega o que os transcripts reais fazem.

Regras de revisão que valeram a pena:

- Nunca diga ao revisor o que **não** sinalizar. Se achar que um achado é falso positivo,
  deixe ele levantar e decida depois.
- Fatos já medidos devem ser entregues ao revisor como fatos, para ele não gastar
  esforço estimando o que já se sabe.
- Um teste que só prova "não lançou exceção" não prova correção de defeito.

---

## 5. Defeitos encontrados e corrigidos (o plano original está errado nestes pontos)

Isto é o mais importante deste documento. **O código no plano tem dois defeitos sérios.**
Se você reexecutar uma tarefa a partir do texto do plano, vai reintroduzi-los.

### 5.1 CRÍTICO — `TailArquivo` travava para sempre em linha grande (Tarefa 3)

O código do plano lê no máximo 4 MB por chamada. Se uma linha for maior que isso, não há
`\n` no bloco lido, o deslocamento não avança, e a chamada seguinte lê os mesmos 4 MB.
**Trava em silêncio**, e todas as linhas seguintes da sessão ficam presas atrás dela.
Transcripts reais passam de 4 MB em `tool_result` e `attachment`.

Correção que está no Git: varre adiante em blocos até achar a quebra; entrega a linha se
couber em `LINHA_MAXIMA` (16 MB); se passar, **pula a linha**, conta em `linhasIgnoradas()`
e segue — linha gigante perdida é ruim, leitor travado é pior. A varredura é incremental
(guarda onde parou), senão um arquivo problemático seria revarrido a cada ciclo.
O plano já tem um aviso em destaque nesse ponto.

### 5.2 IMPORTANTE — ordenação embaralhava eventos do mesmo arquivo (Tarefa 5)

O código do plano ordena os eventos por horário, com nulos primeiro. Medido nos arquivos
reais desta máquina:

- **24% dos eventos não têm horário** (título, nome de agente e vários tipos internos);
- entre os que têm, **os horários vêm fora de ordem**: 3.666 linhas de 76.237 numa única
  sessão. Exemplo real: depois de `19:10:05` vem `19:07:45`, um `attachment` gravado com
  o horário de quando foi gerado, não de quando foi escrito.

Ordenar por horário corrompe a sequência real. **A ordem dentro de um arquivo é a
verdade.** A correção dá a cada evento uma chave efetiva igual ao maior horário já visto
naquele arquivo até aquela linha, e ordena de forma estável por essa chave — a chave é
monotônica dentro do arquivo, então duas linhas do mesmo arquivo nunca trocam de lugar,
e os arquivos continuam se intercalando cronologicamente entre si.

**Consequência para quem for medir:** uma verificação ingênua de "os horários estão em
ordem crescente?" devolve `false` — e isso está **certo**. Não tente "consertar".

### 5.3 IMPORTANTE — `UncheckedIOException` escapava e podia matar a thread (Tarefa 4)

`Files.list` é preguiçoso: um erro de E/S durante a iteração vira `UncheckedIOException`,
que **não** é `IOException` e portanto escapava do `catch`. Subindo até o laço periódico,
mataria a thread de leitura e congelaria o escritório sem aviso. Corrigido capturando
`IOException | UncheckedIOException` em todos os pontos de varredura.

### 5.4 IMPORTANTE — JaCoCo mentia para cima (Tarefa 2)

O agente do JaCoCo **acumula medição entre execuções** por padrão. Um build rodando um
único teste passava alegando 100% de cobertura, usando dados de rodadas anteriores.
Corrigido com `<append>false</append>` no `prepare-agent`. Provado nos dois sentidos: com
a correção, um teste sozinho acusa 0,52 e reprova mesmo com `jacoco.exec` cheio no disco.

### 5.6 O que só apareceu ao rodar com dados reais (Tarefa 10)

Duas lições que valem para as fases 2 e 3:

**Linha `type=user` quase nunca é a pessoa falando.** Medido: 13.216 de 14.150 linhas
`type=user` (93%) trazem apenas blocos `tool_result` — são o retorno das ferramentas que o
próprio agente chamou. Tratá-las como pedido novo fazia o boneco voltar a `ESPERANDO` o
tempo todo e encher o balão com saída de comando. Hoje elas viram `PENSANDO` sem fala.

**Problemas de legibilidade não aparecem em teste.** A primeira captura com transcripts
reais mostrou placa de sala virando faixa gigante sobre as salas vizinhas (título sem
limite de largura), seis balões de relatório antigo empilhados (todo trabalhador exibia
balão, mesmo quem falou há horas) e markdown cru no texto. Tudo com a suíte verde.
**Antes de dar qualquer trabalho visual por pronto, abra a janela sobre os dados reais e
olhe a captura:**

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.app.Principal" "-Dlcoffice.captura=docs/capturas/" "-Dlcoffice.capturaNome=conferencia" "-Dlcoffice.capturaQuadro=900" "-Dlcoffice.capturaEncerrar=true"
```

A captura vem do próprio jME: grava só o quadro renderizado, nunca a área de trabalho.

### 5.5 Desvios deliberados do plano

- **A interface da fase 1 é o HUD do próprio jME** (`guiNode` com `Quad` + `BitmapText`),
  não Swing nem Lemur. Embutir canvas jME em janela Swing é instável no Windows com
  LWJGL 3. Canvas Swing fica para a fase 3. A spec já foi corrigida.
- **A barra de filtro completa ficou para a fase 3.** A fase 1 entrega só a tecla `F`,
  que esconde as salas ociosas.
- **`Config.ULTIMAS_LINHAS` deve ser 80, não 200** (ver seção 6).

---

## 6. Decisões já tomadas que valem para as próximas tarefas

**Tarefa 6 e 7 (domínio):**
- O primeiro lote de eventos é **hidratação**: traz o rabo de cada arquivo, com eventos de
  horas atrás. O `Mundo` já trata isso corretamente porque usa o horário de cada evento e
  marca `OCIOSO` em `avancarRelogio`. **Não mexa nisso.**
- A ordem dos eventos entregues pelo `LeitorEscritorio` já é a correta (seção 5.2).
  O domínio deve aplicá-los na ordem recebida, sem reordenar.

**Tarefa 8 (ciclo):**
- **`Config.ULTIMAS_LINHAS = 80`**, não 200 como está no plano. Com 200, a primeira coleta
  traz cerca de 2.400 eventos de uma vez; 80 cobre com folga o painel de 50 eventos e corta
  o pico de memória.
- **Separe as cadências.** A varredura de descoberta leva ~52 ms; rodá-la a cada 500 ms
  ocuparia uns 10% de um núcleo o tempo todo, sem necessidade — arquivos novos não aparecem
  duas vezes por segundo. Leitura incremental a cada 500 ms, varredura a cada 2 a 5 s.
- Um arquivo pode sumir da varredura por um ciclo e voltar. O `LeitorEscritorio` já é
  tolerante a isso (nunca remove leitores do mapa). **Não remova entradas do mapa.**

**Tarefa 9 (cena):**
- Os 17 modelos `.glb` ainda **não** foram baixados; só o `desk.glb` está no repositório.
  Ao baixar o resto, criar `assets/TERCEIROS.md` com a atribuição (MIT do Hermes3D,
  nomenclatura CC0 do Kenney). Isso é exigência da spec §9 e ainda está pendente.
- Para conferir a cena sem depender de olho humano, use `ScreenshotAppState` do jME, como
  o `SpikeJanela` faz. Ele salva **só o quadro renderizado**, não a tela do usuário.
  O spike se encerra sozinho no quadro 180 — copie esse padrão.

**Tarefa 10 (interface):**
- `DescobridorSessoes.falhasAcumuladas()` cresce a cada ciclo enquanto o problema durar.
  Na tela, mostre "há falhas de leitura", não o número bruto.

---

## 7. Como verificar contra dados reais

Teste com arquivo de mentira não pega o que os transcripts reais fazem. Duas sondas
somente-leitura estão em `ferramentas/sondas/`. Elas **não escrevem nada** e leem a pasta
real `%USERPROFILE%\.claude\projects`.

Preparar o classpath uma vez:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt" "-Dmdep.includeScope=runtime"
```

Rodar a sonda do descobridor (quantos projetos, sessões e subagentes, e em quanto tempo):

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; $cp = "$PWD\target\classes;" + (Get-Content target\cp.txt -Raw).Trim(); & "$env:JAVA_HOME\bin\java.exe" -cp $cp ferramentas\sondas\SondaDescobridor.java
```

Rodar a sonda do leitor completo (quantos eventos, se a 2ª coleta devolve zero):

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; $cp = "$PWD\target\classes;" + (Get-Content target\cp.txt -Raw).Trim(); & "$env:JAVA_HOME\bin\java.exe" -cp $cp ferramentas\sondas\SondaLeitor.java
```

### Números de referência medidos em 2026-12-01

Se a sua medição divergir muito disto, investigue antes de seguir.

| Medida | Valor |
|---|---|
| Pastas de projeto com conversas | 7 (das 10 pastas; 3 só têm `memory`) |
| Arquivos acompanháveis (histórico todo) | 492 — 104 conversas e 388 subagentes |
| Tempo da varredura completa | ~52 ms |
| 1ª coleta de eventos (janela de 24 h) | 2.381 eventos em 415 ms |
| 2ª coleta imediatamente depois | **0 eventos** em 55 ms |
| Sessões ativas em 24 h | 5 |
| Trabalhadores distintos em 24 h | 23 |
| Eventos sem horário | 24% do total |
| Eventos de tipo que o escritório ignora | 59% do total |

A 2ª coleta devolver **zero** é o teste mais importante: prova que a leitura é incremental
e que o escritório não vai repetir horas de conversa na tela.

---

## 8. Estrutura dos dados de origem

O Claude Code grava cada sessão em JSON Lines sob `%USERPROFILE%\.claude\projects\`:

```
<raiz>\C--PROJETOS\<sessionId>.jsonl                          <- a conversa principal
<raiz>\C--PROJETOS\<sessionId>\subagents\agent-<id>.jsonl     <- um arquivo por subagente
```

`<sessionId>.jsonl` e a pasta `<sessionId>` convivem lado a lado. O identificador da sessão
de um subagente vem **do nome da pasta**, não do JSON da linha (que pode trazer outro).

Tipos de linha que importam: `user`, `assistant`, `custom-title`/`ai-title`/`agent-name`,
`system`, `cost-state`, `tools-used`, `queue-operation`. Todo o resto vira `DESCONHECIDO`
e é ignorado sem erro. Dentro de `message.content` vêm blocos `text`, `thinking`,
`tool_use`, `tool_result` e `image`.

Ferramentas mais usadas nos dados reais, por frequência: `Bash` 7.602, `Edit` 1.671,
`PowerShell` 1.566, `Write` 1.392, `Read` 872, `Grep` 268, `Agent` 103.

---

## 9. Regras do projeto

- Java 21, pacote raiz `br.com.lcsistemas.office`, nomes de classe, método e teste em
  português.
- Estado do domínio **imutável**: `record` e cópias, sem `setter`.
- No máximo 400 linhas por arquivo.
- Cobertura mínima de **80% de linhas** nos pacotes `leitor` e `mundo`, verificada por
  JaCoCo no `verify`. `cena` e `app` ficam de fora de propósito: é código de janela e
  desenho, e cobrar cobertura ali empurra para teste de fachada.
- **Nenhum teste pode ler a pasta real** `%USERPROFILE%\.claude\projects`. Testes usam
  `@TempDir` e JSON embutido.
- A aplicação **nunca escreve** nessa pasta. É só leitura, sempre.
- `.superpowers/` é rascunho de execução, ignorado pelo Git. Nunca force commit dele.
- Commits em português, no formato `tipo: descrição`.

---

## 10. Primeiro passo recomendado

1. Rodar `.\mvnw.cmd verify` e confirmar 63 testes verdes e cobertura acima de 80%.
2. Rodar as duas sondas e comparar com os números da seção 7.
3. Ler a Tarefa 6 no plano (`docs/superpowers/plans/2026-11-30-lc-office-fase1.md`),
   que cria o modelo de domínio e as regras de atividade. O código está escrito lá por
   inteiro; é transcrição mais TDD.
4. Extrair o briefing isolado da tarefa, se quiser trabalhar sem carregar o plano todo:
   `python ferramentas/extrair-briefing.py 6` (ajuste o caminho do plano dentro do script
   se mudar a estrutura).

Boa jornada. O escritório ainda não abriu a porta, mas o leitor já está lá dentro,
assistindo a tudo.
