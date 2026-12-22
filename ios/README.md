# Yangi alifbo — iOS klaviaturasi

Yangi o'zbek lotin alifbosi uchun iOS tizim klaviaturasi (Keyboard Extension) va
uni yoqish uchun kichik host ilova. Hamma xulq-atvor `../LAYOUT_SPEC.md` dagi
spetsifikatsiyaga asoslangan.

* Host ilova bundle id: `<prefiks>.keyboard` (standart `uz.yangialifbo.keyboard`)
* Kengaytma bundle id: `<prefiks>.keyboard.Keyboard`
* App Group: `group.<prefiks>.keyboard` (standart `group.uz.yangialifbo.keyboard`)
* Prefiks `Config/Base.xcconfig` da (`APP_BUNDLE_PREFIX`); o'zingiznikini `Local.xcconfig` da
  (git'ga kirmaydi, namuna `Local.xcconfig.example`) bering, keyin `xcodegen generate`
* Deployment target: **iOS 15.0** (Xcode 15+ tavsiya etiladi)

---

## 1. Loyihani yasash (Mac)

```bash
# 1. XcodeGen o'rnatish (bir marta)
brew install xcodegen

# 2. .xcodeproj ni generatsiya qilish
cd ios
xcodegen generate

# 3. Ochish
open YangiAlifbo.xcodeproj
```

`YangiAlifbo.xcodeproj` **git'ga qo'shilmaydi** — yagona manba `project.yml`.
Fayl qo'shganingizdan keyin `xcodegen generate` ni qayta ishga tushiring.

## 2. Signing va App Group

Xcode'da **ikkala** target uchun (`YangiAlifbo` va `YangiAlifboKeyboard`):

1. *Signing & Capabilities* → **Team** ni tanlang
   (`CODE_SIGN_STYLE = Automatic` allaqachon o'rnatilgan).
2. *App Groups* imkoniyati allaqachon `.entitlements` fayllarda bor
   (`group.<prefiks>.keyboard`, `APP_GROUP_ID` dan). Xcode "Add capability" so'rasa —
   App Groups qo'shib, shu guruhni belgilang. Developer portalda guruh
   avtomatik yaratiladi.
3. Agar guruh ro'yxatdan o'tmagan bo'lsa, host ilova ekranning tepasida
   ogohlantirish ko'rsatadi ("App Group topilmadi") — sozlamalar klaviaturaga
   yetib bormaydi.

**Komanda satridan simulyator uchun yig'ish** (`xcodebuild`): `CODE_SIGNING_ALLOWED=NO`
ishlatmang. Bu imzosiz yig'ish `.entitlements` ni binary'ga solmaydi, natijada App Group
ishlamaydi: host ilova va klaviatura har biri o'z sozlamalar nusxasini ushlaydi va
ilovadagi hech qanday switch (raqamlar qatori, balandlik, til) klaviaturaga yetmaydi.
Simulyatorda `containerURL(forSecurityApplicationGroupIdentifier:)` baribir yo'l
qaytaradi, shuning uchun ogohlantirish ham chiqmaydi. To'g'risi (ad hoc imzo,
entitlements kiradi):

```bash
xcodebuild -project YangiAlifbo.xcodeproj -scheme YangiAlifbo \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' \
  CODE_SIGN_IDENTITY="-" CODE_SIGNING_ALLOWED=YES build
```

Tekshirish: `otool -l <app>/YangiAlifbo | grep __entitlements` bo'sh bo'lmasligi kerak.
Testlar (`xcodebuild test`) App Group'ni ishlatmaydi, ularda `CODE_SIGNING_ALLOWED=NO` mumkin.

Bundle identifier'larni Xcode'da qo'lda **o'zgartirmang**: prefiksni `Local.xcconfig` da
almashtiring (kengaytma id'si host id'sining prefiksi bilan boshlanishi shart, u shunday
bo'lib qoladi). App Group id kodda Info.plist'ning `AppGroupIdentifier` kaliti orqali o'qiladi
(`AppGroupContainer`), Darwin bildirishnoma nomi undan hosil bo'ladi.

## 3. Ishga tushirish va klaviaturani yoqish

1. Scheme: **YangiAlifbo** → qurilma yoki simulyator → `⌘R`.
2. iOS *Settings* → **General → Keyboard → Keyboards → Add New Keyboard…**
   → **Yangi alifbo**.
3. Istalgan matn maydonida 🌐 (globus) tugmasini bosib klaviaturaga o'ting.
   Globusni **bosib turish** — tizim klaviaturalari ro'yxatini ochadi.

Host ilovaning o'zida ham "Sinab ko'rish" maydoni bor.

### Full Access

`RequestsOpenAccess = true`: iOS Sozlamalarda "Ruxsat to'liq kirish" tugmasini ko'rsatadi. U clipboard (bufer
tarixi), haptik tebranish va ovozli yozish (klaviatura va ilova App Group orqali gaplashadi) uchun kerak.
Tergan matningiz hech qayerga yuborilmaydi; tarmoq faqat crash hisobotlari uchun. Full Access bo'lmasa
klaviatura ishlayveradi.

Ovozli yozish: `../tools/voice/README.md`. Build qilishdan oldin `../tools/voice/build_tinyasr_ios.sh` shart.

## 4. Tuzilma

```
ios/
  project.yml                       XcodeGen manifesti (2 target)
  YangiAlifbo/                      host ilova (SwiftUI)
    YangiAlifboApp.swift            @main
    PreferencesStore.swift          ObservableObject → KeyboardPrefs
    Views/ContentView.swift         ro'yxat: header + 4 bo'lim
    Views/EnableStepsSection.swift  3 qadam + Settings tugmasi
    Views/TryItOutSection.swift     sinov matn maydoni
    Views/StatusCard.swift          holat kartasi (tayyormi?) + yo'riqnoma
    Views/KeyboardStatus.swift      activeInputModes bilan aniqlash
    Views/MainMenuSection.swift     3 ta eshik: Terilma / Tillar / Ko'rinish
    Views/LayoutScreen.swift        7 ta terilma (alohida ekran)
    Views/LanguagesScreen.swift     tillar (alohida ekran)
    Views/AppearanceScreen.swift    klaviatura balandligi
    Views/LayoutPreview.swift       terilmaning mini vizual ko'rinishi
    Views/PhotoPicker.swift         PHPickerViewController (iOS 15 uchun)
    Views/ClipboardSection.swift    buferni tozalash + izoh
    Views/SettingsSection.swift     tebranish / ovoz / raqam qatori / mavzu
    Views/AppStyle.swift            24pt radius, 56pt qator, bitta aksent
    Views/AlphabetSection.swift     alifbo + eski→yangi jadval
    Resources/{uz,ru,en}.lproj/     Localizable.strings
  YangiAlifboKeyboard/              Keyboard Extension
    KeyboardViewController.swift    UIInputViewController (proxy, balandlik, joylashuv)
    KeyboardViewController+Appearance.swift  mavzu, fon, rasm keshi
    KeyboardViewController+Actions.swift  harakatlar, tillar, bufer paneli
    Views/KeyboardView.swift        qatorlar, frame layout, hit-test
    Views/KeyboardView+Touches.swift  barcha gesture'lar
    Views/KeyButton.swift           bitta klavisha (passiv renderer)
    Views/KeyPopupView.swift        long-press variantlar (grid + surib tanlash)
    Views/KeyPreviewView.swift      preview pufakcha
    Views/SuggestionStrip.swift     bo'sh (v1 da autokorreksiya yo'q)
    Views/KeyboardInputView.swift   UIInputView + UIInputViewAudioFeedback
    Views/LanguagePickerView.swift  globusni uzoq bossa — til ro'yxati
    Views/ClipboardPanelView.swift  bufer paneli (tap=qo'yish, uzoq bosish=pin/o'chirish)
    Views/KeyboardSizing.swift      qator balandligi, yon bo'shliq, umumiy balandlik
    Views/KeyCap*.swift             Key → chiziladigan ko'rinish
    Logic/InputLogic.swift          shift/caps, auto-capitalize, backspace repeat
    Logic/WordDeleter.swift         so'zni o'chirish uzunligi (toza funksiya)
    Logic/HitTester.swift           TEGINISH MANTIG'I — sof funksiya (XCTest uchun)
    Logic/ClipboardPruner.swift     bufer qoidalari (1 soat, 20 ta, tartib) — sof
    Model/UzAlphabet.swift          HARF JADVALI + 7 TERILMA — yagona manba
    Model/LayoutVariant.swift       classic_uz … abc_wc (7 ta)
    Model/LanguageCatalog.swift     5 TILNING QATORLARI — yagona manba
    Model/SymbolLayer.swift         BELGILAR INVENTARI + qatorlarga taqsimlash
    Model/ClipboardEntry.swift      bufer yozuvi (matn, vaqt, pin)
    Model/LanguageVariants.swift    ru/en/kaa/uz_cyrl long-press jadvallari
    Model/KeyboardLanguage.swift    uz_new | uz_cyrl | ru | en | kaa (+ space kodi)
    Model/KeyboardHeight.swift      compact 48 / normal 56 / tall 62 / xtall 68
    Model/{Key,KeyRow,KeyboardLayout,ShiftState,LayerState,KeyboardAction}.swift
    Settings/{KeyboardPrefs,KeyboardPrefs+Appearance,ThemeMode}.swift
    Settings/PreferencesObserver.swift  sozlama o'zgarsa klaviaturani jonli yangilash
    Settings/ClipboardStore.swift   bufer tarixi (App Group'da JSON)
    Support/UIColor+ARGB.swift      bg_color (0xAARRGGBB) — ikkala target'da
    Support/AppGroupContainer.swift App Group papkalari (bitta joyda)
    Theme/KeyboardTheme.swift       spec dagi light/dark ranglar
    Support/{Metrics,Log,L10n,ReturnKeyTitle,FeedbackEngine}.swift
```

`Model/`, `Settings/`, `Theme/`, `Support/` papkalari **ikkala** target'ga
kiritilgan (`project.yml`) — shuning uchun alifbo va sozlama kalitlari bir
joyda turadi.

## 5. Xulq-atvor → kod xaritasi (spec 3-bo'limi)

| Talab | Qayerda |
| --- | --- |
| shift / capslock (ikki marta bosish) | `InputLogic.handleShiftTap` |
| auto-capitalize | `InputLogic.shouldAutoCapitalize` + `KeyboardViewController.syncAutoCapitalize` |
| backspace tezlashuvi (500 ms → 50 ms) | `InputLogic.startBackspaceRepeat` |
| chapga surib so'z o'chirish | `KeyboardView+Touches` + `WordDeleter` |
| space'da kursor surish | `.moveCursor` → `adjustTextPosition(byCharacterOffset:)` |
| globus / uzoq bosish | `advanceToNextInputMode()` / `handleInputModeList(from:with:)` |
| ?123 — 2 sahifa | `LayerState` + `KeyboardLayout.symbolsPage{One,Two}` |
| Enter nomi | `ReturnKeyTitle.title(for:)` + `returnKeyType` |
| haptik / ovoz | `FeedbackEngine` |
| preview pufakcha | `KeyPreviewView` |
| long-press popup | `KeyPopupView` (barmoqni surib tanlash) |
| light/dark | `KeyboardTheme.resolve` + `traitCollectionDidChange` |
| 5 ta terilma (`layout_variant`) | `LayoutVariant` + `UzAlphabet.rows(for:)` |
| W/C siz terilmada Ç→`c`, V→`w` | `UzAlphabet.longPressOptions(for:variant:)` |
| popup variantlari shift'da katta | `KeyPopupView(options:theme:shift:maxWidth:)` |
| terilma o'zgarsa jonli yangilanish | `PreferencesObserver` + `viewWillAppear` |
| teginish maydoni klavishadan katta | `HitTester` (sof funksiya) |
| klaviatura balandligi 4 pog'ona | `KeyboardHeight` + `KeyboardSizing` |
| 5 til, globus bilan aylanish | `KeyboardLanguage` + `LanguageCatalog` |
| globusni uzoq bosish — til ro'yxati | `LanguagePickerView` |
| space'da til kodi (UZ/ЎЗ/RU/EN/QQ) | `KeyboardLanguage.code` |
| `key_style = auto` kontrast | `BrightnessAnalyzer` + `KeyboardTheme.palette(for:)` |
| yon bo'shliq 6/12/16pt | `KeyboardSizing.sidePadding` |
| chetki klavisha ekran chetigacha | `HitTester.expanded(isFirst:isLast:viewWidth:)` |
| qatlam almashganda balandlik sobit | `SymbolLayer` + `KeyboardLayout` (bir xil qator soni) |
| bufer paneli | `ClipboardStore` + `ClipboardPruner` + `ClipboardPanelView` |
| Enter yorlig'i klavishaga sig'ishi | `KeyButton` / `KeyPopupView` da `adjustsFontSizeToFitWidth` |
| tutuq uzoq bosish — 8 variant (Gboard tirnoqlar) | `UzAlphabet.quoteFamilyBase` |
| `"` belgisi uzoq bosish — o'z tirnoq oilasi | `UzAlphabet.quoteFamilyForDoubleQuoteKey` + `SymbolLayer.longPress` |
| bufer paneli tepadan slide-down ochiladi | `KeyboardViewController+Actions.presentClipboardPanel/dismissClipboardPanel` |
| fresh install: uz_new + uz_cyrl ikkalasi yoniq | `KeyboardLanguage.defaultEnabled` |
| arabcha/forscha nuqta/vergul uzoq bosish override | `LanguagePunctuation` + `LanguageCatalog.periodLongPress/commaLongPress` |

## 6. Terilma variantlari (spec §2)

7 ta terilma `UzAlphabet.rows(for:)` da — qatorlar spec dan AYNAN ko'chirilgan,
hammasi 28 harfni to'liq qoplaydi:

| id | tartib | W/C | qatorlar |
| --- | --- | --- | --- |
| `classic_uz` | Gboard | yo'q | 11 / 11 / 7 |
| `alphabet_wc` | alifbo | bor | 11 / 11 / 9 |
| `qwerty_wc` | QWERTY | bor | 11 / 11 / 9 |
| `alphabet_uz` | alifbo | yo'q | 10 / 11 / 8 |
| **`qwerty_uz` (standart)** | QWERTY | yo'q | 10 / 10 / 9 |
| `abc_uz` | sof alifbo | yo'q | 10 / 10 / 9 |
| `abc_wc` | sof alifbo | bor | 11 / 11 / 9 |

Standart `qwerty_uz` — klavishalari eng keng (spec §5).

Pastki qator va `?123` belgilar qatlami hamma variantda va hamma tilda bir xil.
**iOS'da raqamlar qatori yo'q**: sozlama ham yo'q. Raqam uchun 1-qator harfini
(`q`..`p`) bosib turiladi, burchakdagi hint'da ko'rinib turadi.

W va C siz variantlarda (`classic_uz`, `alphabet_uz`, `qwerty_uz`) **majburiy**:
`Ç` long-press → `c` (keyin `ć`), `V` long-press → `w` — `www.` va email uchun.
Shift/CapsLock yoqilganda popup varianti ham katta chiqadi (`C`, `W`).

Terilma `layout_variant` kaliti bilan App Group'da saqlanadi; host ilovada
tanlansa klaviatura `viewWillAppear` da (va klaviatura ochiq bo'lsa
`PreferencesObserver` orqali) qayta quriladi.

## 7. Qulaylik (spec §4)

- **Balandlik** (`keyboard_height`): `compact` 48 · `normal` **56 (standart)** ·
  `tall` 62 · `xtall` 68 pt. Landshaftda ×0.72, iPad'da ×1.12 (`KeyboardSizing`).
  Raqam qatori yoniq bo'lsa 5 qator — input view balandligi
  `rowCount × rowHeight` dan hisoblanadi va `heightAnchor` yangilanadi.
- **Teginish maydoni** klavishadan kattaroq: har tomondan `keyGap/2`, qator
  chegarasida qo'shimcha 4pt; hech bir klavishaga tushmasa — 12pt radiusdagi eng
  yaqin klavisha. Mantiq `Logic/HitTester.swift` da — **sof funksiya**, UIKit'siz,
  Mac'da XCTest bilan qoplash uchun tayyor.
- Bosilganda: fon rangi darhol o'zgaradi + preview pufakcha (harflar uchun
  yoniq) + haptik.

## 8. Tillar (spec §5a)

| id | kod | qatorlar |
| --- | --- | --- |
| `uz_new` | UZ | 7 variant (`layout_variant` faqat shu tilga tegishli) |
| `uz_cyrl` | ЎЗ | 12 / 12 / 10 |
| `ru` | RU | 12 / 11 / 9 |
| `en` | EN | 10 / 9 / 7 |
| `kaa` | QQ | 10 / 10 / 7 (`en` asosi + 2-qator oxirida `ʼ`) |

- `enabled_languages` — tartibli ro'yxat, kamida bitta til doim yoqiq;
  `active_language` — joriy til.
- **Globus**: tap — yoqilgan tillar orasida aylanish; uzoq bosish — til ro'yxati
  (ichida "Boshqa klaviatura…" bandi). Agar faqat bitta til yoqilgan bo'lsa:
  tap — `advanceToNextInputMode()`, uzoq bosish — `handleInputModeList`.
- Space klavishasida joriy til kodi.

## 9. Fon

iOS'da fon rangi, fon rasmi va ular bilan bog'liq sozlamalar yo'q (Android'da bor, qarang
`../LAYOUT_SPEC.md`). Faqat tizim mavzusi: yorug', qorong'i yoki tizimga ergashish.

## 10. Layout haqida qaror

Klavishalar `UIStackView` bilan emas, **qo'lda frame hisobi** bilan
joylashtirilgan (`KeyboardView.layoutSubviews`):

* qatorlarda kasr "weight"lar bor (shift / backspace / `?123` / Enter = 1.5,
  space = 5) va qatorlarning umumiy weight'i turlicha (1-qator 11, 3-qator 10
  birlik) — `UIStackView` buni faqat multiplier constraint'lar to'ri bilan
  ifodalaydi va har bir qatlam almashganda uni qayta qurish kerak bo'ladi;
* bitta `layoutSubviews` ~40 frame uchun aniq va arzon;
* popup va preview'ni joylash uchun klavisha frame'lari allaqachon ma'lum.

Qator balandligi `traitCollection` dan olinadi: telefon portret 52pt,
telefon landshaft 40pt, iPad 62pt (`Metrics.Layout`). Balandlik
`view.heightAnchor` constraint'i (priority 999) bilan beriladi va
`viewWillLayoutSubviews` da yangilanadi — aylanishda ham to'g'ri.
