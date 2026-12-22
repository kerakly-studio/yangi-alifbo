# Voice typing (tinyasr)

Proof of concept for offline Uzbek speech recognition with [tinyasr](https://github.com/dkaraush/tinyasr)
(**GPL-3.0-or-later**, model files too). Since 1.2.0 it is the app's voice typing (Beta, off by default): the
Kotlin classes, the settings screen, the download worker, the `.so` (arm64-v8a, armeabi-v7a, x86_64) and
`RECORD_AUDIO` are in `android/app/src/main`. Only the "Ovoz sinovi" test screen, its downloader and the
sliders stay in `src/debug`.

## Source of the library and the model (GPL)

Both the JNI `.so` and the model files come from tinyasr commit
**`27a9038d667b49350b529dfcadb45c210f98be75`** (2026-12-19, "rebuilt wasm demo"), kept as the tag
`yangi-alifbo-voice-v1` in our unchanged fork https://github.com/kerakly-studio/tinyasr
(upstream: https://github.com/dkaraush/tinyasr, GPL-3.0). The build script checks that commit out
(detached) and refuses to build from a dirty clone. App-side URLs and SHA-256 live in
`VoiceModelConfig.kt` (`uz.tzf.gz` 34 192 850 bytes, `silero_vad.onnx.gz` 1 936 861 bytes).

## Build the native library (not committed)

```
tools/voice/build_tinyasr_android.sh ~/StudioProjects/tinyasr        # arm64-v8a, armeabi-v7a (NEON), x86_64
```

Needs rustup (targets `aarch64-linux-android`, `x86_64-linux-android`), `cargo install cargo-ndk`,
NDK and CMake from the SDK. Output: `android/app/src/main/jniLibs/<abi>/libyangivoice.so` (git-ignored; a CI build must run the script first).
Without it the app still builds; voice stays off (`VoicePrefs.micKeyAvailable` checks the library).

## Run

1. Install the debug APK, open *About → Ovoz sinovi (debug)*.
2. "Modelni yuklab olish": downloads `uz.tzf.gz` (34.2 MB) and `silero_vad.onnx.gz` from the tinyasr repo,
   unpacks into `filesDir/voice/`, logs SHA-256 (tag `YangiVoice`).
3. "Bosib turib gapiring" (microphone, streaming partial text) or "WAV fayldan tanish".
4. WAV test from adb (the samples must be in the app's private dir):

```
P=uz.yangialifbo.keyboard
adb shell run-as $P mkdir -p files/voice/samples
for f in tools/voice/samples/*.wav tools/voice/samples/manifest.tsv; do
  adb shell "run-as $P sh -c 'cat > files/voice/samples/$(basename $f)'" < $f; done
adb shell am start -n $P/.voice.VoiceTestActivity --ez autorun true --ei threads 1 --es langs uz-Latn
adb logcat -s YangiVoice          # per clip + "UMUMIY" summary; results.tsv in files/voice/
```

## Dictation from the keyboard (debug only)

The toolbar has a 🎤 key left of the clipboard key (`qwerty_uz`, debug builds only). Tap = listen
(strip shows "Model yuklanmoqda..." then "Tinglayapman..."). **The words appear in the field while you speak**,
as underlined composing text (`setComposingText`) that the recognizer may still correct. A sentence tinyasr
closes (it ends at a pause, end-of-turn) is frozen (`finishComposingText`) and the next one starts as new
composing text after a space; listening goes on until you tap 🎤 again (the last part is frozen and listening
stops) or 60 s are over. Typing a key, moving the caret, pasting, switching to another field or hiding the keyboard
freezes what is on the screen and stops listening: nothing is lost. The text is written straight to the
`InputConnection` (`DictationWriter`), so no automatic replacement, no suggestion and no learning touch it; a space
goes before it when a letter, a digit or `.,;:!?` is right before the caret. Missing model or microphone permission opens
*Ovoz sinovi*, which asks for it. The model is loaded on the first tap and freed after 2 minutes idle.

### Ovoz sinovi: switches and the last session

* **Klaviaturada streaming** (default on): off = nothing in the field until stop, then one full-context pass
  types the text (the old behaviour).
* **Oqimlar soni** (default auto = big cores, at most 2), **Tejamkor rejim** (tinyasr `low_cpu`, default off),
  **beam** of the sentence-closing pass (default 4). tinyasr's C API does not expose the length of the re-decoded
  window or the re-decode interval; `low_cpu` is the only lever on them (re-decode every 0.64 s of audio instead of
  0.32 s, greedy search between sentence ends). tinyasr already spaces re-decodes by 2x their own time.
* **Klaviaturadagi oxirgi sessiya** shows what the keyboard measured in its last dictation (also in logcat, tag
  `YangiVoice`): audio length, live recognition time and streaming RTF, the delay from the end of a word's audio to
  the word showing in the field (median / p90 / max, ms), the largest backlog of audio waiting for the recognizer,
  and the settings used. RTF > 1 or a backlog of 3 s or more means the phone falls behind: turn on *Tejamkor rejim*,
  then beam 1, then raise the threads.

Without a microphone (emulator): `adb shell "run-as uz.yangialifbo.keyboard sh -c 'cat > files/voice/mic.wav'" < clip.wav`
plays that 16 kHz mono WAV in real time instead of the microphone; delete it to use the real one.
The code is in `src/debug`; `src/main` only has a generic hook (`VariantTools`), and `src/release` has an empty one.

## Samples

`samples/uz01..uz10.wav`: 10 clips from the **dev** split of [FLEURS](https://huggingface.co/datasets/google/fleurs)
(`uz_uz`, google/fleurs, **CC BY 4.0**), converted to 16 kHz mono 16-bit PCM with `afconvert`.
Unique sentences with 5–14 s of audio, first ten in a seeded shuffle (all FLEURS-uz speakers are tagged female).
`manifest.tsv` = id + FLEURS `raw_transcription` (the reference; it has a few typos and digits where speech says words).
`sources.tsv` = id, original FLEURS file name, seconds.

## Result (Android emulator, Apple-silicon host, arm64-v8a, 4 vCPU, 2 GB; model language `uz-Latn`)

See the report in the PR / hand-off; raw rows in `results/`. WER lowercases and strips punctuation, nothing else.
The model writes Latin as **ö ş ç ğ** (Turkish-style), not o' sh ch g', so raw WER counts those as errors.

| id | s | file ms | RTF | WER (raw) | stream RTF | expected → file result |
|---|---|---|---|---|---|---|
| uz01 | 12.06 | 5295 | 0.44 | 41% | 0.96 | Point Marion bilan Fairmont orasidagi masofa tez-tez xilvat joylar orqali o'tgani holda Baffalo-Pittsburg avtomagistlarildagi haydash uchun eng quyin sharoitlarga egadir.<br>→ Point Marion bilan Firemont orasidagi masofa tez-tez xilvat joylari orqali ötgani holda Baffalo Pittsburgh avtomagistralidagi haydaş uçun eng qiyin şaroitlarga egadir. |
| uz02 | 9.54 | 2367 | 0.25 | 29% | 0.89 | Italyan tilida so'zlarning talaffuzi nisbatan osonroq, chunki aksar so'zlar qanday yozilsa, shunday talaffuz qilinadi.<br>→ Italyan tilida sözlarning talaffuzi nisbatan osonroq, çunki aksar sözlar qanday yozilsa, şunday talaffuz qilinadi. |
| uz03 | 11.88 | 3152 | 0.27 | 36% | 1.00 | Bir necha ming yil avval Aristarx ismli kishi Quyosh tizimi Quyosh atrofida aylanishini aytgan.<br>→ Bir neça ming yil avval Aristarx ismli kişi quyoş tizimi quyoş atrofida aylanişini aytgan. |
| uz04 | 9.72 | 1788 | 0.18 | 50% | 0.76 | Olimlarning fikriga ko'ra, oselotlar yeyish uchun (o'lja) hayvonlarni ular yurgan yerlarni hidlash orqali kuzatadi va topadi.<br>→ Olimaning fikriga köra asterodlarga yeyiş uçun ölja hayvonlarni ular yurgan yerlarni hidlaş orqali kuzatadi va topiladi. |
| uz05 | 7.68 | 1918 | 0.25 | 33% | 0.84 | Suv damba ustudan 100 fut kenglikdagi bo'limdan toshib ketmoqda.<br>→ Suv damba ustidan 100 fut kenglikdagi bölimdan toşib ketmoqda. |
| uz06 | 5.94 | 1506 | 0.25 | 100% | 1.02 | Mamlakat bo'ylab mashhur xonandalar Shri Shyamga bag'ishlab qo'shiqlar, bhajanlar namoyish etishdi.<br>→ Mamlakat böyida maşhur xonadonlar iş rejimga bağişlab qöşiqlar va hajjonlar namoyiş etişdi. |
| uz07 | 8.40 | 2127 | 0.25 | 47% | 0.99 | Qit'adan bo'lgan uzoq masofa sababli, sutemizuvchilar safar qila olmasdi, bu ulkan toshbaqalarni Galapagosdagi asosiy o'tlovchi hayvonga aylantirdi.<br>→ Qitʼadan bölgan uzoq masofa sababli semizuvçilar safar qila olmasdi bölgan toşbaqalarni golobogosdek asosiy ötuvçi hayvonga aylantiribdi. |
| uz08 | 8.64 | 2270 | 0.26 | 50% | 1.03 | Mazkur nazariyalar shuni ko'rsatadiki, insonlar balog'at yoshiga qadam qo'yguniga qadar, ularda muayyan ichki ehtiyojlar va/yoki xohishlar bo'ladi.<br>→ Mazkur nazariyalar şuni körsatadi: keng insonlar baloğat yoşiga qadam qöyguniga qadar ularda muayyan içki ehtiyojlar va yoki xohişlar böladi. |
| uz09 | 11.76 | 2850 | 0.24 | 44% | 0.87 | Qish chalg'itadigan sovuq bo'lishi mumkin: haroratlar kamdan-ham hollarda muzlash nuqtasidan pastga tushadi, biroq shamol va namlik birlashgan holda termometr ko'rsatganiga qaraganda sovuqroqdek tuyulishi mumkin.<br>→ Qiz çaliğidagi sovuq bölişi mumkin. Haroratlar kamdan-kam hollarda muzlaş nuqtasidan pastga tuşadi, biroq şamol va namning qöllaşgan holda termometr körsatganiga qaraganda sovuqroqdek tuyulişi mumkin. |
| uz10 | 13.08 | 3379 | 0.26 | 38% | 1.05 | Uning 1000-markasi 2000-yilda David Klyoker Erenstrahl tomonidan yaratilgan, Dunyo rekordlari Ginnes kitobiga kiritilgan ulug'vor "Shved shohlariningbuyuk ishlari" bo'lgan edi.<br>→ Uning minginçi markazi 2000-yilda David Klyoker Erenstraxel tomonidan yaratilgan. Dunyo rekordlari Ginnes kitobiga kiritilgan uluğvor şvedşohlarning buyuk işlari bölgan edi. |

## Languages by layout (1.2.0)

The recognizer language follows the keyboard layout (`VoiceLanguage`): the new Uzbek alphabet -> `uz-Latn`,
its English layout (`qwerty_en`) -> `en`, Uzbek Cyrillic -> `uz-Cyrl`; other languages have no mic key.
The model lists `en,uz-Latn,uz-Latin-Russian,uz-Cyrl`.

Measured on the emulator (arm64, 4 vCPU, debug build, 1 thread, same harness as above; WER lowercases and strips
punctuation, nothing else):

| language | clips | file pass WER | streaming WER (what the keyboard uses) | streaming RTF |
|---|---|---|---|---|
| `en` | `samples/en`, 10 FLEURS en_us dev clips (CC BY 4.0), 83.8 s | 17.9% (37/207; one clip came back empty in the file pass: 31/31) | **5.8% (12/207)** | 0.89 |
| `uz-Cyrl` | the 10 uz clips, reference = `samples/uz-cyrl/manifest.tsv` | 22.8% (38/167) | **22.8% (38/167)** | 0.98 |
| `uz-Latn` (for comparison) | the 10 uz clips + 1 own recording, 108 s | 45.0% (81/180) | 46.1% (83/180) | 0.93 |

Caveats: the Cyrillic reference is FLEURS' Latin text transliterated by a simple rule set (`o'`->ў, `g'`->ғ, `sh`->ш ...),
so spelling choices (қ/к, ъ, loanwords such as "Point Marion") count as errors both ways. The Latin number is
not comparable with the Cyrillic one: the model writes Latin as ö ş ç ğ, the FLEURS reference as o' sh ch g', and
every such word is an error. Ten clips and one speaker group are a small sample.

## iOS (the host app only)

`tools/voice/build_tinyasr_ios.sh /path/to/tinyasr` checks out tinyasr `27a9038` and builds the C API for
`aarch64-apple-ios` and `aarch64-apple-ios-sim` into `ios/Frameworks/Tinyasr.xcframework` (git-ignored, about 22 MB
a slice). The host app links it; the keyboard extension never does (its memory limit is too small for the model).
`ios/project.yml` has a pre-build check: without the XCFramework the build stops and says to run this script.
The simulator slice is arm64 only (Apple-silicon Macs).

Flow (warm session): the first 🎤 opens `yangialifbo://dictate`; the app starts a `.playAndRecord` session (mixing
with other audio, `UIBackgroundModes: audio`), loads the model and says to go back. While it runs, 🎤 does not open the
app: keyboard and app talk through `VoiceMailbox` (small files in the App Group plus Darwin notifications), and the
words are written into the field as marked text (`VoiceFieldWriter`), with Android's stop rules. The app writes a
heartbeat every 2 s while audio arrives; an older one than 5 s, or no answer in 1.5 s, and 🎤 opens the app again.
The session closes after 1, 5 (default) or 15 unused minutes, or on a call, Siri or another recorder.

Simulator (debug build): a 16 kHz mono 16-bit `Documents/voice/mic.wav` in the app's container is heard instead of
the microphone; `touch` it to start it over. The layout decides the language (`qwerty_en` is English).

## iOS build configurations

Since 1.2.0 voice typing is in both `Debug` and `Release` (the `VOICE` compilation condition in
`ios/project.yml`), so every iOS build needs `Tinyasr.xcframework`: run `build_tinyasr_ios.sh` first.
The keyboard extension never links tinyasr.

The test clips and raw measurement files mentioned above are not part of this repository.
