# Creator Pairs

Can a detector distinguish an offer from someone asking for the same discount? This bilingual evaluation set contains **384 original, synthetic short posts** in 192 contrast pairs. Each pair has one promotional text and one control about a similar subject. They share a language and link status. Cases include sponsorship paid in goods, affiliate rewards, quoted sales pitches, reader complaints and creator announcements.

| Language | Pairs without URLs | Pairs with URLs | Promotions | Controls |
|---|---:|---:|---:|---:|
| English | 72 | 24 | 96 | 96 |
| Russian | 72 | 24 | 96 | 96 |
| **Total** | **144** | **48** | **192** | **192** |

These examples were written for this test by one AI coding assistant familiar with Creator Filter. The examples have no independent human review. They do not measure promotion frequency, sponsorship payments or error rates on a live social feed. No real post, status identifier, handle or account history is included. Web links use reserved example addresses. The wider [2026 evaluation](RESULTS.md) reports real and synthetic results separately.

## Try it

From the repository root with Python 3.10+ and JDK 17+ on the path, run the current Java core with no downloads.

```sh
python evaluation/evaluate_pairs.py
python -m unittest discover -s evaluation -p test_pairs.py
```

With a different detector, read [inputs.tsv](inputs.tsv) and return a UTF-8 TSV with the two columns below. The example shows the format, using made-up decisions. Supply every ID exactly once, in any order. Run the scorer with Python alone.

```text
id	decision
cp001	0
cp002	1
```

```sh
python evaluation/evaluate_pairs.py predictions.tsv
```

Use 1 for a suggestion and 0 for no suggestion. The scorer also accepts the Java reasons `DISCLOSURE`, `AFFILIATE`, `OFFER` and `MODEL` for 1, and `KEEP` or `SELF_PROMOTION` for 0. Keep identifiers, answer keys and group names out of your model's features. Preserve punctuation, Unicode spacing, zero-width characters and the original spelling. Each row is a whole post.

## Review independently

Start with a copy of [inputs.tsv](inputs.tsv) before seeing predictions or the answer key. Read the post as the author's own wording. Mark explicit compensation first, then referral incentives, then other sales language. Distinguish a paid mention of somebody else's product from the creator selling their own work. Do not infer sponsorship from enthusiasm alone.

| Code | Decision | Meaning |
|---|---|---|
| D | Suggest | Explicit ad disclosure, paid partnership or goods exchanged for coverage |
| A | Suggest | A referral invitation, affiliate link or commission for directing a buyer |
| P | Suggest | Direct sales pitch or a redeemable commercial benefit |
| S | Keep | Personal creative project, creator's own service or direct fan support without an outside pitch |
| O | Keep | Ordinary discussion, request, denial, quotation, failed redemption, warning, joke or report |
| U | Keep | Insufficient evidence to recommend an action |

Append a column named `label` to the input copy, leaving `id`, `lang` and `text` unchanged. Alternatively supply just `id` and `label`. Use a TSV reader with standard double-quote handling. Save as UTF-8. Score once labeling is complete.

```sh
python evaluation/evaluate_pairs.py review.tsv
```

The scorer treats the proposed [labels.tsv](labels.tsv) as the reference. For independent annotations, `binary_kappa` measures agreement on the two decisions after allowing for chance. It cannot measure agreement between the six subtypes. No second reviewer score is claimed. To suggest a correction, include the synthetic ID, the proposed label and a short reason. Keep real post text, personal details and private links out of contributions.

## Design and interpretation

Every topic has eight pairs per language, including six pairs without a URL. The topics are sponsorship, gifts, referrals, commissions, coupons, sales, trials, checkout benefits, creator promotion, quotation, ambiguous vocabulary and formatting. The two sides can differ in more than one word. An English pair and a Russian pair with the same number can describe different situations.

- `inputs.tsv` contains an opaque ID, language (`en` or `ru`) and text in shuffled order.
- `labels.tsv` maps each ID to a pair, topic, URL flag and proposed label. Join by ID. The URL flag concerns literal visible addresses. References to a profile, direct message or a link in a bio can appear without a URL.
- Use the whole set for evaluation. Keep both sides of a pair together if making internal splits. Anyone who tunes on published examples should treat subsequent scores here as regression results and use a new blind sample for generalization claims.

Precision is TP / (TP + FP), recall is TP / (TP + FN), F1 is 2TP / (2TP + FP + FN) and the false-positive rate is FP / (FP + TN). The scorer prints `n/a` for an empty denominator. A pair passes only if both decisions are correct. A detector that flags every post or keeps every post gets 50% of individual posts right and passes zero pairs.

The original examples and scoring code are provided under the repository's [MIT license](../../LICENSE). No rights to third-party source posts are included.
