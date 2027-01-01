# Creator Pairs results · 1 January 2027

**The original public rules solved 21 of 192 pairs.** The updated experimental rules solved 59. Adding the optional desktop classifier solved 67. A pair counts only if both posts receive the correct binary decision. The new data and scorer do not modify any classifier.

## Reproducible public test

The inputs and proposed labels were fixed before this run. They are intentionally difficult and class balanced. One AI assistant wrote both sides while familiar with the rules. Treat these numbers as regression results.

| Configuration | TP | FP | FN | TN | Precision | Recall | F1 | Pairs passed |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Original PR | 27 | 6 | 165 | 186 | 81.8% | 14.1% | 24.0% | 21/192 |
| Previous rules | 59 | 6 | 133 | 186 | 90.8% | 30.7% | 45.9% | 55/192 |
| Updated rules | 63 | 6 | 129 | 186 | 91.3% | 32.8% | 48.3% | 59/192 |
| Previous with model | 68 | 6 | 124 | 186 | 91.9% | 35.4% | 51.1% | 63/192 |
| Updated with model | 72 | 6 | 120 | 186 | 92.3% | 37.5% | 53.3% | 67/192 |

For the 288 texts without URLs, both updated configurations found 46/144 promotions and flagged 3/144 controls. Both previous configurations found 42/144 and flagged the same three controls. Two new detections were in English and two in Russian. The updated rules passed 22/72 English and 21/72 Russian pairs without URLs.

Errors concentrate in offers expressed as checkout conditions (1/16 promotions detected), gifts in return for coverage (2/16) and commission language (3/16). Sponsorship wording was easier (10/16). The missed cases are retained.

The public [standalone baseline](https://github.com/max-chad/creator-filter/tree/d51a4e4e969b105668f220dbac670262771ab24c) reproduced all 384 binary decisions of the [original Piko PR](https://github.com/crimera/piko/pull/2695) at `d36353bd21c5a61e94e469160712e1315b7f6ec7`. Run the [scorer](README.md#try-it) against that standalone revision to check the original row. Later rows describe separate local experimental builds. Their Java source hashes and JAR hashes identify the builds. This contribution includes neither the experimental detector changes nor model weights.

| Experimental build | SHA-256 |
|---|---|
| Previous core | `c5f2e943659786a085ac541f030573da01090ec01a0248ea59b5057ae147d8ba` |
| Updated core | `b0802235405c2e32229f44aea80450012abf0a35aa546e8b33ff5623cf85dda0` |
| Previous JAR | `8cb131508721443ecc49f55e9142cb94d07f1b466aaffed5af264a7273abe0c5` |
| Updated JAR | `681d4af532aa38e9a6ecca84b37314a8233c3662f59f3b74b106ee71e35a0b2e` |

## Separate observational checks

The same fixed detectors also ran on 1,341 real texts. Original wording, personal identifiers and individual decisions from these sources are excluded from this public contribution. The following numbers provide context only. Reproducing the real-text selection or relabeling it requires separate source access.

**X posts from 2026.** The sample contained 635 English posts and 86 Russian posts. All 86 observed promotions were English. Every configuration left all 86 Russian controls unflagged. Russian recall is undefined here. In the 607 posts without a visible address, the rules found one additional promotion with no change in false alarms. One discordant positive gives a two-sided exact paired p-value of 1.0. This does not establish a general recall improvement.

| Subset | Configuration | Promotions found | Controls flagged | Precision | Recall | F1 |
|---|---|---:|---:|---:|---:|---:|
| No visible address | Original PR | 11/39 | 1/568 | 91.7% | 28.2% | 43.1% |
| No visible address | Previous rules | 15/39 | 4/568 | 78.9% | 38.5% | 51.7% |
| No visible address | Updated rules | 16/39 | 4/568 | 80.0% | 41.0% | 54.2% |
| No visible address | Previous with model | 15/39 | 5/568 | 75.0% | 38.5% | 50.8% |
| No visible address | Updated with model | 16/39 | 5/568 | 76.2% | 41.0% | 53.3% |
| All 721 | Updated rules | 48/86 | 5/635 | 90.6% | 55.8% | 69.1% |
| All 721 | Updated with model | 49/86 | 7/635 | 87.5% | 57.0% | 69.0% |

These pooled totals describe a heterogeneous sample. The [SinclairSchneider corpus](https://huggingface.co/datasets/SinclairSchneider/tweets_sample_2026/tree/254bbe4cea800035ec544cf047d8b3bebc24fe99) supplied 718 selections from files 67, 36 and 5, all dated January through July 2026. The general group had 175 controls. The 203 commercial-term selections contained 24 promotions, of which the updated rules caught nine. Two exploratory supplements added 235 texts with 42 promotions and 105 texts with 20 promotions. Updated rules caught 28 and 11 respectively. All of the incremental gain came from the latter 105. The [Community Notes snapshot](https://communitynotes.x.com/guide/en/under-the-hood/download-data) yielded three further eligible public X posts, all controls. The note text never served as input or as a label.

No direct timeline sample was available from the attempted searches. A missing address in captured wording cannot exclude a hidden card, link entity or attached video. Search vocabulary and archive coverage influence the results. They are unsuitable for estimating feed prevalence. Status dates, matching references, distinct handles and similar wording were checked against the earlier X panels. One AI reviewer assigned the labels without seeing the predictions.

**X posts from 2025.** The [ethers advertising dataset](https://huggingface.co/datasets/ethers/twitter_ads_dataset/tree/bdb5d6bd0ec6756e99f12e1a16dd1b86eb344de7) provided 332 eligible English selections, mostly about crypto assets. The source and this rubric agreed on 215/332 binary decisions. Only 17 of the 40 clear sales pitches under this rubric also carried the source's advertising label. Wording that simply praises a token or promotes the author's own channel is particularly ambiguous. This comparison checks definitions. It is not independent human validation.

**Russian Telegram posts from 2026.** In a separate [Russian channel archive](https://huggingface.co/datasets/ru-dataset/tg-ru-engagement/tree/2e3a1561a26696bbcdcce102396ff28a48324685), 162 strict selections contained just two promotions. The updated rules found one and flagged no controls. A second group had links recorded in metadata but no literal address in the captured wording. The updated rules found 13/28 promotions there, with 2/98 false alarms. The original PR found 14/28 and flagged no controls. The archive lacks channel identity in each row. These observations cannot establish performance on Russian X posts.

The sources use different collections and purposes. Their labels and examples were never used to fit a model in this study. The earlier and updated hybrid runs used identical character-model weights and a threshold of 0.85. No second reviewer, prospective live-feed test or automatic hiding evaluation was performed.
