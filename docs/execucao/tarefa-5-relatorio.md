# Tarefa 5 - correcoes da revisao

- C1: coletar() agora calcula chave efetiva por evento (maior horario nao nulo ja visto no arquivo; Instant.MIN antes do primeiro) e ordena de forma estavel por ela. Ordem interna do arquivo preservada; momento() entregue nao muda. 3 testes novos.
- C2: registrarFalha(arquivo, e) chamado nos dois catch (abertura do tail e leitura). Teste de isolamento: diretorio .jsonl NAO serve (a varredura filtra por isRegularFile e nunca o lista), entao o teste usa arquivo regular com ACL DENY READ_DATA (Windows) / permissoes POSIX vazias; usa assumeFalse se o SO nao negar a abertura. No Windows rodou (0 skipped), provou entrega do outro arquivo e que falhasAcumuladas() subiu.
- C3: construtor lanca IllegalArgumentException se ultimasLinhas < 0; assertThrows.
- C4: Javadoc com uma thread so e aviso da primeira coleta historica.
- Extra: teste de corte por ultimasLinhas (5 linhas, limite 2 -> 2 ultimas).
- LeitorEscritorioTest: 12 testes verdes. verify: 63 testes verdes, checks JaCoCo ok.
- Cobertura de linhas do pacote leitor (jacoco.csv): 259 cobertas / 10 perdidas = 96,3%.
