#!/usr/bin/env python3
"""Gera a musica de fundo do audioguia com a ElevenLabs Music (instrumental).

Uso:
    python make_music.py              # gera o que faltar em musica/
    python make_music.py --force tema # refaz uma faixa
    python make_music.py --list       # mostra as faixas e os prompts

Faixas: tema (introducao), floresta (Rio Celeste, preguicas), vulcao (Arenal), pacifico (costa do Pacifico),
estrada (conversas para ouvir no carro).
A chave vem de ELEVENLABS_API_KEY ou de ~/.config/elevenlabs/api_key.
"""
import argparse
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

API = "https://api.elevenlabs.io/v1"
HERE = Path(__file__).resolve().parent
OUT = HERE / "musica"

COMMON = ("Instrumental background music to sit quietly under a spoken audio guide, no vocals, "
          "no big drops or sudden changes, steady and warm, gentle dynamics, ends softly. ")
TRACKS = {
    "tema": (180, COMMON + "Costa Rican folk theme: wooden marimba playing a sunny, lilting melody in 6/8 like a "
             "punto guanacasteco, nylon-string acoustic guitar strumming, soft quijongo-like bass and light hand "
             "percussion, welcoming and joyful, 96 bpm."),
    "floresta": (120, COMMON + "Lush cloud-forest and volcano atmosphere: gentle fingerpicked nylon guitar, soft "
                 "marimba arpeggios, warm low strings, light rain-stick and hand drums, misty, calm and full of "
                 "wonder, 72 bpm."),
    "pacifico": (120, COMMON + "Laid-back Pacific beach afternoon in Costa Rica: relaxed Latin acoustic guitar, "
                 "marimba, bongos and shaker, a touch of Caribbean calypso lilt, sunny and easygoing, 100 bpm."),
    "vulcao": (120, COMMON + "Arenal volcano at dawn, Costa Rica: deep low marimba and soft tribal frame drums, "
               "warm cello drone, slow nylon guitar, a sense of quiet power and earth, majestic but gentle, 68 bpm."),
    "estrada": (150, COMMON + "Costa Rican road trip: cheerful swing criollo and cumbia tica feel, marimba lead, "
                "nylon guitar and light accordion, walking bass, soft güiro, relaxed driving groove, 104 bpm."),
}


def api_key():
    key = os.environ.get("ELEVENLABS_API_KEY", "").strip()
    shared = Path.home() / ".config/elevenlabs/api_key"
    if not key and shared.exists():
        key = shared.read_text(encoding="utf-8").strip()
    if not key:
        sys.exit("Falta ELEVENLABS_API_KEY (ou ~/.config/elevenlabs/api_key).")
    return key


def music(key, prompt, seconds):
    body = {"prompt": prompt, "music_length_ms": int(seconds * 1000), "force_instrumental": True}
    req = urllib.request.Request(f"{API}/music?output_format=mp3_44100_128", data=json.dumps(body).encode(),
                                 headers={"xi-api-key": key, "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=600) as r:
            return r.read()
    except urllib.error.HTTPError as e:
        sys.exit(f"Erro HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:400]}")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--force", nargs="*", help="refazer estas faixas (sem nomes: todas)")
    ap.add_argument("--list", action="store_true")
    a = ap.parse_args()
    if a.list:
        for k, (s, p) in TRACKS.items():
            print(f"{k} ({s} s): {p}\n")
        return
    OUT.mkdir(exist_ok=True)
    force = set(TRACKS) if a.force == [] else set(a.force or [])
    key = api_key()
    for name, (secs, prompt) in TRACKS.items():
        target = OUT / f"{name}.mp3"
        if target.exists() and name not in force:
            continue
        data = music(key, prompt, secs)
        target.write_bytes(data)
        print(f"  {target.name}  {len(data) // 1024} kB", flush=True)
    print("Feito.")


if __name__ == "__main__":
    main()
