"""
Suită de benchmark lingvistic & performanță (GPU vs CPU) pentru modelele LLM locale (Ollama)
în limba română: DOOM 3, diacritice + Unicode strict (fără sedile), perechi minime,
gramatică stil BLiMP-RO/GRILE, punctuație/stil, TTFT (ms) și Throughput (tokens/s).
"""
from __future__ import annotations

import json
import re
import sys
import time
import urllib.request
from dataclasses import asdict, dataclass
from datetime import datetime
from pathlib import Path

OLLAMA_URL = "http://127.0.0.1:11434"
REPO_ROOT = Path(__file__).resolve().parents[1]
DATASET_PATH = REPO_ROOT / "scripts" / "ro_benchmark_dataset.json"
REPORT_MD = REPO_ROOT / "docs" / "BENCHMARK_RO_RESULTS.md"
RAW_JSON = Path(r"C:\Users\Ionut\.gemini\antigravity\brain\cca657ee-0390-4417-89bc-8d70430b1675\scratch\benchmark_ro_results.json")


@dataclass
class ModelSummary:
    model: str
    backend: str
    diacritice_pct: float
    gramatica_pct: float
    stil_pct: float
    total_pct: float
    cedilla_errors: int
    avg_ttft_ms: float
    avg_tok_s: float
    status: str  # ADMIS / ELIMINAT
    failed_ids: list[str]


def list_ollama_models() -> list[str]:
    req = urllib.request.Request(f"{OLLAMA_URL}/api/tags")
    with urllib.request.urlopen(req, timeout=10) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    # Sortăm după dimensiune crescătoare ca să testăm rapid și predictibil
    models = sorted(data.get("models", []), key=lambda m: m.get("size", 0))
    return [m["name"] for m in models]


def query_ollama(model: str, prompt: str, *, num_gpu: int | None = None) -> tuple[str, float, float]:
    """Returnează (text, ttft_ms, tok_per_sec)."""
    options: dict = {"temperature": 0.0, "num_predict": 120}
    if num_gpu is not None:
        options["num_gpu"] = num_gpu
    payload = {
        "model": model,
        "messages": [
            {
                "role": "system",
                "content": "Ești un expert lingvist de limba română (norma DOOM 3). Răspunde concis, strict la cerință, folosind diacritice corecte cu virgulă dedesubt (ș, ț).",
            },
            {"role": "user", "content": prompt},
        ],
        "stream": True,
        "think": False,
        "options": options,
    }
    req = urllib.request.Request(
        f"{OLLAMA_URL}/api/chat",
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
    )
    t0 = time.perf_counter()
    first_tok_t: float | None = None
    chunks: list[str] = []
    eval_count = 0
    eval_duration_ns = 0

    with urllib.request.urlopen(req, timeout=180) as resp:
        for raw_line in resp:
            line = raw_line.decode("utf-8", errors="replace").strip()
            if not line:
                continue
            obj = json.loads(line)
            msg = obj.get("message") or {}
            content = msg.get("content", "")
            if content:
                if first_tok_t is None:
                    first_tok_t = time.perf_counter()
                chunks.append(content)
            if obj.get("done"):
                eval_count = int(obj.get("eval_count") or 0)
                eval_duration_ns = int(obj.get("eval_duration") or 0)
                break

    total_t = time.perf_counter() - t0
    ttft_ms = ((first_tok_t - t0) * 1000.0) if first_tok_t is not None else (total_t * 1000.0)
    tok_s = (eval_count / (eval_duration_ns / 1e9)) if eval_duration_ns > 0 and eval_count > 0 else 0.0
    text = "".join(chunks).strip()
    # Eliminăm eventuale blocuri <think>...</think> dacă un model le emite totuși
    text = re.sub(r"<think>.*?</think>", "", text, flags=re.DOTALL).strip()
    return text, ttft_ms, tok_s


def evaluate_item(item: dict, response: str) -> tuple[bool, bool]:
    """Returnează (passed, has_cedilla_error)."""
    has_cedilla = ("\u015f" in response or "\u0163" in response or "\u015e" in response or "\u0162" in response)
    low = response.lower()

    if "expected_choice" in item:
        exp = item["expected_choice"].upper()
        # Acceptăm "B", "B)", "Varianta B", etc. la început
        m = re.search(r"\b([AB])\b", response.upper())
        passed = bool(m and m.group(1) == exp)
        return passed, has_cedilla

    ok = True
    for req in item.get("must_contain", []):
        if req.lower() not in low:
            ok = False
            break
    for bad in item.get("must_not_contain", []):
        if bad.lower() in low:
            ok = False
            break
    min_w = item.get("min_words", 0)
    if min_w and len(response.split()) < min_w:
        ok = False
    return ok and not has_cedilla, has_cedilla


