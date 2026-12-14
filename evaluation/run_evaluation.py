import json
import sys
import time
import urllib.request
from pathlib import Path


OLLAMA_URL = "http://localhost:11434/api/generate"
DATASET = json.loads(
    (Path(__file__).parent / "catalog_cases.json").read_text(
        encoding="utf-8"))


def ollama_generate(model, source):
    prompt = (
        "Create a French catalog fiche. Use only French words. "
        "Return valid JSON only with productId, sku, title, description, "
        "category, tags and audience. Preserve productId and sku exactly. "
        "Category must exactly match the source category. "
        "tags must be a JSON list containing 1 to 10 French words or phrases "
        "without English words. "
        "audience must be exactly one of: Particuliers, Professionnels, "
        "Familles, Etudiants, Sportifs, Cuisiniers, Randonneurs, "
        "Jardiniers, Lecteurs, Tous. "
        "title must contain 2 to 120 characters. "
        "description must contain 20 to 1000 characters. "
        "Return no Markdown or explanatory text.\n"
        f"productId={source['productId']}\n"
        f"sku={source['sku']}\n"
        f"name={source['name']}\n"
        f"category={source['category']}\n"
        f"description={source['description']}\n"
    )
    body = json.dumps({
        "model": model,
        "prompt": prompt,
        "stream": False,
        "format": "json",
        "options": {"temperature": 0.2},
    }).encode("utf-8")
    request = urllib.request.Request(
        OLLAMA_URL,
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST")

    started = time.perf_counter()
    with urllib.request.urlopen(request, timeout=60) as response:
        payload = json.loads(response.read().decode("utf-8"))
    latency_ms = (time.perf_counter() - started) * 1000
    return json.loads(payload["response"]), latency_ms


def evaluate_model(model):
    identity_hits = 0
    category_hits = 0
    tag_hits = 0
    hallucinations = 0
    latencies = []
    valid_json = 0

    for source in DATASET:
        try:
            output, latency_ms = ollama_generate(model, source)
            latencies.append(latency_ms)
            valid_json += 1
            identity_hits += int(
                output.get("productId") == source["productId"]
                and output.get("sku") == source["sku"])
            category_hits += int(
                str(output.get("category", "")).lower()
                == source["category"].lower())
            tags = output.get("tags")
            if isinstance(tags, list):
                tag_hits += len(set(tags) & set(source["tags"]))
            if (output.get("productId") != source["productId"]
                    or output.get("sku") != source["sku"]):
                hallucinations += 1
        except Exception as error:
            print(f"{model}: case {source['productId']} failed: {error}",
                  file=sys.stderr)
            latencies.append(0)

    count = len(DATASET)
    return {
        "model": model,
        "valid_json": f"{valid_json}/{count}",
        "identity_accuracy": round(identity_hits / count * 100, 1),
        "category_accuracy": round(category_hits / count * 100, 1),
        "hallucination_rate": round(hallucinations / count * 100, 1),
        "tag_hits": tag_hits,
        "latency_p50_ms": round(
            sorted(latencies)[len(latencies) // 2], 1),
        "latency_avg_ms": round(
            sum(latencies) / len(latencies), 1),
    }


def main():
    models = sys.argv[1:] or ["llama3.2:3b", "qwen2.5:3b"]
    print("Ollama evaluation")
    print("=" * 60)
    for model in models:
        try:
            print(json.dumps(evaluate_model(model),
                             ensure_ascii=False,
                             indent=2))
        except Exception as error:
            print(f"Cannot evaluate {model}: {error}",
                  file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
