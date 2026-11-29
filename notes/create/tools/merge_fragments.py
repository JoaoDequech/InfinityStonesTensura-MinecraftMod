#!/usr/bin/env python3
"""Merge lang and sound fragment JSON files into the main assets.

Reads all notes/create/lang/*.json and appends missing keys to en_us.json.
Reads all notes/create/sounds/*.json and appends missing entries to sounds.json.
Idempotent: running twice does not duplicate keys. Preserves UTF-8 without BOM.
"""
import json
import sys
from pathlib import Path


def merge_lang(base: Path, fragments_dir: Path) -> None:
    if not fragments_dir.exists():
        print(f"No lang fragments dir: {fragments_dir}")
        return
    added = 0
    with base.open("r", encoding="utf-8") as f:
        data = json.load(f)
    for frag in sorted(fragments_dir.glob("*.json")):
        with frag.open("r", encoding="utf-8") as f:
            extra = json.load(f)
        for k, v in extra.items():
            if k not in data:
                data[k] = v
                added += 1
    # Preserve CRLF + 4-space indent + trailing newline
    text = json.dumps(data, indent=4, ensure_ascii=False)
    text = text.replace("\n", "\r\n") + "\r\n"
    base.write_text(text, encoding="utf-8")
    print(f"Lang: {added} new key(s) merged into {base.name}")


def merge_sounds(base: Path, fragments_dir: Path) -> None:
    if not fragments_dir.exists():
        print(f"No sounds fragments dir: {fragments_dir}")
        return
    added = 0
    with base.open("r", encoding="utf-8") as f:
        data = json.load(f)
    for frag in sorted(fragments_dir.glob("*.json")):
        with frag.open("r", encoding="utf-8") as f:
            extra = json.load(f)
        for k, v in extra.items():
            if k not in data:
                data[k] = v
                added += 1
    text = json.dumps(data, indent=4, ensure_ascii=False)
    text = text.replace("\n", "\r\n") + "\r\n"
    base.write_text(text, encoding="utf-8")
    print(f"Sounds: {added} new entry/entries merged into {base.name}")


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[2]  # notes/create/tools -> repo root
    assets = root / "src" / "main" / "resources" / "assets" / "infinity"
    notes = root / "notes" / "create"
    merge_lang(assets / "lang" / "en_us.json", notes / "lang")
    merge_sounds(assets / "sounds.json", notes / "sounds")