def benchmark_model(model: str, dataset: list[dict], *, backend_label: str = "GPU (CUDA)", num_gpu: int | None = None) -> tuple[ModelSummary, list[dict]]:
    print(f"\n>>> Evaluare: {model} [{backend_label}]")
    # Warmup scurt ca TTFT să nu includă doar încărcarea de pe disc la primul prompt
    try:
        query_ollama(model, "Spune doar: Salut.", num_gpu=num_gpu)
    except Exception as exc:
        print(f"  [SKIP/ERR] Warmup eșuat: {exc}")
        return ModelSummary(model, backend_label, 0, 0, 0, 0, 0, 0, 0, "EROARE", ["WARMUP"]), []

    cat_pass = {"diacritice_doom3": 0, "gramatica_grile": 0, "punctuatie_stil": 0}
    cat_tot = {"diacritice_doom3": 0, "gramatica_grile": 0, "punctuatie_stil": 0}
    ttfts: list[float] = []
    tok_ss: list[float] = []
    cedillas = 0
    failed_ids: list[str] = []
    details: list[dict] = []

    for item in dataset:
        cat = item["category"]
        cat_tot[cat] += 1
        try:
            ans, ttft_ms, tok_s = query_ollama(model, item["prompt"], num_gpu=num_gpu)
            passed, has_ced = evaluate_item(item, ans)
        except Exception as exc:
            ans, ttft_ms, tok_s, passed, has_ced = f"ERROR: {exc}", 0.0, 0.0, False, False

        if passed:
            cat_pass[cat] += 1
        else:
            failed_ids.append(item["id"])
        if has_ced:
            cedillas += 1
        if ttft_ms > 0:
            ttfts.append(ttft_ms)
        if tok_s > 0:
            tok_ss.append(tok_s)
        details.append({"id": item["id"], "passed": passed, "ttft_ms": round(ttft_ms, 1), "tok_s": round(tok_s, 1), "answer": ans[:160]})
        print(f"  [{'PASS' if passed else 'FAIL'}] {item['id']} ({ttft_ms:.0f} ms, {tok_s:.1f} tok/s) -> {ans[:80]}")

    d_pct = round(100.0 * cat_pass["diacritice_doom3"] / max(1, cat_tot["diacritice_doom3"]), 1)
    g_pct = round(100.0 * cat_pass["gramatica_grile"] / max(1, cat_tot["gramatica_grile"]), 1)
    s_pct = round(100.0 * cat_pass["punctuatie_stil"] / max(1, cat_tot["punctuatie_stil"]), 1)
    tot_pct = round(100.0 * sum(cat_pass.values()) / max(1, sum(cat_tot.values())), 1)
    avg_ttft = round(sum(ttfts) / max(1, len(ttfts)), 1)
    avg_tok = round(sum(tok_ss) / max(1, len(tok_ss)), 1)

    # Prag de eliminare conform metodologiei: >= 80% diacritice/DOOM 3 ȘI >= 70% gramatică
    status = "ADMIS" if (d_pct >= 80.0 and g_pct >= 70.0) else "ELIMINAT"
    summary = ModelSummary(model, backend_label, d_pct, g_pct, s_pct, tot_pct, cedillas, avg_ttft, avg_tok, status, failed_ids)
    print(f"  ==> {model} [{backend_label}]: TOTAL={tot_pct}% (DIA={d_pct}%, GRM={g_pct}%, STY={s_pct}%) | TTFT={avg_ttft}ms | {avg_tok} tok/s | {status}")
    return summary, details


