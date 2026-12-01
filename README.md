# LC OFFICE

Escritório 3D que mostra, ao vivo, as conversas do Claude Code rodando na máquina.
Cada conversa vira uma sala; cada agente trabalhando nela vira um boneco. Dá para ver em
que projeto há trabalho acontecendo, o que cada agente está fazendo no momento e o que
foi dito.

A aplicação **só observa**: lê os arquivos de transcrição que o Claude Code já grava em
disco. Não escreve nada de volta, não fala com nenhuma API, não abre porta de rede e não
precisa de chave.

Feito em Java 21 com jMonkeyEngine. O mobiliário 3D vem do projeto
[Hermes3D](https://github.com/iamlukethedev/Hermes3D) (MIT), cuja nomenclatura
corresponde ao Furniture Kit do [Kenney](https://kenney.nl/assets/furniture-kit) (CC0).

## Situação

Em construção. Fase 1 de 3, com 5 das 10 tarefas concluídas: o módulo que lê as
transcrições está pronto e verificado contra dados reais (63 testes, 96% de cobertura).
A janela 3D ainda não foi montada.

**Se você vai continuar este trabalho, leia [CONTINUACAO.md](CONTINUACAO.md) antes de
tudo.** Ele traz o ambiente, as decisões tomadas e os defeitos que o plano original
contém.

## Rodar os testes

O projeto usa o Maven Wrapper já commitado; não é preciso instalar Maven. É preciso um
JDK 21.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd verify
```

`verify` roda os testes e a verificação de cobertura.

## Mapa do repositório

| Caminho | O que é |
|---|---|
| `src/main/java/.../leitor/` | Lê os `.jsonl` de transcrição, incremental e tolerante a falha |
| `src/main/java/.../cena/` | Código de janela e 3D (por ora só o spike) |
| `docs/superpowers/specs/` | A spec: decisões de produto e arquitetura |
| `docs/superpowers/plans/` | O plano de implementação, tarefa a tarefa |
| `docs/execucao/` | Ledger e relatórios do que já foi executado |
| `docs/decisoes/` | Registros de decisão com a evidência que os sustenta |
| `ferramentas/sondas/` | Sondas somente-leitura para verificar contra dados reais |

## Licença

MIT.
