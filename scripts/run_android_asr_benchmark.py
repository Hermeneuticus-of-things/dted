"""Reproducible on-device Android ASR benchmark runner for D&TED.

Feeds identical 16 kHz mono PCM WAV Romanian clips into every installed local
model (`whisper-turbo`, `parakeet-tdt-v3`, `whisper-base`) across CPU and NNAPI
directly inside the installed D&TED Android APK on a real phone via ADB, then
computes raw vs. post-processed WER, CER, diacritic accuracy, latency percentiles,
RTF, RAM (PSS MB), and thermal status, and writes `android/docs/ROMANIAN_ASR_BENCHMARK.md`.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import time
import unicodedata
from pathlib import Path
from typing import Any

ADB_CANDIDATES = [
    Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk" / "platform-tools" / "adb.exe",
    Path("C:/Android/Sdk/platform-tools/adb.exe"),
]

BENCH_REMOTE_DIR = "/sdcard/Android/data/com.dted.android/files/bench"
REMOTE_RESULT_JSON = f"{BENCH_REMOTE_DIR}/asr_benchmark_results.json"

RO_DIACRITICS = set("ăâîșțĂÂÎȘȚ")
CEDILLAS = set("şţŞŢ")


def find_adb() -> str:
    for c in ADB_CANDIDATES:
        if c.is_file():
            return str(c)
    return "adb"


def run_adb(adb: str, *args: str, check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        [adb, *args],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=check,
    )


def normalize_for_wer(text: str) -> list[str]:
    t = unicodedata.normalize("NFC", text.lower())
    t = re.sub(r"[^\w\săâîșț]", " ", t)
    return [w for w in t.split() if w]


def levenshtein(a: list[Any], b: list[Any]) -> int:
    if len(a) < len(b):
        a, b = b, a
    if not b:
        return len(a)
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        curr = [i]
        for j, cb in enumerate(b, 1):
            cost = 0 if ca == cb else 1
            curr.append(min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost))
        prev = curr
    return prev[-1]


def compute_wer(ref: str, hyp: str) -> float:
    r = normalize_for_wer(ref)
    h = normalize_for_wer(hyp)
    if not r:
        return 0.0 if not h else 1.0
    return levenshtein(r, h) / len(r)


def compute_cer(ref: str, hyp: str) -> float:
    r = list(re.sub(r"\s+", " ", unicodedata.normalize("NFC", ref.lower())).strip())
    h = list(re.sub(r"\s+", " ", unicodedata.normalize("NFC", hyp.lower())).strip())
    if not r:
        return 0.0 if not h else 1.0
    return levenshtein(r, h) / len(r)


def diacritic_retention(ref: str, hyp: str) -> float:
    ref_d = [c for c in unicodedata.normalize("NFC", ref.lower()) if c in RO_DIACRITICS]
    if not ref_d:
        return 1.0
    hyp_d = [c for c in unicodedata.normalize("NFC", hyp.lower()) if c in RO_DIACRITICS]
    matched = 0
    hyp_pool = list(hyp_d)
    for c in ref_d:
        if c in hyp_pool:
            matched += 1
            hyp_pool.remove(c)
    return matched / len(ref_d)


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    s = sorted(values)
    idx = min(len(s) - 1, max(0, int(round((p / 100.0) * (len(s) - 1)))))
    return s[idx]


def generate_markdown_report(data: dict[str, Any], refs: dict[str, str], out_md: Path) -> None:
    lines: list[str] = [
        "# D&TED Android — Benchmark ASR Limba Română (Executat pe Telefon Real)",
        "",
        "**Arie:** exclusiv aplicația nativă Android (`LocalWhisperEngine.kt` + `sherpa-onnx 2.0.3`, 0% Google).  ",
        f"**Dispozitiv real:** `{data.get('device_manufacturer', '')} {data.get('device_model', '')}` · SoC `{data.get('soc_model', '')}` · Android SDK `{data.get('android_sdk', '')}`  ",
        f"**Runtime:** `{data.get('runtime', '')}`  ",
        f"**Corpus audio:** `{data.get('wav_count', 0)}` fișiere identice PCM 16 kHz mono 16-bit (aceleași fișiere rulate pe toate modelele și backend-urile).",
        "",
        "---",
        "",
        "## 1. Rezumat comparativ pe dispozitiv real (Model × Backend)",
        "",
        "| Model | Backend solicitat | Backend inițializat | Fallback CPU | Încărcare (ms) | Decode P50 (ms) | Decode P95 (ms) | RTF mediu | WER Raw | WER Post | CER Post | Diacritice | Cedile | RAM PSS (MB) | Stare termică |",
        "|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|",
    ]

    for run in data.get("runs", []):
        clips = run.get("clips", [])
        dec_ms = [float(c["decode_ms"]) for c in clips]
        rtfs = [float(c["rtf"]) for c in clips]
        wer_raws, wer_posts, cer_posts, diac_rates = [], [], [], []
        cedillas = 0
        for c in clips:
            fname = c["file"]
            raw_t = c.get("raw_text", "")
            post_t = c.get("post_text", "")
            cedillas += sum(1 for ch in post_t if ch in CEDILLAS)
            if fname in refs and refs[fname].strip():
                ref = refs[fname]
                wer_raws.append(compute_wer(ref, raw_t))
                wer_posts.append(compute_wer(ref, post_t))
                cer_posts.append(compute_cer(ref, post_t))
                diac_rates.append(diacritic_retention(ref, post_t))

        avg = lambda xs: (sum(xs) / len(xs)) if xs else 0.0
        wer_raw_s = f"{avg(wer_raws)*100:.1f}%" if wer_raws else "N/A"
        wer_post_s = f"{avg(wer_posts)*100:.1f}%" if wer_posts else "N/A"
        cer_post_s = f"{avg(cer_posts)*100:.1f}%" if cer_posts else "N/A"
        diac_s = f"{avg(diac_rates)*100:.1f}%" if diac_rates else "N/A"

        lines.append(
            f"| `{run['model_id']}` | `{run['provider_requested']}` | `{run['provider_initialized']}` | "
            f"{'DA' if run.get('did_fallback_to_cpu') else 'Nu'} | {run.get('load_ms', 0)} | "
            f"{percentile(dec_ms, 50):.0f} | {percentile(dec_ms, 95):.0f} | {avg(rtfs):.3f} | "
            f"{wer_raw_s} | {wer_post_s} | {cer_post_s} | {diac_s} | {cedillas} | "
            f"{run.get('pss_mb_after', 0)} | {run.get('thermal_status', -1)} |"
        )

    lines += ["", "---", "", "## 2. Transcrieri detaliate per clip (Raw vs. Post-procesat)", ""]
    for run in data.get("runs", []):
        lines.append(f"### `{run['model_id']}` (`{run['provider_requested']}` → `{run['provider_initialized']}`)")
        if run.get("error"):
            lines.append(f"> Eroare: `{run['error']}`")
        lines.append("")
        lines.append("| Fișier | Durată (s) | Decode (ms) | Referință | Raw ASR | Post-procesat (`RomanianTextProcessor`) |")
        lines.append("|---|---:|---:|---|---|---|")
        for c in run.get("clips", []):
            ref = refs.get(c["file"], "(voce reală fără transcriere de referință)").replace("|", "\\|")
            raw_t = c.get("raw_text", "").replace("|", "\\|").replace("\n", " ")
            post_t = c.get("post_text", "").replace("|", "\\|").replace("\n", " ")
            lines.append(
                f"| `{c['file']}` | {c['duration_sec']:.2f} | {c['decode_ms']} | {ref} | {raw_t} | {post_t} |"
            )
        lines.append("")

    out_md.parent.mkdir(parents=True, exist_ok=True)
    out_md.write_text("\n".join(lines), encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--wav-dir", type=Path, required=True)
    parser.add_argument("--refs", type=Path, required=True)
    parser.add_argument("--out-json", type=Path, required=True)
    parser.add_argument("--out-md", type=Path, required=True)
    parser.add_argument("--providers", default="cpu,nnapi")
    parser.add_argument("--timeout", type=int, default=300)
    args = parser.parse_args()

    adb = find_adb()
    run_adb(adb, "shell", f"mkdir -p {BENCH_REMOTE_DIR}")
    run_adb(adb, "shell", f"rm -f {BENCH_REMOTE_DIR}/*.wav {REMOTE_RESULT_JSON}")

    wavs = sorted(args.wav_dir.glob("*.wav"))
    if not wavs:
        print("No WAV files found in", args.wav_dir, file=sys.stderr)
        return 1
    for w in wavs:
        run_adb(adb, "push", str(w), f"{BENCH_REMOTE_DIR}/{w.name}")

    run_adb(
        adb,
        "shell",
        "am",
        "start",
        "-S",
        "-W",
        "-n",
        "com.dted.android/.KeyboardLabActivity",
        "--ez",
        "run_asr_benchmark",
        "true",
        "--es",
        "providers",
        args.providers,
    )

    deadline = time.time() + args.timeout
    while time.time() < deadline:
        chk = run_adb(adb, "shell", f"test -f {REMOTE_RESULT_JSON} && echo READY", check=False)
        if "READY" in chk.stdout:
            break
        time.sleep(2)
    else:
        print("Timeout waiting for on-device ASR benchmark JSON", file=sys.stderr)
        return 2

    args.out_json.parent.mkdir(parents=True, exist_ok=True)
    run_adb(adb, "pull", REMOTE_RESULT_JSON, str(args.out_json))
    data = json.loads(args.out_json.read_text(encoding="utf-8"))
    refs = json.loads(args.refs.read_text(encoding="utf-8")) if args.refs.is_file() else {}
    generate_markdown_report(data, refs, args.out_md)
    print(f"Benchmark complete: {args.out_md}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
