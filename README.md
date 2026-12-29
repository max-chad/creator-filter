# Creator Filter

Flag promotional language in English and Russian posts and timed captions. The Java core runs locally, returns a reason, and leaves the decision to the reader. It has no network access, model downloads, or third-party dependencies.

| Example | Result |
|---|---|
| Thanks to Atlas for sponsoring this episode. | `DISCLOSURE` |
| This is my affiliate link. | `AFFILIATE` |
| Закажите со скидкой 20%. | `OFFER` |
| I just released my app. | `SELF_PROMOTION` |
| Осторожно! Мошенники пишут «по моей ссылке скидка». | `KEEP` |

## Try it

Copy [CreatorFilter.java](src/main/java/creatorfilter/CreatorFilter.java) and retain the [MIT notice](LICENSE). Pass just the author's text. Keep quoted posts and platform-supplied paid partnership labels separate.

```java
import creatorfilter.CreatorFilter;
import java.util.Arrays;

CreatorFilter.Reason reason = CreatorFilter.detect("Use code ATLAS for a discount.");
// OFFER

CreatorFilter.segments(Arrays.asList(
    new CreatorFilter.Cue(0, 1400, "Today's route is a coastal hike."),
    new CreatorFilter.Cue(1400, 3800, "This video is sponsored by Atlas.")
));  // One DISCLOSURE suggestion, from 1400 to 3800 ms.
```

Each cue should contain a complete phrase. Times must be nonnegative with `startMs < endMs`. Overlapping or unordered cues throw `IllegalArgumentException`. Only touching matches with identical reasons merge. A phrase split across cues can be missed.

## Reading the result

- `DISCLOSURE` matches explicit wording. A platform label is a separate signal. Neither the rules nor a model can establish that a payment occurred.
- `AFFILIATE` and `OFFER` suggest sales language. `SELF_PROMOTION` keeps creator launches separate. Prefer a review prompt over automatic hiding or skipping.
- `KEEP` means no suggestion. It includes missing text, messages longer than 4,096 UTF-16 code units, and recognized warnings or denials. Quotes, sarcasm, and transcription errors can still cause mistakes.
- `detect(text, score, threshold)` accepts a caller's score in [0, 1] and threshold in (0, 1]. A score at or above the threshold can return `MODEL` after the rules and exclusions. Invalid values leave the rule result unchanged. No model is embedded.

## Optional modules

The Java core runs without these modules.

- [Android speech](speech/) transcribes a recording selected by the user and marks phrases for review. The host app supplies the native TinyASR library and imports two model files separately.
- [SponsorBlock](sponsorblock/) prepares a lookup and parses community suggestions for a selected YouTube link. The host app decides whether to send the request. YouTube timestamps do not transfer to another upload.
- [Evaluation](evaluation/) compares the rules with keyword lists and includes an optional CPU model comparison. It runs separately from the app.

## Run the core checks

From the repository root with JDK 17, use the same commands in Windows PowerShell or a Linux shell. These compile for Java 8 and use only synthetic examples.

```sh
javac --release 8 -encoding UTF-8 -d build/tests src/main/java/creatorfilter/CreatorFilter.java src/test/java/creatorfilter/CreatorFilterTest.java
java -cp build/tests creatorfilter.CreatorFilterTest
```

For a separate [English and Russian evaluation](evaluation/), run `python evaluation/evaluate.py` with Python 3.10+ and JDK 17. It reads synthetic examples from this checkout and prints counts for each language.

On the 64 fresh evaluation cases, the rules flagged 11 of 32 promotional examples and 1 of 32 other examples. They missed 21 promotions. These cases are deliberately balanced, so the results cannot predict accuracy on a real feed.
