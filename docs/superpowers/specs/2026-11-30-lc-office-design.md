# LC OFFICE — escritório 3D das conversas do Claude Code

**Data:** 2026-11-30
**Autor:** Ruan (LC Sistemas), desenhado com Claude Code
**Estado:** desenho aprovado, aguardando plano de implementação

---

## 1. O que é

Aplicação desktop Java que abre uma janela com um escritório em 3D. Cada conversa do
Claude Code vira uma sala; cada agente trabalhando nessa conversa vira um boneco na sala.
Olhando a tela, dá para ver em que projeto há trabalho acontecendo, o que cada agente está
fazendo no momento e o que foi dito.

A aplicação **só observa**. Ela lê os arquivos de transcrição que o Claude Code já grava
no disco e desenha. Não escreve nada de volta, não fala com nenhuma API, não abre porta
de rede, não precisa de chave.

### Não-objetivos

- Não controla, responde nem inicia conversas do Claude Code.
- Não usa a API da Anthropic nem qualquer serviço remoto.
- Não substitui o terminal nem o app do Claude Code: é um painel de observação.
- Não é um jogo: sem física, sem colisão fina, sem IA de movimento elaborada.

### Origem

Inspirado no projeto [Hermes3D](https://github.com/iamlukethedev/Hermes3D) (MIT), que faz
algo parecido para outro runtime de agentes. Dele reaproveitamos **apenas os modelos de
mobiliário e o ambiente** (ver §9). Toda a lógica é nossa, porque a dele é TypeScript e
ligada a outro backend.

---

## 2. Fonte de dados (medida, não suposta)

O Claude Code grava cada sessão em JSON Lines sob `C:\Users\ruanl\.claude\projects\`.
Levantamento feito em 2026-11-30 nesta máquina:

| Medida | Valor |
|---|---|
| Pastas de projeto | 10 |
| Tamanho total | 1,2 GB |
| Arquivos de subagente | 371 |
| Linhas de subagente | 35.361 |

### Layout

```
C:\Users\ruanl\.claude\projects\
  C--PROJETOS\                              <- um projeto (cwd com separadores trocados)
    <sessionId>.jsonl                       <- a conversa principal
    <sessionId>\subagents\agent-<id>.jsonl  <- um arquivo por subagente disparado
```

### Linhas que interessam

Cada linha é um objeto JSON com `type`. Os tipos relevantes:

| `type` | Campos usados | Para que serve |
|---|---|---|
| `user` | `message`, `timestamp`, `cwd`, `gitBranch`, `sessionId` | tarefa chegando |
| `assistant` | `message`, `timestamp`, `requestId` | fala e ações do agente |
| `custom-title` / `ai-title` / `agent-name` | título da sessão | placa na porta da sala |
| `cost-state` | `totalCostUSD`, `totalLinesAdded`, `totalLinesRemoved` | quadro de produtividade (fase 3) |
| `tools-used` | `tools` | resumo da sessão |
| `queue-operation` | `content` | prompt enfileirado pelo usuário |
| `system` | `subtype`, `level` | avisos e erros |

Dentro de `message.content` vêm blocos. Distribuição medida nas 8 sessões mais recentes:
`tool_use` 14.323, `tool_result` 14.320, `thinking` 8.169, `text` 5.684, `image` 117.

Ferramentas mais usadas, também medidas: `Bash` 7.602, `Edit` 1.671, `PowerShell` 1.566,
`Write` 1.392, `Read` 872, `Grep` 268, `Agent` 103.

O campo `isSidechain` marca linhas de subagente; elas vivem nos arquivos sob `subagents/`,
não no arquivo da sessão principal.

---

## 3. Arquitetura

Quatro módulos, cada um com uma responsabilidade e uma fronteira explícita. A regra que
governa o desenho: **o leitor não sabe desenhar e a cena não sabe ler arquivo.**

```
.jsonl  ->  leitor  ->  fila de EventoBruto  ->  mundo  ->  snapshot imutável  ->  cena3d
                                                                                     |
                                                                          app (janela, painel)
```

### 3.1 `leitor` — Java puro, sem dependência gráfica

- Descobre as pastas de projeto e os arquivos de sessão e de subagente.
- Faz *tail* incremental: guarda o offset já lido por arquivo e só avança em linha
  terminada em `\n`, para nunca consumir uma linha que o Claude Code ainda está gravando.
- Descoberta de arquivos novos por `WatchService`, com varredura periódica de segurança
  (o `WatchService` do Windows falha em alguns casos de rede e de renomeação).
- Nunca lê o histórico inteiro: ao abrir uma sessão lê apenas o rabo (últimas N linhas,
  padrão 200) e a partir dali só o que chega.
- Saída: `EventoBruto` (tipo, timestamp, sessão, projeto, origem principal ou subagente,
  payload já desserializado).
- Erro de parse em uma linha não derruba a leitura: a linha é contada e descartada.

### 3.2 `mundo` — domínio, o coração testável

Converte a fila de eventos no estado do escritório. Estado **imutável**: cada atualização
produz um novo `Predio`; a cena sempre desenha um retrato consistente.

```
Predio
 └── Andar          (um por pasta de projeto; nome derivado do cwd)
      └── Sala      (uma por sessão; placa = título da sessão)
           └── Trabalhador  (o principal + um por subagente)
                ├── Atividade  (LENDO, ESCREVENDO, RODANDO_COMANDO, PENSANDO, ESPERANDO, OCIOSO)
                └── Fala       (REAL | AMBIENTE)
```

Regras de transição em §4. Nenhuma classe deste módulo importa jMonkeyEngine ou Swing.

### 3.3 `cena3d` — jMonkeyEngine

- Carrega os `.glb` de mobiliário e monta a sala por grade a partir do número de
  trabalhadores (mesa por trabalhador, cafeteira e sofá na área comum do andar).
- Desenha os bonecos e anima o essencial: andar até a mesa, sentar, digitar, levantar.
- Balões em *billboard* (sempre virados para a câmera), com limite de caracteres.
- Câmera orbital com zoom; clique resolvido por *ray picking* devolvendo `Sala` ou
  `Trabalhador` ao `app`.
- Consome `Predio`; não abre arquivo nem conhece o formato `.jsonl`.

### 3.4 `app` — janela e interação

- Janela única, canvas da cena, painel lateral de detalhe, barra de filtro (andar, só
  ativos, janela de tempo).
- Clique em sala: a câmera entra na sala. Clique em trabalhador: o painel abre com os
  últimos 50 eventos daquele trabalhador e o texto completo do item selecionado.

### 3.5 Threads

Uma thread lê e atualiza o mundo; a thread de render consome o último snapshot publicado
por referência atômica. Sem trava e sem estado mutável compartilhado — alinhado à regra de
imutabilidade do projeto.

---

## 4. Mapeamento evento → cena

| Evento | O que acontece |
|---|---|
| `user` ou `queue-operation` | tarefa chega na sala; o principal levanta a cabeça; balão real com o pedido resumido |
| bloco `text` do assistant | balão real com a frase resumida |
| bloco `thinking` | bolha de reticências, sem texto |
| `tool_use` `Read`/`Grep`/`Glob` | o boneco folheia papéis |
| `tool_use` `Bash`/`PowerShell` | o terminal da mesa acende |
| `tool_use` `Write`/`Edit` | o boneco digita no computador |
| `tool_use` `WebFetch` / browser | o boneco atende o telefone |
| `tool_use` `Agent` (Task) | **entra um boneco novo**, recebe o briefing (balão real com o `prompt`) e vai para a mesa vizinha |
| linhas do `subagents/agent-*.jsonl` | o boneco do subagente age com as mesmas regras acima |
| `tool_result` do `Agent` | o subagente volta, entrega o relatório e sai da sala |
| `system` com `level` de erro | ícone de alerta sobre a mesa |
| sem evento há mais de 10 min | luz da sala apaga e o boneco cochila |
| sessão encerrada | sala fica apagada; some do piso quando sai da janela de tempo escolhida na barra (§5) |

### Os dois balões

- **Balão branco** — aconteceu de verdade: fala, briefing, relatório, nome da ferramenta.
- **Balão cinza em itálico** — papo de escritório gerado pelo app, só quando o boneco está
  ocioso, sorteado de uma lista fixa em `ambiente.txt`. Nunca aparece junto de um balão
  real e nunca cita arquivo, comando ou conteúdo da conversa.

A distinção visual é obrigatória: enfeite não pode ser confundido com trabalho.

---

## 5. Interface e interação

- **Navegação:** rolar o mouse aproxima; arrastar com o botão direito orbita; clique
  esquerdo seleciona.
- **Painel lateral:** nome do trabalhador, atividade atual, últimos 50 eventos em lista,
  texto completo do evento selecionado, caminho do arquivo de origem.
- **Barra superior:** filtro por andar, alternância "só salas ativas", seletor de janela
  (1 h, 24 h, 7 dias).
- **Trabalhador, fase 1:** cápsula estilizada com crachá contendo o nome do agente
  (`principal`, `web-fetch`, `code-reviewer`...). Modelos humanoides CC0 entram na fase 3,
  atrás da mesma interface de renderização.

---

## 6. Decisões técnicas

| Assunto | Decisão | Motivo |
|---|---|---|
| Linguagem | Java 21 | jMonkeyEngine exige 17+; o `JAVA_HOME` global da máquina é Java 8, então o JDK 21 entra por sessão, como em outro projeto Java desta máquina |
| Build | Maven | já é o padrão dos projetos Java aqui e abre direto no NetBeans |
| Engine | jMonkeyEngine 3.7 (`jme3-core`, `jme3-desktop`, `jme3-lwjgl3`, `jme3-plugins`) | `jme3-plugins` traz o carregador de glTF/GLB |
| Interface | HUD do próprio jME (`guiNode` com `Quad` + `BitmapText`) na fase 1 | sem dependência extra e sem o risco de embutir canvas; painel Swing só na fase 3, se o spike provar que o canvas funciona |
| JSON | Jackson | já usado em outros projetos da casa |
| Testes | JUnit 5 | padrão da casa |

### Spike obrigatório antes da fase 1

Embutir o canvas do jME numa janela Swing é confiável com o backend LWJGL 2, que está
obsoleto; com LWJGL 3 o suporte a canvas AWT é instável no Windows. **A fase 1 não corre
esse risco:** abre a janela nativa do jME e desenha o painel no `guiNode`.

A primeira tarefa do plano é, mesmo assim, um spike curto: provar que a janela jME 3.9
abre no Windows 11 com JDK 21, carrega um `.glb` e sustenta 60 quadros por segundo. Se
falhar, cair para jME 3.8.1-stable antes de qualquer outra coisa.

A decisão sobre o canvas Swing fica para a fase 3 e não afeta `leitor` nem `mundo` — por
isso a fronteira entre eles existe.

---

## 7. Desempenho e limites

- Nunca carregar os 1,2 GB. O leitor abre apenas as sessões dentro da janela de tempo
  selecionada e lê o rabo de cada uma.
- Teto de 12 salas visíveis por andar; o excedente fica numa lista lateral "mais salas".
- Teto de 200 eventos em memória por trabalhador (fila circular); o painel lateral lê o
  arquivo sob demanda quando o usuário quer mais.
- Alvo: 60 quadros por segundo com 1 andar e 6 salas; mínimo aceitável 30 com o prédio
  cheio.
- Alvo de memória: abaixo de 1 GB de heap.

---

## 8. Testes

- **`leitor`:** fixtures `.jsonl` copiadas de sessões reais e anonimizadas, guardadas em
  `src/test/resources`. Casos: linha parcial sem `\n`, linha corrompida, arquivo que cresce
  entre leituras, arquivo novo aparecendo, UTF-8 com acento e emoji, rotação de sessão.
  Os testes nunca leem o diretório real do usuário.
- **`mundo`:** eventos sintéticos no padrão Arrange-Act-Assert. Casos: subagente nasce ao
  `tool_use Agent` e morre no `tool_result`; sala fica ociosa após 10 min; balão ambiente
  nunca coexiste com balão real; dois subagentes simultâneos ocupam mesas diferentes.
- **`cena3d` e `app`:** sem teste automático. Verificação visual por captura de tela,
  comparando com o estado esperado de uma fixture conhecida.
- Cobertura mínima de 80% em `leitor` e `mundo`.

---

## 9. Assets e licenças

- Código do Hermes3D: MIT (Copyright 2026 Luke The Dev). O arquivo `LICENSE` deve ser
  preservado em `assets/TERCEIROS.md` com a atribuição.
- Mobiliário (`chairDesk`, `desk`, `computerScreen`, `loungeSofa`, `kitchenCoffeeMachine`,
  `plantSmall1` e outros): nomenclatura do Furniture Kit do Kenney, CC0. **Baixar os
  originais na fonte**, para não depender de um fork de terceiro.
- Ambiente `office_env_1k.hdr`: padrão de nomes do Poly Haven, CC0; mesma orientação.
- Personagens: não existem no Hermes3D. Fase 3 usa um pacote CC0 (Kenney Mini Characters
  ou equivalente).
- Nenhum arquivo do Hermes3D é baixado automaticamente pelo build: os assets entram no
  repositório uma vez, revisados.

---

## 10. Fases de entrega

**Fase 1 — o andar vivo**
Spike do canvas. Leitor com tail e fixtures. Mundo com salas e um trabalhador principal.
Um andar (`C:\PROJETOS`), salas das sessões das últimas 24 h, mobiliário `.glb`, bonecos
cápsula, balão real, clique abrindo o painel. **Pronto quando:** abrir a janela com uma
conversa rodando em outra janela do Claude Code e ver a sala acender e o boneco agir.

**Fase 2 — os subagentes**
Leitura dos arquivos `subagents/`, boneco nascendo no `tool_use Agent`, caminhada até a
mesa, entrega do relatório e saída. **Pronto quando:** disparar um subagente e ver o ciclo
completo sem recarregar nada.

**Fase 3 — o prédio**
Os 10 andares, navegação entre eles, papo de escritório, luz de ociosidade, quadro de
produtividade a partir do `cost-state`, personagens humanoides. **Pronto quando:** o prédio
inteiro roda a 30 quadros por segundo com todos os andares carregados.

---

## 11. Riscos

| Risco | Mitigação |
|---|---|
| Canvas do jME no Windows 11 | spike na primeira tarefa; plano B já definido (§6) |
| Formato do `.jsonl` mudar numa atualização do Claude Code | leitor tolerante: campo desconhecido é ignorado, tipo desconhecido vira evento genérico; testes de fixture pegam a quebra |
| Histórico de 1,2 GB | janela de tempo e leitura só do rabo (§7) |
| Conteúdo sensível de cliente aparecendo na tela | tudo roda local, nada sai da máquina; balão real tem corte de caracteres; sem captura nem log de conteúdo |
| Virar um brinquedo caro de manter | escopo congelado nas três fases; nada de editar, responder ou configurar pela tela |

---

## 12. Decisões já tomadas (não reabrir sem motivo)

1. A alimentação é o *tail* dos `.jsonl`. Sem API, sem hook, sem gravar no
   `settings.json`.
2. A tela nunca escreve no Claude Code.
3. Prédio → andar (projeto) → sala (sessão) → trabalhadores.
4. Balão real e balão ambiente são visualmente distintos.
5. Trabalhador da fase 1 é cápsula com crachá; humanoide só na fase 3.
6. Painel lateral mostra os últimos 50 eventos e o texto completo do selecionado.
