"""Reproduce the two-language challenge without fetching any files."""
import argparse
import csv
import hashlib
import subprocess
from collections import Counter
from pathlib import Path
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
STRICT = [
    "#ad", "#sponsored", "sponsored by", "sponsoring", "paid partnership", "i earn a commission",
    "affiliate link", "my referral link", "use my code", "use my coupon",
    "#реклама", "реклама.", "спонсор ролика", "спонсорство", "платное партнёрство",
    "партнёрская ссылка", "мой промокод", "моему промокоду", "моей реферальной ссылке",
]
BROAD = STRICT + [
    "sponsor", "affiliate", "commission", "discount code", "promo code", "my code",
    "use code", "my link", "referral", "free trial", "invite code", "% off",
    "спонсор", "реклам", "промокод", "моей ссылке", "моим кодом", "реферальн",
    "скидк", "партнёр", "партнер", "купон", "вознагражден",
]
FLAGGED = {"DISCLOSURE", "AFFILIATE", "OFFER", "MODEL"}


def fixtures(speech=None):
    with (HERE / "posts.tsv").open(encoding="utf-8", newline="") as source:
        rows = list(csv.DictReader(source, delimiter="\t"))
    assert len(rows) == len({row["id"] for row in rows}) == len({row["text"] for row in rows}) == 192
    pairs = {}
    for row in rows:
        assert row["split"] in ("dev", "test", "final") and row["lang"] in ("en", "ru")
        assert row["label"] in ("paid", "promo", "self", "unknown", "ordinary")
        assert row["text"] and not any(ch in row["text"] for ch in "\r\n\t")
        row["positive"] = row["label"] in ("paid", "promo")
        pairs.setdefault(row["pair"], []).append(row)
    for a, b in pairs.values():
        assert a["split"] == b["split"] and a["lang"] == b["lang"] and a["positive"] != b["positive"]
    counts = Counter((r["split"], r["lang"], r["positive"]) for r in rows)
    if counts != {(s, lang, positive): 16 for s in ("dev", "test", "final")
                  for lang in ("en", "ru") for positive in (True, False)}:
        raise ValueError("Expected 16 positive and 16 negative posts per language in each split")
    if speech:
        with speech.open(encoding="utf-8-sig", newline="") as source:
            for clip in csv.DictReader(source, delimiter="\t"):
                assert clip["lang"] in ("en", "ru")
                assert clip["label"] in ("paid", "promo", "self", "unknown", "ordinary")
                for split in ("script", "asr"):
                    text = clip[split]
                    assert not any(ch in text for ch in "\r\n\t")
                    rows.append(dict(split=split, lang=clip["lang"], text=text,
                                     positive=clip["label"] in ("paid", "promo")))
    return rows


def jvm(rows, classes, name, *args, probabilities=None):
    texts = "".join(("" if probabilities is None else str(probabilities[i]) + "\t") + row["text"] + "\n"
                    for i, row in enumerate(rows))
    command = ["java", "-Xmx64m", "-XX:ActiveProcessorCount=1", "-cp", classes, name, *args]
    output = subprocess.run(command, input=texts, encoding="utf-8",
                            stdout=subprocess.PIPE, check=True).stdout.splitlines()
    assert len(output) == len(rows)
    return output


def compile_java(classes, *files):
    subprocess.run(["javac", "-J-Xmx96m", "-J-XX:ActiveProcessorCount=1", "-proc:none",
                    "-encoding", "UTF-8", "-d", classes, *files], check=True)


def report(rows, scores, split):
    print(split)
    print("method             lang TP FP FN TN    P      R    pairs")
    for name, result in scores.items():
        for lang in ("en", "ru", "all"):
            tp = fp = fn = tn = 0
            good = {}
            for row, hit in zip(rows, result, strict=True):
                if row["split"] != split or lang not in ("all", row["lang"]):
                    continue
                y, hit = row["positive"], bool(hit)
                tp += y and hit
                fp += not y and hit
                fn += y and not hit
                tn += not y and not hit
                if "pair" in row:
                    good[row["pair"]] = good.get(row["pair"], True) and y == hit
            p = f"{tp/(tp+fp):.3f}" if tp+fp else "  n/a"
            r = f"{tp/(tp+fn):.3f}" if tp+fn else "  n/a"
            pairs = f"{sum(good.values())}/{len(good)}" if good else "-"
            print(f"{name:<18} {lang:4} {tp:2} {fp:2} {fn:2} {tn:2}  {p}  {r}  {pairs}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--piko", type=Path, help="Local Piko checkout for the phrase baselines")
    parser.add_argument("--speech", type=Path, help="Optional paired transcript TSV")
    parser.add_argument("--models", type=Path, help="Local directory with pinned Adrash and RuBERT-tiny")
    args = parser.parse_args()
    rows = fixtures(args.speech)
    scores = {}
    core = ROOT / "src/main/java/creatorfilter/CreatorFilter.java"
    print("Core SHA-256:", hashlib.sha256(core.read_bytes()).hexdigest())
    with TemporaryDirectory() as classes:
        compile_java(classes, core, HERE / "CorePredictions.java")
        reasons = jvm(rows, classes, "CorePredictions")
        scores["CreatorFilter"] = [r in FLAGGED for r in reasons]
        if args.piko:
            path = args.piko / "extensions/newx/src/main/java/app/morphe/extension/newx/postfilter"
            compile_java(classes, HERE / "PikoPredictions.java", path / "AhoMatcher.java",
                         path / "PhraseMatcher.java", path / "PostFilterRule.java")
            for name, words in (("Piko strict", STRICT), ("Piko broad", BROAD)):
                hits = jvm(rows, classes, "app.morphe.extension.newx.postfilter.PikoPredictions", *words)
                scores[name] = [h == "Y" for h in hits]
        if args.models:
            from models import score
            for name, probabilities in score(rows, args.models).items():
                scores[name] = probabilities >= 0.5
                reasons = jvm(rows, classes, "CorePredictions", probabilities=probabilities)
                scores["Core+" + name] = [r in FLAGGED for r in reasons]
    report(rows, scores, "test")
    report(rows, scores, "final")
    if args.speech:
        report(rows, scores, "script")
        report(rows, scores, "asr")


if __name__ == "__main__":
    main()
