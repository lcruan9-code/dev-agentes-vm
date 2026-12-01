# LC OFFICE - fase 1 (execucao por subagente)

Base: 4bfdbf6

Tarefa 1: completa (commits a91d39a..d38cdd8, revisao limpa apos 2 correcoes)
Tarefa 2: completa (commits d38cdd8..289a821, revisao limpa apos 1 correcao + fix do jacoco)
  Menores em aberto (triar na revisao final da branch):
  - ParserLinha: javadoc diz "nunca explode", mas RuntimeException nao-JSON agora sobe
  - ParserLinha: guard `no == null` e codigo morto (readTree nao devolve null aqui)
  - teste repassa_projeto_origem_e_agente: afirmacao fraca (so checa payload().isObject())
  - teste conta_linhas_descartadas: nao prova que linha valida NAO incrementa
  - jacoco includes por nome exato: subpacote futuro (ex. leitor.x) ficaria fora da regra
  - regra do pacote `mundo` ainda e inerte (pacote nasce na Tarefa 6)
Tarefa 3: completa (commits 289a821..3309066, 16 testes, leitor 94,8%)
  Critico encontrado e corrigido: linha > bloco travava o tail para sempre (defeito do plano).
  Menores em aberto (triar na revisao final):
  - troca de arquivo nao e detectada se o byte em offset-1 por acaso for \n
  - (int) tamanhoLinha estoura se linhaMaxima > Integer.MAX_VALUE (so pelo construtor de pacote)
  - laco de preenchimento do doFim (bloco > 8192) sem teste direto
Tarefa 4: completa (commits 3309066..6a5bd87, 12 testes, leitor 95,0%)
  Importante corrigido: UncheckedIOException do Files.list escapava do catch e podia matar a thread.
  Verificado contra a pasta real: 492 arquivos / 7 projetos em 52ms, sem excecao.
  Menores em aberto (triar na revisao final):
  - falhasAcumuladas() cresce a cada ciclo enquanto o problema durar: a UI deve mostrar "ha falhas", nao o numero
  - caminho .jsonl que nao e arquivo regular e descartado sem contar como falha
  - ramos reais de falha de E/S sem teste (nao ha jeito portavel de forcar no Windows)
  - custo da varredura cresce com o historico inteiro, nao com a janela (hoje 52ms, medido)
  DECISAO carregada para a Tarefa 8: separar cadencia (varredura a cada 2-5s, leitura a cada 500ms),
  pois 52ms a cada 500ms seria ~10% de um nucleo o tempo todo.
Tarefa 5: completa (commits 6a5bd87..75aec0c, 12 testes, leitor 96,3%) - MODULO leitor FECHADO
  Importante corrigido: ordenacao global por horario embaralhava eventos do MESMO arquivo.
  Medido nos arquivos reais: 24% dos eventos nao tem horario, e os que tem vem fora de ordem
  (3.666 de 76.237 linhas numa sessao; ex.: 19:10:05 seguido de 19:07:45, tipo attachment).
  Solucao: chave efetiva = maior horario visto no arquivo ate a linha + sort estavel.
  Verificado ponta a ponta na pasta real: 2.381 eventos em 415ms na 1a coleta, 0 na 2a,
  5 sessoes, 23 trabalhadores, nenhum evento sem sessaoId.
  Menores em aberto (triar na revisao final):
  - arquivo que falha ao abrir nao entra no mapa: contador sobe a cada ciclo (log sai 1x)
  - IOException no meio de lerNovasLinhas descarta linhas ja lidas com offset ja avancado
  - comSessao: principal usa o sessionId da linha, nao o do arquivo (divergem em sessao retomada)
  DECISAO para a Tarefa 8: Config.ULTIMAS_LINHAS = 80 (nao 200). Com 200 a 1a coleta traz
  ~2.400 eventos de uma vez; 80 cobre com folga o painel de 50 eventos e corta o pico de memoria.
  DECISAO para a Tarefa 6/7: o 1o lote e hidratacao (eventos de horas atras). O Mundo ja trata
  isso ao usar o horario do evento e marcar OCIOSO em avancarRelogio - nao mexer.
