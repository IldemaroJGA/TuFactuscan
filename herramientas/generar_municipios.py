"""
TuFactuScan - Genera la lista de municipios que usa la app en el registro.

Uso (una vez al año, cuando el INE publique la nueva relación a 1 de enero):
  1. Descarga el conjunto "Organización administrativa de España" de Code for
     Spain (dominio público, ODC-PDDL), que procesa la lista oficial del INE:
        git clone --depth 1 https://github.com/codeforspain/ds-organizacion-administrativa.git
  2. Ejecuta desde la carpeta del proyecto:
        python herramientas/generar_municipios.py ds-organizacion-administrativa/data
  3. Se sobrescribe android/app/src/main/assets/municipios.csv. Revisa el
     resumen que imprime y haz commit.

Formato de salida (UTF-8, separado por ";"), una línea por municipio:
  codigo_ine;municipio;provincia
  28079;Madrid;Madrid
La provincia sale del propio municipio (no del código postal), así que siempre
es correcta. Ver docs/fase3/municipios.md.
"""
import csv
import sys
from pathlib import Path

SALIDA = Path("android/app/src/main/assets/municipios.csv")


def leer(ruta: Path) -> list[dict]:
    with ruta.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit("Uso: python herramientas/generar_municipios.py <carpeta data de Code for Spain>")
    datos = Path(sys.argv[1])
    provincias = {p["provincia_id"]: p["nombre"].strip() for p in leer(datos / "provincias.csv")}
    filas = []
    for m in leer(datos / "municipios.csv"):
        provincia = provincias.get(m["provincia_id"])
        if provincia is None:
            sys.exit(f"Provincia desconocida {m['provincia_id']} en el municipio {m['municipio_id']}")
        nombre = m["nombre"].strip()
        if ";" in nombre or ";" in provincia:
            sys.exit(f"Nombre con ';' (rompería el formato): {nombre}")
        filas.append((m["municipio_id"].strip(), nombre, provincia))

    filas.sort(key=lambda f: (f[1].casefold(), f[2].casefold()))
    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    with SALIDA.open("w", encoding="utf-8", newline="\n") as f:
        f.write("codigo_ine;municipio;provincia\n")
        for fila in filas:
            f.write(";".join(fila) + "\n")
    print(f"{len(filas)} municipios de {len(provincias)} provincias -> {SALIDA}")


if __name__ == "__main__":
    main()
