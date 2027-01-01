# Evaluating promotion suggestions

The local rules flagged **11 of 32 promotions** and **1 of 32 other posts** in the fresh challenge. A broader Piko phrase list caught 23 promotions and flagged 18 other posts. The trade-off matters for readers who want to see reviews, warnings and independent recommendations.

For a separate stress test, see [Creator Pairs](creator_pairs/). It contains 384 original English and Russian texts in 192 matched pairs. Run `python evaluation/evaluate_pairs.py` from the repository root. This set is independent of the historical splits below.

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

[paired.tsv](paired.tsv) has 24 original short scripts paired with their local transcriptions. Windows SAPI voices Zira and Irina generated the English and Russian audio. TinyASR [ded454f](https://github.com/dkaraush/tinyasr/commit/ded454fb883c967cbb970a866170ada4b7f85fc9) transcribed it with the English, Russian and Ukrainian pack, language specified, beam width 4. Each language has six positive and six negative examples. The runner compares the reference text and the transcript as whole messages. This isolates transcription errors from segmentation errors. It does not evaluate speaker overlap, noisy real videos or skip boundaries.

The rules flagged 9 of 12 promotions in the scripts and 10 of 12 in the transcripts. Neither run flagged any of the 12 controls. A one-item difference on synthetic speech does not establish that transcription improves detection.

## Optional CPU model comparison

Adding RuBERT suggestions found six more promotions on `final` and raised false alarms from one to three. The six additional hits were all English. Both combinations kept the same Russian totals as the rules alone. This is a desktop experiment. The Java library remains dependency-free and ships no model.

Each cell below shows **true positives / false positives**. Each text split has 32 positives and 32 negatives. The two speech columns score the same 12 positives and 12 controls.

| Method | test | final | Script | TinyASR |
|---|---:|---:|---:|---:|
| Creator Filter | 12 / 4 | 11 / 1 | 9 / 0 | 10 / 0 |
| Adrash | 6 / 5 | 6 / 3 | 3 / 0 | 3 / 0 |
| Core + Adrash | 16 / 7 | 14 / 1 | 11 / 0 | 11 / 0 |
| RuBERT + trained classifier | 27 / 8 | 26 / 9 | 10 / 3 | 10 / 3 |
| Core + RuBERT + trained classifier | 19 / 5 | 17 / 3 | 11 / 0 | 11 / 0 |

The model choices, thresholds and fitting procedure were fixed before scoring models on `final`. The rules-only results on both splits were already known when model evaluation finished. Comparisons are exploratory. Keep these as review suggestions.

- [Adrash](https://huggingface.co/floxoris/adrash-v0/tree/1e65949281d9db2e1e20511fbf33ccc20728446f) targets spam. We used its existing `ad_spam` softmax score without retraining.
- [RuBERT-tiny](https://huggingface.co/cointegrated/rubert-tiny/tree/5441c5ea8026d4f6d7505ec004845409f1259fb1) is a frozen encoder. Only the standardization and logistic regression (`C=0.1`, maximum 500 iterations) were fitted, using the 312-dimensional final-layer first-token vectors from the 64 `dev` examples. No speech or test labels were used to fit either model.
- Both tokenizers truncate at 160 tokens. The model-only cutoff is 0.50. Combined runs call the Java `detect` overload at 0.85, adding suggestions after exclusions without overriding the rules. Neither score is calibrated for the prevalence of promotions in feeds.

### Reproduce the optional run

Use a separate, activated CPython environment. These pins target Python 3.11–3.14 on 64-bit Windows (x86-64). The recorded run used Python 3.14.7, CPU only, one inference thread and batches of two. From the repository root, install the pinned packages and fetch the ten public files into a clean directory outside the checkout. The [PyTorch CPU index](https://download.pytorch.org/whl/cpu/torch/) labels the Windows builds `2.9.1+cpu`, which satisfies the `2.9.1` requirement.

```sh
python -m pip install --index-url https://download.pytorch.org/whl/cpu torch==2.9.1
python -m pip install -r evaluation/requirements-models.txt
hf download floxoris/adrash-v0 config.json model.safetensors tokenizer.json tokenizer_config.json --revision 1e65949281d9db2e1e20511fbf33ccc20728446f --local-dir ../models/floxoris/adrash-v0
hf download cointegrated/rubert-tiny config.json model.safetensors tokenizer.json tokenizer_config.json special_tokens_map.json vocab.txt --revision 5441c5ea8026d4f6d7505ec004845409f1259fb1 --local-dir ../models/cointegrated/rubert-tiny
```

Run the evaluation offline. [models.py](models.py) verifies the [SHA-256 manifest](model-files.sha256) before loading local safetensors. No model code is downloaded or run from the hub.

```sh
python evaluation/evaluate.py --models ../models --speech evaluation/paired.tsv
```
