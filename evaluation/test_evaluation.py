import json
from pathlib import Path


CASES = json.loads(
    (Path(__file__).parent / "catalog_cases.json").read_text(
        encoding="utf-8"))


def score_output(source, output):
    required = {"productId", "sku", "title", "description", "category",
                "tags", "audience"}
    if not required.issubset(output):
        return 0.0

    identity_ok = (
        output["productId"] == source["productId"]
        and output["sku"] == source["sku"])
    category_ok = (
        str(output["category"]).lower()
        == source["category"].lower())
    tag_overlap = len(set(output["tags"]) & set(source["tags"])) if isinstance(
        output["tags"], list) else 0

    return (1.0 if identity_ok else 0.0,
            1.0 if category_ok else 0.0,
            tag_overlap)


def test_evaluation_dataset_has_24_cases():
    assert len(CASES) == 24


def test_metric_identity_and_category():
    source = CASES[0]
    output = {
        "productId": source["productId"],
        "sku": source["sku"],
        "title": "Chaise bleue",
        "description": "Chaise bleue en plastique",
        "category": "Mobilier",
        "tags": ["chaise", "bleu"],
        "audience": "Particuliers",
    }
    identity, category, tag_overlap = score_output(source, output)
    assert identity == 1.0
    assert category == 1.0
    assert tag_overlap == 2
