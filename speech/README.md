# Offline speech analysis for Android

This optional module takes **one user-selected local recording** and returns review suggestions from the [Java detector](../src/main/java/creatorfilter/CreatorFilter.java). TinyASR supplies time-stamped words. A phrase ends at sentence punctuation, a complete recognition chunk or a gap longer than one second. The detector scores each phrase. No playback action, native X integration or audio upload is performed.

## Use from a native app

Use Android 9+ (API 28+) and a supported ABI. Include the detector and `android/src/main/java` in the Java source set. Package the generated `jniLibs` as a native library directory. If minifying, preserve the native entry points and their class name with `-keep class creatorfilter.speech.TinyAsr { native <methods>; }`.

1. Disable the speech controls when `CreatorSpeech.isAvailable()` is false. If `CreatorSpeech.isInstalled(context)` is false, let the user pick [en-ru-uk.tzf.gz](https://github.com/dkaraush/tinyasr/blob/ded454fb883c967cbb970a866170ada4b7f85fc9/models/en-ru-uk.tzf.gz) and [silero_vad.onnx.gz](https://github.com/dkaraush/tinyasr/blob/ded454fb883c967cbb970a866170ada4b7f85fc9/models/silero_vad.onnx.gz) in that order. Keep the files compressed.
2. Use `ACTION_OPEN_DOCUMENT`, `CATEGORY_OPENABLE` and `putExtra(Intent.EXTRA_LOCAL_ONLY, true)` for both model files and the audio/video selection. Use the resulting read grants only. A `content://` URI does not prove a document provider is offline. Pick a file already on the device.
3. Run each operation on a worker, one at a time. Show the start/end times and reason, with playback under the user's control.

```java
// Once after the two model selections. No model is downloaded by the app.
CreatorSpeech.install(context, modelUri, voiceActivityUri);

// After the user selects a recording and chooses "en" or "ru".
List<CreatorFilter.Segment> suggestions = CreatorSpeech.detect(context, mediaUri, "en");
```

The importer verifies the compressed length and SHA-256 before unpacking into private, non-backed-up storage. The module needs only the picker’s read grants. It uses no microphone, X session or external inference service.

The first audio track must be locally seekable, up to five minutes long, mono or stereo, and decodable by Android into PCM16 or float. The input is downmixed and resampled to mono 16 kHz. Use clear speech and select one language per clip. Offsets are relative to the selected media. Unsupported or discontinuous tracks fail without emitting partial suggestions. A two-minute cooperative deadline and worker interruption checks apply between operations. Blocking system calls may take longer. Handle `IOException` or permission loss by leaving the recording untouched.

## Build the native bridge

The reference build used JDK 17 for Java 8 source, Android platform 36, NDK r28c (28.2.13676358), stable Rust 1.97.1 and Python 3.10+ for the small build driver. Make the Rust standard libraries for `aarch64-linux-android` and `x86_64-linux-android` available to the matching compiler. No Gradle plugin or model is required to build the library. With an existing trusted checkout, skip the first three commands after setting the revision.

```sh
PIN=ded454fb883c967cbb970a866170ada4b7f85fc9
git clone --filter=blob:none --no-checkout https://github.com/dkaraush/tinyasr.git ../tinyasr
git -C ../tinyasr sparse-checkout set --no-cone /Cargo.toml /LICENSE /src/ /include/
git -C ../tinyasr checkout --detach "$PIN"
python speech/android/build_native.py ../tinyasr "$ANDROID_NDK_HOME" ../speech-build
```

The driver checks the revision of the external checkout, invokes Cargo offline with one build job, and links the C bridge with 16 KiB ELF segment alignment. It writes `../speech-build/jniLibs/{arm64-v8a,x86_64}/libcreator_speech.so`. Use `--abi arm64-v8a` or `--abi x86_64` to build just one variant. Keep those binaries outside source control. Include the [TinyASR Apache 2.0 license](https://github.com/dkaraush/tinyasr/blob/ded454fb883c967cbb970a866170ada4b7f85fc9/LICENSE) and applicable Rust runtime notices in any app packaging the native library. The [upstream attribution](https://github.com/dkaraush/tinyasr/blob/ded454fb883c967cbb970a866170ada4b7f85fc9/README.md#license) covers the model pack and [Silero VAD](https://github.com/snakers4/silero-vad). No model weights are distributed here.

## Check the adapter

Run the PCM checks from the repository root with a JDK.

```sh
javac --release 8 -d ../speech-build/test speech/android/src/main/java/creatorfilter/speech/Pcm.java speech/android/src/test/java/creatorfilter/speech/PcmTest.java
java -ea -cp ../speech-build/test creatorfilter.speech.PcmTest
```

On a test device, import the two pinned files. Verify a damaged copy is rejected, the original still works, and no new permission prompt appears beyond the picker. Use a short recording you control, for example “This episode is sponsored by Maple Valley.” Expect a disclosure suggestion with times within the file. Try “I bought this watch with my own money.” Expect no suggestion. Repeat with a 16 kHz WAV, a 44.1 kHz AAC recording and a 48 kHz stereo MP4. Check silence, no audio track, cancellation and a clip over five minutes. The test should never change playback or send the recording anywhere.

## What was checked on 29 December 2026

**Windows host.** The Java/C bridge processed 24 synthetic 16 kHz mono WAVs from the [English and Russian scripts](../evaluation/paired.tsv) using Zira and Irina voices. Counting `DISCLOSURE`, `AFFILIATE` and `OFFER`, the detector flagged 10 of 12 promotions and none of 12 controls. Three clips returned `SELF_PROMOTION` separately. Adding 1,830 ms to clip `e01` shifted its interval from 0–2,480 ms to 1,830–4,310 ms. Silence produced no suggestion. A missing model and an expired deadline produced errors.

**Android emulator.** A standalone sample app ran in airplane mode on Android 12 (API 31, x86_64). Both models were imported through the system picker with SHA-256 checks. To repeat the check, synthesize these scripts, choose the matching language and select one file at a time.

| Script | Media | Observed result, rounded for display |
|---|---|---|
| `e01` | English WAV and 48 kHz stereo AAC in MP4 | Disclosure at 0–3 s |
| `r01` | Russian 44.1 kHz stereo AAC in M4A | Disclosure at 0–4 s |
| Ordinary review | WAV | No suggestion |

Run `python evaluation/evaluate.py --speech evaluation/paired.tsv` from the repository root to compare **whole-message text** before and after transcription. This command uses saved transcripts. It does not rerun speech recognition or check segment boundaries.

The checks used synthetic speech in a separate app. They do not establish accuracy on natural recordings, precise skip boundaries, behavior inside X or performance on a physical phone.
