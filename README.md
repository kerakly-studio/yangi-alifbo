# Yangi alifbo klaviaturasi (Android)

Yangi o'zbek lotin alifbosi uchun Android tizim klaviaturasi: `ş ç ö ğ` harflari
bir klavishada, so'z takliflari, avtomatik almashtirish, emoji paneli, 5 xil terilma.
Litsenziya: GPL-3.0-or-later (`LICENSE`), uchinchi tomon ma'lumotlari: `NOTICE`.

## Build qilish

Kerak: JDK 17 va Android SDK (compileSdk 36). `android/local.properties` ga
`sdk.dir=/path/to/Android/sdk` yozing (Android Studio o'zi yaratadi).

```bash
cd android
sh gradlew testDebugUnitTest assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`.

`emoji/` va `tools/` papkalari `android/` bilan yonma-yon turishi shart:
build `../emoji` ni asset qiladi, testlar `../../tools/...` fayllarini o'qiydi.

## Ovozli yozish (tinyasr)

Ovozni tanish [tinyasr](https://github.com/dkaraush/tinyasr) (GPL-3.0-or-later) bilan, faqat
qurilmada ishlaydi. Native kutubxona (`libyangivoice.so`) repoda yo'q, uni o'zingiz build qilasiz:

```bash
git clone https://github.com/kerakly-studio/tinyasr
bash tools/voice/build_tinyasr_android.sh tinyasr   # bash, rustup, cargo-ndk, NDK va CMake kerak
```

Skript aniq tinyasr commit'ini (tag `yangi-alifbo-voice-v1`) checkout qiladi. Kutubxonasiz debug
build ishlaydi (ovoz o'chiq), release build esa to'xtaydi. Model fayllari ilovadan
[voice-model-v1](https://github.com/kerakly-studio/yangi-alifbo/releases/tag/voice-model-v1)
releasidan yuklab olinadi va SHA-256 bilan tekshiriladi. Batafsil: `tools/voice/README.md`.

## Firebase ixtiyoriy

Crash hisobotlari va bildirishnomalar (Firebase) faqat `android/app/google-services.json`
bor bo'lsa ulanadi. Bu fayl repoda yo'q. Fayl bo'lmasa ilova to'liq ishlaydi, faqat
push va crash hisoboti o'chiq. O'z Firebase loyihangiz bilan yoqish uchun
`android/app/google-services.json.example` ni `google-services.json` ga nusxalab,
qiymatlarini loyihangiznikiga almashtiring (paket nomi `uz.yangialifbo.keyboard`).

## Release imzo

`android/key.properties.example` ni `key.properties` ga nusxalab to'ldiring.
`key.properties` va `.jks` fayllar `.gitignore` da, hech qachon commit qilmang.
Fayl bo'lmasa release build debug kalit bilan imzolanadi (do'konga yuborib bo'lmaydi).

## Tuzilma

- `android/` Gradle loyihasi
- `emoji/` umumiy emoji ro'yxati (`tools/emoji` yasaydi)
- `tools/lexicon/` so'z lug'ati generatori, `tools/adaptive_touch_sim/` tegish simulyatori
- `LAYOUT_SPEC.md` terilma spetsifikatsiyasi, `TEST_CHECKLIST.md` qo'lda sinov ro'yxati
