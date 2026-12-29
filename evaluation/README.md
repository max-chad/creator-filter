# Evaluating promotion suggestions

The local rules flagged **11 of 32 promotions** and **1 of 32 other posts** in the fresh challenge. A broader Piko phrase list caught 23 promotions and flagged 18 other posts. The trade-off matters for readers who want to see reviews, warnings and independent recommendations.

## Reproduce the comparison

Run from the root of this repository with Python 3.10+ and a JDK 17+ on your path. No downloads or Android SDK are needed.

```sh
python evaluation/evaluate.py --speech evaluation/paired.tsv
```

For the optional phrase baselines, supply a local, trusted [Piko checkout at d562d2d6](https://github.com/crimera/piko/tree/d562d2d6c8676f3f72ebbea2417ae876451f3173). The command compiles the three named matcher sources in a temporary directory.

```sh
python evaluation/evaluate.py --piko ../piko --speech evaluation/paired.tsv
```

The two lists in [evaluate.py](evaluate.py) are hypothetical user settings, not Piko defaults. [PikoPredictions.java](PikoPredictions.java) invokes Piko’s actual `PostFilterRule.normalize` and `PhraseMatcher.of` with content-only phrases. The comparison excludes usernames, metadata, native ad labels and UI behavior. No Piko sources or compiled classes are bundled.

## Text data

[posts.tsv](posts.tsv) contains 192 original synthetic messages, evenly divided between English and Russian. Within each split, 16 pairs per language contrast a sales pitch with a similar message to keep. Each pair stays in one split. No real user posts were collected. A pair counts as correct only when both decisions are right.

| Label | Example intent | Should suggest review? |
|---|---|---|
| paid | Describes compensation, affiliate earnings or explicit sponsorship | Yes |
| promo | Invites a purchase, referral or commercial offer | Yes |
| ordinary | Review, news, warning or other ordinary discussion | No |
| self | Creator announces their own project | No |
| unknown | Too little evidence for a confident suggestion | No |

These are reading preferences, never proof of payment. The core’s `DISCLOSURE`, `AFFILIATE` and `OFFER` count as suggestions. `SELF_PROMOTION` and `KEEP` count as no suggestion.

The detector developer received the 64 `dev` examples and aggregate counts from the first `test` run. The separate 64-case `final` split was sealed before scoring the revised rules. Both challenges were authored by the same evaluation agent. They are intentionally difficult and equally balanced between positives and negatives. They cannot establish accuracy or ad prevalence in a live timeline. All three splits are now public, so future tuning needs new unseen data.

## Results on 29 December 2026

| Split | Method | TP | FP | FN | TN | Precision | Recall | Correct pairs |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| final | Creator Filter | 11 | 1 | 21 | 31 | 91.7% | 34.4% | 10/32 |
| final | Piko strict | 7 | 4 | 25 | 28 | 63.6% | 21.9% | 3/32 |
| final | Piko broad | 23 | 18 | 9 | 14 | 56.1% | 71.9% | 5/32 |
| test | Creator Filter | 12 | 4 | 20 | 28 | 75.0% | 37.5% | 8/32 |
| test | Piko strict | 7 | 4 | 25 | 28 | 63.6% | 21.9% | 3/32 |
| test | Piko broad | 23 | 15 | 9 | 17 | 60.5% | 71.9% | 8/32 |

TP and FP count correct and mistaken suggestions. FN and TN count missed promotions and correctly retained posts. On `final`, the core detected 4 of 16 English promotions with no false positives, and 7 of 16 Russian promotions with one false positive. That is too little evidence for automatic hiding. The script prints separate counts for each language and the exact core source hash.

The initial, pre-tuning core found 10 promotions with 4 false positives on `test`. The table uses the revised version, SHA-256 `69226e96d081ec13cebf9d11f7ce6e1bdfb7733c616a13f993724c318707398a`.

## Speech check

[paired.tsv](paired.tsv) has 24 original short scripts paired with their local transcriptions. Windows SAPI voices Zira and Irina generated the English and Russian audio. TinyASR [ded454f](https://github.com/dkaraush/tinyasr/commit/ded454f) transcribed it with the English, Russian and Ukrainian pack, language specified, beam width 4. Each language has six positive and six negative examples. The runner compares the reference text and the transcript as whole messages. This isolates transcription errors from segmentation errors. It does not evaluate speaker overlap, noisy real videos or skip boundaries.
