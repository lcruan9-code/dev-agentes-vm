# Tarefa 4 - correcoes da revisao
- Excecoes IOException|UncheckedIOException capturadas em todos os niveis; raiz inexistente/ilegivel devolve lista vazia.
- Falhas: Logger WARNING, deduplicado por caminho; falhasAcumuladas() (AtomicLong).
- Timestamp lido uma vez por arquivo (Files.readAttributes + record Candidato).
- 9 testes novos (12 no total na classe). verify: 51 testes verdes; cobertura de linhas do pacote leitor 211/222 = 95,0%.
- Limitacao: os caminhos reais de falha de E/S so sao testados via registrarFalha (nao ha como forcar pasta ilegivel portavelmente no Windows).
