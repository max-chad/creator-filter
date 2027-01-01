"""Score bilingual contrast pairs with the local core, an external detector or a second reviewer."""

import argparse
import csv
import hashlib
import re
import sys
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory

DATA = Path(__file__).parent / "creator_pairs"
POSITIVE = {"D", "A", "P"}
LABELS = POSITIVE | {"O", "S", "U"}
HITS = {"1", "DISCLOSURE", "AFFILIATE", "OFFER", "MODEL"}
DECISIONS = HITS | {"0", "KEEP", "SELF_PROMOTION"}


def table(path, columns):
    with path.open(encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f, delimiter="\t", strict=True)
        if reader.fieldnames != columns:
            raise ValueError(f"{path.name} requires columns {columns}")
        rows = {}
        for r in reader:
            if None in r or any(not v or v != v.strip() or re.search(r"[\n\r\t]", v) for v in r.values()):
                raise ValueError(f"Malformed row in {path.name} at line {reader.line_num}")
            if r["id"] in rows:
                raise ValueError(f"Repeated id at line {reader.line_num}")
            rows[r["id"]] = r
    return rows


def load(folder=DATA):
    inputs = table(folder / "inputs.tsv", ["id", "lang", "text"])
    keys = table(folder / "labels.tsv", ["id", "pair", "topic", "linked", "label"])
    if inputs.keys() != keys.keys() or len(inputs) != 384:
        raise ValueError("Expected 384 matching IDs")
    pairs = defaultdict(list)
    unique = set()
    for rid, row in inputs.items():
        row.update(keys[rid])
        t = row["text"]
        cleaned = "".join(c for c in unicodedata.normalize("NFKC", t) if unicodedata.category(c) != "Cf")
        unique.add(" ".join(cleaned.casefold().split()))
        if row["label"] not in LABELS or row["lang"] not in ("en", "ru"):
            raise ValueError(f"Invalid language or label for {rid}")
        if row["linked"] != ("1" if "https://" in t else "0"):
            raise ValueError(f"Invalid link flag for {rid}")
        row["positive"] = row["label"] in POSITIVE
        pairs[row["pair"]].append(row)
    if len(unique) != len(inputs) or len(pairs) != 192:
        raise ValueError("Repeated input or wrong pair count")
    for group in pairs.values():
        if len(group) != 2 or group[0]["positive"] == group[1]["positive"]:
            raise ValueError("Each pair needs one positive and one control")
        if any(group[0][k] != group[1][k] for k in ("lang", "topic", "linked")):
            raise ValueError("Both examples must match in language, topic and link status")
    groups = Counter((r["topic"], r["lang"], r["linked"]) for r in inputs.values())
    topics = {r["topic"] for r in inputs.values()}
    if len(topics) != 12 or any(
        groups[topic, lang, "0"] != 12 or groups[topic, lang, "1"] != 4
        for topic in topics
        for lang in ("en", "ru")
    ):
        raise ValueError("Unexpected group size")
    return list(inputs.values())


def read_decisions(path, rows):
    with path.open(encoding="utf-8-sig", newline="") as f:
        columns = next(csv.reader(f, delimiter="\t"), [])
    annotated = columns == ["id", "lang", "text", "label"]
    review = annotated or columns == ["id", "label"]
    field = "label" if review else "decision"
    values = table(path, columns if annotated else ["id", field])
    if set(values) != {r["id"] for r in rows}:
        raise ValueError("Provide exactly one decision for every input ID")
    if annotated and any(values[r["id"]][k] != r[k] for r in rows for k in ("text", "lang")):
        raise ValueError("Reviewer text or language differs from the original input")
    valid, hits = (LABELS, POSITIVE) if review else (DECISIONS, HITS)
    if any(v[field] not in valid for v in values.values()):
        raise ValueError(f"Invalid {field}")
    return {i: v[field] in hits for i, v in values.items()}


def counts(rows, predictions):
    totals = Counter()
    pairs = set()
    errors = set()
    for r in rows:
        gold, hit = r["positive"], predictions[r["id"]]
        totals[gold, hit] += 1
        pairs.add(r["pair"])
        if gold != hit:
            errors.add(r["pair"])
    return (
        totals[True, True],
        totals[False, True],
        totals[True, False],
        totals[False, False],
        len(pairs - errors),
    )


def kappa(tp, fp, fn, tn):
    denominator = (tp + fp) * (fp + tn) + (tn + fn) * (tp + fn)
    return 2 * (tp * tn - fp * fn) / denominator if denominator else None


def report(rows, predictions):
    print("group\tlang\ttp\tfp\tfn\ttn\tprecision\trecall\tf1\tfpr\tpairs\tbinary_kappa")
    for group, field, target in [
        ("all", None, None),
        ("no_link", "linked", "0"),
        ("linked", "linked", "1"),
    ] + [(topic, "topic", topic) for topic in sorted({r["topic"] for r in rows})]:
        for lang in ("all", "en", "ru"):
            block = [r for r in rows if (not field or r[field] == target) and lang in ("all", r["lang"])]
            tp, fp, fn, tn, passed = counts(block, predictions)
            rates = [(tp, tp + fp), (tp, tp + fn), (2 * tp, 2 * tp + fp + fn), (fp, fp + tn)]
            agreement = kappa(tp, fp, fn, tn)
            print(
                group,
                lang,
                tp,
                fp,
                fn,
                tn,
                *(f"{n / d:.6f}" if d else "n/a" for n, d in rates),
                f"{passed}/{len(block) // 2}",
                f"{agreement:.6f}" if agreement is not None else "n/a",
                sep="\t",
            )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", nargs="?", type=Path, help="TSV with id and decision, or id and label")
    args = parser.parse_args()
    rows = load()
    if args.file:
        predictions = read_decisions(args.file, rows)
    else:
        import evaluate

        source = evaluate.ROOT / "src/main/java/creatorfilter/CreatorFilter.java"
        with TemporaryDirectory() as classes:
            evaluate.compile_java(classes, source, evaluate.HERE / "CorePredictions.java")
            reasons = evaluate.jvm(rows, classes, "CorePredictions")
        if any(v not in DECISIONS for v in reasons):
            raise ValueError("Unrecognized detector reason")
        predictions = {r["id"]: v in HITS for r, v in zip(rows, reasons, strict=True)}
        print("Core SHA-256", hashlib.sha256(source.read_bytes()).hexdigest(), file=sys.stderr)
    report(rows, predictions)


if __name__ == "__main__":
    main()
