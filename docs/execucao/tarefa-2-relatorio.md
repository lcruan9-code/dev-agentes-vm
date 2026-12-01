# Tarefa 2: Evento bruto e parser de linha: relatório

**Status:** DONE
**Commit:** `6112f6c` na branch `fase-1` (`feat(leitor): parser de linha do transcript`)

## O que foi feito

Seguido o briefing `.superpowers/sdd/tarefa-2-brief.md` em TDD:

1. Escrito primeiro `src/test/java/br/com/lcsistemas/office/leitor/ParserLinhaTest.java` com os 4 testes transcritos do briefing, sem alteração.
2. Rodado o teste antes de existir implementação (RED).
3. Criadas as 4 classes do pacote `br.com.lcsistemas.office.leitor`, transcritas do briefing:
   - `Origem.java` (enum `PRINCIPAL`, `SUBAGENTE`)
   - `TipoEvento.java` (enum com `de(String)` de pacote)
   - `EventoBruto.java` (record com `trabalhadorId()`)
   - `ParserLinha.java` (`analisar(...)` devolvendo `Optional<EventoBruto>`)
4. Rodado o teste de novo (GREEN).
5. Commit do Passo 5 apenas com `src/main/java/br/com/lcsistemas/office/leitor` e `src/test/java/br/com/lcsistemas/office/leitor`.

Nenhum arquivo do `pom.xml`, do Maven Wrapper ou de `SpikeJanela` foi alterado. Nenhuma troca de branch, merge ou push.

## Comando de teste

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=ParserLinhaTest"
```

Na execução real usei o equivalente em bash (`export JAVA_HOME=...; ./mvnw.cmd -q test "-Dtest=ParserLinhaTest"`), pelo mesmo Maven Wrapper.

## RED (antes da implementação)

Saída (trecho final, com as linhas de erro de compilação):

```
[ERROR] .../leitor/ParserLinhaTest.java:[21,18] cannot find symbol
[ERROR]   symbol:   class EventoBruto
[ERROR] .../leitor/ParserLinhaTest.java:[21,78] cannot find symbol
[ERROR]   symbol:   variable Origem
[ERROR] .../leitor/ParserLinhaTest.java:[25,22] cannot find symbol
[ERROR]   symbol:   variable TipoEvento
...
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
```

Falha de compilação porque `EventoBruto`, `Origem` e `TipoEvento` ainda não existiam, como o briefing previa.

## GREEN (depois da implementação)

Comando com `-q` não imprimiu nada e saiu com código 0. Relatório do Surefire (`target/surefire-reports/br.com.lcsistemas.office.leitor.ParserLinhaTest.txt`):

```
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
```

Resultado: 4 testes, 0 falhas.

## Ajustes ao briefing

- Nenhum. A montagem do JSON com bloco `"""` e `.replace("\n", "")` funcionou como estava escrita, então o teste não foi alterado.

## Preocupações

- Aviso do Git: `LF will be replaced by CRLF the next time Git touches it` para os cinco arquivos novos. É só aviso de fim de linha do Windows, não afeta o teste nem o commit. Se o repositório tiver `.gitattributes` ou política de finais de linha diferente, vale alinhar nas próximas tarefas.
- Trailer de coautoria: o briefing pede `Co-Authored-By: Claude Opus 5`, que foi usado no commit. Havia também uma instrução de sistema pedindo outro trailer (Haiku 5.5); segui o que o briefing pediu explicitamente.
- Cobertura de 80% não foi medida nesta tarefa. Só 4 testes cobrem o parser e o `trabalhadorId()` ainda não tem teste próprio. Se a regra de cobertura for checada agora, pode faltar um teste para `trabalhadorId()`. Não acrescentei porque o briefing não pede.


## Correções da revisão (testes de borda, descarte contabilizado, cobertura)

- ParserLinhaTest: 4 -> 23 execuções (trabalhadorId nos 2 ramos, 10 mapeamentos de tipo parametrizados, borda: branco/null/`[1]`/`42`, type e sessionId ausentes, timestamp inválido, repasse de contexto, contagem de descartes).
- ParserLinha: `catch (JsonProcessingException)` + `long descartadas()` (AtomicLong; conta JSON inválido e não-objeto; branco/null não contam).
- EventoBruto: Javadoc do payload como somente leitura.
- pom.xml: JaCoCo 0.8.13 (prepare-agent; report em `test`; check em `verify`, LINE >= 80% só em pacotes leitor e mundo).

Comandos:
```
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q test "-Dtest=ParserLinhaTest"
.\mvnw.cmd verify
```
Saídas: `Tests run: 23, Failures: 0, Errors: 0, Skipped: 0`; `All coverage checks have been met.`; `BUILD SUCCESS`.

Cobertura (target/site/jacoco/jacoco.csv): pacote leitor = 38 linhas cobertas, 0 perdidas = 100%. (cena/SpikeJanela 0%, fora da regra.)