Tarefa 6: completa (17 testes, 80 no total, mundo >90% linhas)
  Defeito preventivo corrigido na revisao: cortar() podia partir par substituto UTF-16 (emoji) no limite de 160 chars;
  construtores compactos dos records copiam listas para garantir imutabilidade.
Tarefa 7: completa (9 testes de Mundo, 89 no total, mundo ~95% linhas)
  Defeito preventivo corrigido: ultimoEvento mantido monotonico na ordem do arquivo (horario antigo fora de ordem
  nao retrocede ultimoEvento nem marca OCIOSO prematuramente); eventos DESCONHECIDO e subagente sem id sao ignorados.
Tarefa 8: completa (4 testes de CicloLeitura, 93 no total, leitor/mundo >90% linhas)
  Desvios aplicados conforme decisoes: Config.ULTIMAS_LINHAS = 80; cadencias separadas em LeitorEscritorio
  (leitura incremental a cada 500ms via Config.INTERVALO_PADRAO, descoberta a cada 3s via Config.INTERVALO_DESCOBERTA).
  Sondas reais confirmadas: 495 arquivos em 54ms; 1a coleta 2.667 eventos em 382ms, 2a coleta 0 eventos em 52ms.
Tarefa 9: completa (17 modelos .glb + TERCEIROS.md + cena 3D verificada por captura em docs/capturas/fase1-sala.png)
  Desvios/correcoes visuais na inspecao da captura: fundo do BalaoFala movido para Bucket.Opaque para eliminar
  Z-rejection do BitmapText; quebra de linha manual no balao; grade 3x2 por sala (teto 6 estacoes) e placa a y=3.8f.
Tarefa 10: completa (94 testes, cobertura atendida) - FASE 1 CONCLUIDA
  Terminada aqui depois que os creditos do Antigravity acabaram. Ele deixou o teste em
  vermelho com a intencao certa, e a implementacao faltando:
  - linha type=user que so traz tool_result nao e pedido novo. Medido nos transcripts reais:
    13.216 de 14.150 linhas type=user (93%) sao retorno de ferramenta. Sem isso o boneco
    voltava a ESPERANDO o tempo todo e o balao enchia de saida de comando.
  Acrescentado: captura de conferencia na AplicacaoEscritorio (-Dlcoffice.captura=...),
  que grava so o quadro renderizado pelo jME. Foi ela que revelou os problemas abaixo.
  Legibilidade corrigida apos a 1a captura com dados reais (nada disso aparece em teste):
  - placa da sala virava faixa gigante atravessando salas vizinhas (titulo sem limite de
    largura); agora corta em 24 caracteres e perde a marcacao markdown;
  - todo trabalhador mostrava balao, inclusive quem falou ha horas: seis balcoes de
    relatorio antigo empilhados. Agora so quem falou nos ultimos 3 minutos (referencia e
    o ultimo evento da sala, nao o relogio);
  - markdown cru no balao (**negrito**, ## titulo, crase) saneado so na cena; o painel
    lateral continua mostrando o texto como veio;
  - camera reenquadrada para o andar inteiro e painel de estatisticas do jME desligado.
  Verificado com a janela aberta sobre os dados reais: 6 salas, 119 quadros por segundo,
  painel lateral mostrando a atividade e o historico corretos. Captura em
  docs/capturas/fase1-legivel1.png.
  Polimento que fica para a fase 3 (nao e defeito, e acabamento):
  - placa de sala da fila da frente passa visualmente por cima do piso da fila de tras;
  - nomes de cracha se sobrepoem quando a sala tem muitos subagentes;
  - painel lateral cobre a sala mais a direita quando esta aberto.
