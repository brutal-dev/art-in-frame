#!/usr/bin/env python3
"""Auditoria de dependências via OSV (api.osv.dev) — Etapa 8 (DevOps).

Substitui o OWASP dependency-check enquanto não há chave NVD (decisão registrada
em docs/07-seguranca.md, achado F-03): consulta a API pública do OSV (ecossistemas
Android e Maven) para as dependências diretas de runtime em app/build.gradle.kts.

Uso: python3 scripts/osv-audit.py
Saída: resumo por dependência; exit 1 se qualquer vulnerabilidade for encontrada.
"""

import json
import re
import sys
import urllib.request

BUILD_FILE = "app/build.gradle.kts"
OSV_QUERY = "https://api.osv.dev/v1/query"
ECOSYSTEMS = ("Android", "Maven")
DEP_RE = re.compile(r'implementation\("([^"]+):([^"]+):([^"]+)"\)')


def direct_runtime_deps(path: str):
    with open(path, encoding="utf-8") as fh:
        text = fh.read()
    seen = set()
    for group, artifact, version in DEP_RE.findall(text):
        name = f"{group}:{artifact}"
        if name not in seen:
            seen.add(name)
            yield name, version


def query_osv(name: str, version: str):
    vulns = []
    for eco in ECOSYSTEMS:
        body = json.dumps({"version": version, "package": {"name": name, "ecosystem": eco}}).encode()
        req = urllib.request.Request(OSV_QUERY, data=body, headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                data = json.load(resp)
        except Exception as exc:  # rede indisponível: falha explícita, não silenciosa
            print(f"ERRO ao consultar OSV para {name}@{version} ({eco}): {exc}")
            return None
        for vuln in data.get("vulns", []):
            vulns.append((eco, vuln.get("id"), vuln.get("summary", "")))
    return vulns


def main() -> int:
    failed = False
    for name, version in direct_runtime_deps(BUILD_FILE):
        vulns = query_osv(name, version)
        if vulns is None:
            return 1
        if vulns:
            failed = True
            print(f"VULNERÁVEL {name}@{version}:")
            for eco, vid, summary in vulns:
                print(f"  [{eco}] {vid}: {summary[:100]}")
        else:
            print(f"ok {name}@{version}: 0 vulnerabilidades")
    if failed:
        print("AUDITORIA FALHOU: vulnerabilidades encontradas (bloqueia o pipeline).")
        return 1
    print("AUDITORIA OK: 0 vulnerabilidades nas dependências diretas de runtime.")
    return 0


if __name__ == "__main__":
    sys.exit(main())