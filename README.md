# LC OFFICE

Escritório 3D que mostra, ao vivo, as conversas do Claude Code rodando na máquina.
Cada conversa vira uma sala; cada agente trabalhando nela vira um boneco. Dá para ver em
que projeto há trabalho acontecendo, o que cada agente está fazendo no momento e o que
foi dito.

A aplicação **só observa**: lê os arquivos de transcrição em `~/.claude/projects` em modo
somente leitura. Não escreve nada de volta, não fala com nenhuma API, não abre porta de
rede e não envia nenhum dado para fora da máquina.

Feito em Java 21 com jMonkeyEngine. O mobiliário 3D vem do projeto
[Hermes3D](https://github.com/iamlukethedev/Hermes3D) (MIT), cuja nomenclatura
corresponde ao Furniture Kit do [Kenney](https://kenney.nl/assets/furniture-kit) (CC0).

## Situação

Fase 1 concluída (o andar vivo): leitor incremental, domínio imutável, cena 3D com salas,
bonecos, balões, painel lateral por clique e filtro de salas ativas pela tecla `F`.

**Para detalhes de arquitetura e decisões:** veja [CONTINUACAO.md](CONTINUACAO.md) e
[docs/superpowers/specs/2026-11-30-lc-office-design.md](docs/superpowers/specs/2026-11-30-lc-office-design.md).

## Como rodar

O projeto usa o Maven Wrapper já commitado; não é preciso instalar Maven. É preciso um
JDK 21.

### Abrir o escritório 3D

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.app.Principal"
```

Controles na janela:
- **Clique esquerdo em um boneco:** abre o painel lateral com a atividade atual e os últimos 50 eventos (clicar no vazio fecha).
- **Tecla `F`:** alterna entre mostrar todas as salas ou apenas as salas ativas (esconde as ociosas).
- **Arrastar com o mouse / teclas WASD / rolagem:** movimenta a câmera pela cena.

### Rodar os testes e cobertura

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd verify
```

`verify` roda os testes e a verificação de cobertura (mínimo 80% em `leitor` e `mundo`).

## Como conferir sem olhar a tela

A janela pode se autocapturar: o jME grava apenas o quadro que ele renderizou, nunca a
area de trabalho.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; .\mvnw.cmd -q compile exec:java "-Dexec.mainClass=br.com.lcsistemas.office.app.Principal" "-Dlcoffice.captura=docs/capturas/" "-Dlcoffice.capturaNome=conferencia" "-Dlcoffice.capturaQuadro=900" "-Dlcoffice.capturaEncerrar=true"
```

A imagem sai em `docs/capturas/`. Foi assim que apareceram os problemas de legibilidade
que a suíte de testes não pegava: placa de sala virando faixa gigante, balões de relatório
antigo empilhados e markdown cru no texto — tudo com 94 testes verdes.

## O que fica para as fases 2 e 3

- **Fase 2:** entrada/caminhada do subagente até a mesa, entrega de relatório no `tool_result` do `Agent` e ícone de alerta em erros `system`.
- **Fase 3:** prédio com múltiplos andares e barra de filtro completa (andar, janela de tempo), papo de ambiente no balão cinza, quadro de produtividade (`cost-state`) e personagens humanoides CC0.

## Mapa do repositório

| Caminho | O que é |
|---|---|
| `src/main/java/.../leitor/` | Lê os `.jsonl` de transcrição, incremental e tolerante a falha |
| `src/main/java/.../mundo/` | Domínio imutável, regras de atividade e ciclo de leitura |
| `src/main/java/.../cena/` | Cena 3D, bonecos, balões, HUD lateral e seleção por clique |
| `src/main/java/.../app/` | Ponto de entrada (`Principal`) e parâmetros (`Config`) |
| `docs/superpowers/specs/` | A spec: decisões de produto e arquitetura |
| `docs/superpowers/plans/` | O plano de implementação, tarefa a tarefa |
| `docs/execucao/` | Ledger e relatórios do que já foi executado |
| `docs/decisoes/` | Registros de decisão com a evidência que os sustenta |
| `ferramentas/sondas/` | Sondas somente-leitura para verificar contra dados reais |

## Licença

MIT.