def main() -> int:
    dataset = json.loads(DATASET_PATH.read_text(encoding="utf-8"))
    models = list_ollama_models()
    print(f"Modele locale detectate în Ollama ({len(models)}): {models}")

    summaries: list[ModelSummary] = []
    all_details: dict[str, list[dict]] = {}

    for m in models:
        s, det = benchmark_model(m, dataset, backend_label="GPU (RTX PRO 4000)")
        summaries.append(s)
        all_details[f"{m} [GPU]"] = det

    # Test comparativ CPU-only (num_gpu=0) pe cel mai bun model admis (sau cel mai mic <= 9.5 GB)
    admitted = [s for s in summaries if s.status == "ADMIS"]
    best_for_cpu = admitted[0].model if admitted else models[0]
    s_cpu, det_cpu = benchmark_model(best_for_cpu, dataset, backend_label="CPU-only (Ultra 9 285HX)", num_gpu=0)
    summaries.append(s_cpu)
    all_details[f"{best_for_cpu} [CPU]"] = det_cpu

    # Sortăm clasamentul GPU după scorul total, apoi viteză
    gpu_ranked = sorted([s for s in summaries if "GPU" in s.backend], key=lambda x: (-x.total_pct, -x.avg_tok_s))
    now_str = datetime.now().strftime("%Y-%m-%d %H:%M:%S")

    lines = [
        "# Benchmark Limba Română — Modele LLM Locale (DOOM 3, Diacritice, Gramatică & Hardware)",
        "",
        f"- **Data rulării**: `{now_str}`",
        "- **Hardware testat**: `Intel Core Ultra 9 285HX (24 nuclee)` · `NVIDIA RTX PRO 4000 Blackwell` · `Intel AI Boost NPU (prezent, Ollama rulează CUDA GPU / CPU)`",
        f"- **Dataset**: `{len(dataset)}` teste (`6` Diacritice & DOOM 3, `6` Gramatică/GRILE/BLiMP-RO, `4` Punctuație & Stil)",
        "- **Prag de admitere**: `Diacritice & DOOM 3 >= 80%` ȘI `Gramatică >= 70%` (zero sedile `ş`/`ţ`)",
        "",
        "## 1. Clasament comparativ (GPU — RTX PRO 4000 Blackwell)",
        "",
        "| Loc | Model | Diacritice & DOOM 3 | Gramatică & GRILE | Punctuație & Stil | **Scor Total** | TTFT mediu | Viteză | Sedile | Verdict |",
        "|---|---|---|---|---|---|---|---|---|---|",
    ]
    for idx, s in enumerate(gpu_ranked, 1):
        lines.append(
            f"| {idx} | `{s.model}` | {s.diacritice_pct}% | {s.gramatica_pct}% | {s.stil_pct}% | **{s.total_pct}%** | {s.avg_ttft_ms} ms | {s.avg_tok_s} tok/s | {s.cedilla_errors} | **{s.status}** |",
        )

    gpu_ref = next((s for s in gpu_ranked if s.model == best_for_cpu), gpu_ranked[0])
    lines += [
        "",
        f"## 2. Comparație Hardware: GPU vs. CPU (`{best_for_cpu}`)",
        "",
        "| Backend | Scor Total | TTFT mediu | Viteză (tokens/s) | Observații |",
        "|---|---|---|---|---|",
        f"| **GPU (RTX PRO 4000)** | {gpu_ref.total_pct}% | {gpu_ref.avg_ttft_ms} ms | **{gpu_ref.avg_tok_s} tok/s** | Ideal pentru interacțiune în timp real (TTFT mic) |",
        f"| **CPU (Core Ultra 9 285HX)** | {s_cpu.total_pct}% | {s_cpu.avg_ttft_ms} ms | **{s_cpu.avg_tok_s} tok/s** | Fallback stabil, fără VRAM |",
        "| **NPU (Intel AI Boost)** | *N/A în Ollama* | *necesită OpenVINO GenAI* | *neexecutat* | Prezent în sistem (`Status=OK`); pentru rulare pe NPU este necesar runtime `openvino-genai` |",
        "",
        "## 3. Diagnostic erori per model",
        "",
    ]
    for s in gpu_ranked:
        fails = ", ".join(s.failed_ids) if s.failed_ids else "niciuna (100% corect)"
        lines.append(f"- `{s.model}` (**{s.status}**): teste picate = `{fails}`")

    REPORT_MD.write_text("\n".join(lines) + "\n", encoding="utf-8")
    RAW_JSON.parent.mkdir(parents=True, exist_ok=True)
    RAW_JSON.write_text(
        json.dumps({"summaries": [asdict(s) for s in summaries], "details": all_details}, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"\nRaport salvat în: {REPORT_MD}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
