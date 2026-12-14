# Runtime Validation Report

## Summary

| Step | Status | Details |
|---|---|---|
| Docker | PASS | Docker Engine 29.1.5 available |
| Node.js | PASS | Node.js v26.13.0 available |
| Ollama chat | PASS | llama3.2:3b and qwen2.5:3b downloaded and reachable |
| Ollama embedding | PASS | nomic-embed-text produced 768 values |
| Python evaluation | PASS | 2 tests passed |
| Java enrichment tests | PASS | 9 tests passed |
| Human review runtime | PASS | PENDING was hidden with HTTP 404, APPROVED published HTTP 200 |
| Micrometer runtime | PASS | Prometheus counters and timer exposed |
| Browser E2E | SKIPPED | REST-only API service, no HTML UI |

## Ollama evaluation

| Model | Valid JSON | Identity Accuracy | Category Accuracy | Hallucination Rate | P50 Latency |
|---|---:|---:|---:|---:|---:|
| llama3.2:3b | 24/24 | 100.0% | 100.0% | 0.0% | 2693.2 ms |
| qwen2.5:3b | 23/24 | 95.8% | 95.8% | 0.0% | 2784.6 ms |

One qwen2.5:3b request timed out. `tag_hits=0` is reported only because exact
source-tag overlap was measured, while the models reformulated several tags.

## Runtime evidence

The application started with `/actuator/health` returning `UP`.

Human review flow:

```text
PENDING
GET enrichment -> HTTP 404
PUT review status APPROVED
GET enrichment -> HTTP 200
```

Micrometer evidence:

```text
catalog_enrichment_success_total = 2
catalog_enrichment_rejected_total = 8
catalog_enrichment_duration_seconds_count = 10
```
