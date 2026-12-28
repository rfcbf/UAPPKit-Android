#!/usr/bin/env python3
"""Copia para o Android os textos do UAPPKit do iPhone (Localizable.xcstrings).

Uso: python3 scripts/gerar_textos.py [pasta do UAPPKit]   (padrão: ../UAPPKit)

Só entram as chaves citadas no código Kotlin. Texto novo ou corrigido nasce no iPhone e vem para cá por aqui.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
KIT = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "UAPPKit"
CODE = ROOT / "uappkit/src/main/kotlin"
OUTPUT = ROOT / "uappkit/src/main/assets/uappkit_textos.json"

catalog = json.loads((KIT / "Sources/UAPPKit/Resources/Localizable.xcstrings").read_text())["strings"]
code = "\n".join(path.read_text() for path in CODE.rglob("*.kt"))
# "status." + chave e "priority." + chave são montadas em tempo de execução: entra o grupo inteiro.
groups = ("status.", "category.", "priority.", "support.topic.", "feedback.sort.")
keys = sorted(
    key for key in catalog
    if f'"{key}"' in code or (key.startswith(groups) and f'"{key[:key.rindex(".") + 1]}' in code)
)

texts = {}
missing = []
for key in keys:
    translations = {
        language: value["stringUnit"]["value"]
        for language, value in catalog[key]["localizations"].items() if "stringUnit" in value
    }
    texts[key] = dict(sorted(translations.items()))
    missing += [f"{key}: {language}" for language in ("pt-BR", "en") if language not in translations]

used = set(re.findall(r'uappText\(\s*"([^"$]+)"', code))
missing += [f"{key}: não existe no catálogo" for key in sorted(used - catalog.keys())]
if missing:
    sys.exit("Faltam textos:\n" + "\n".join(missing))

OUTPUT.write_text(json.dumps(texts, ensure_ascii=False, indent=1, sort_keys=True) + "\n")
print(f"{len(texts)} textos em {OUTPUT.relative_to(ROOT)}")
