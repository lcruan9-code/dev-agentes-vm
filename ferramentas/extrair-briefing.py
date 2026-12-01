"""Extrai o texto de uma tarefa do plano para um arquivo de briefing."""
import pathlib
import re
import sys

PLANO = pathlib.Path(r"C:\PROJETOS\lc-office\docs\superpowers\plans\2026-11-30-lc-office-fase1.md")
DESTINO = pathlib.Path(r"C:\PROJETOS\lc-office\.superpowers\sdd")


def main() -> int:
    numero = int(sys.argv[1])
    texto = PLANO.read_text(encoding="utf-8")

    inicio = re.search(r"^### Tarefa %d: .*$" % numero, texto, re.MULTILINE)
    if not inicio:
        print("tarefa %d nao encontrada" % numero)
        return 1
    seguinte = re.search(r"^### Tarefa %d: " % (numero + 1), texto, re.MULTILINE)
    fim = seguinte.start() if seguinte else len(texto)
    corpo = texto[inicio.start():fim].rstrip()

    restricoes = texto[texto.index("## Restricoes globais".replace("Restricoes", "Restri\u00e7\u00f5es")):texto.index("## Mapa de arquivos")].rstrip()

    DESTINO.mkdir(parents=True, exist_ok=True)
    arquivo = DESTINO / ("tarefa-%d-brief.md" % numero)
    arquivo.write_text(restricoes + "\n\n---\n\n" + corpo + "\n", encoding="utf-8")
    print(arquivo)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
