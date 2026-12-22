# Yangi o'zbek alifbosi klaviaturasi - umumiy spetsifikatsiya

Loyiha: `uz_keyboard` (ildiz papkada `android/` va `ios/`)
Ikki platforma, **bitta xulq-atvor**: Android `InputMethodService` (Kotlin) va
iOS Keyboard Extension (Swift). Flutter ISHLATILMAYDI - tizim klaviaturasi
native bo'lishi shart.

Ilova nomi: **Yangi alifbo** (Uzbek New Alphabet Keyboard)
Package / bundle: `uz.yangialifbo.keyboard`

---

## 1. Alifbo

Yangi o'zbek lotin alifbosi - 28 harf + tutuq belgisi:

```
A a · B b · D d · E e · F f · G g · Ğ ğ · H h · I i · J j · K k · L l · M m
N n · O o · Ö ö · P p · Q q · R r · S s · Ş ş · Ç ç · T t · U u · V v
X x · Y y · Z z   +  tutuq belgisi (ʼ)
```

**Diqqat:** rasmiy tartibda **Ç harfi Ş dan keyin** turadi (C ning o'rnida emas).

Eski → yangi almashtirish, klaviaturada `w` va `c` YO'Q:

| Eski | Yangi |
| --- | --- |
| `w` o'rnida | **ş** |
| `c` o'rnida | **ç** |
| `oʻ` o'rnida | **ö** |
| `gʻ` o'rnida | **ğ** |

---

## 2. Terilma variantlari (foydalanuvchi tanlaydi)

Ilovada **7 ta yangi alifbo terilmasi** va Android'da qo'shimcha **`qwerty_en`** (Inglizcha QWERTY) bo'ladi,
foydalanuvchi sozlamalardan tanlaydi.
Sozlama kaliti: `layout_variant` (string), standart qiymat: **`qwerty_uz`**
(klavishalari eng keng variant - terish qulayligi uchun).

**Tanlash sahifasidagi tartib** (Android va iOS bir xil):

1. `qwerty_uz` - QWERTY · faqat o'zbek alifbosi (**standart**)
2. `qwerty_en` - Inglizcha (QWERTY)
3. `classic_uz` - Klassik
4. `alphabet_wc` - Alfavit bo'yicha · W va C bilan
5. `qwerty_wc` - QWERTY · W va C bilan
6. `alphabet_uz` - Alfavit bo'yicha · faqat o'zbek alifbosi
7. `abc_uz` - Qat'iy alfavit bo'yicha (faqat o'zbek)
8. `abc_wc` - Qat'iy alfavit bo'yicha · W va C bilan

Standart faqat saqlangan qiymat yo'q bo'lganda ishlaydi.

Hamma variantda va hamma tilda ikki narsa bir xil: **yuqori panel** (toolbar)
va **pastki qator** (istisno: telefonda toolbar'siz terilmalar, pastda). Pastki qator va toolbar 10 birlikka keltirilgan, shuning
uchun `qwerty_uz` da (har qator 10 birlik) hamma harf tugmasi bir xil kenglikda; boshqa
variantlarda 10-11 harfli qatorlar eskicha o'z kengliklarini saqlaydi.

### Android telefon: toolbar'siz terilmalar

iPhone bilan bir xil terilmalar (`classic_uz`, `alphabet_wc`, `qwerty_wc`, `alphabet_uz`, `abc_uz`, `abc_wc`):
toolbar **yo'q**, bufer tugmasi ham yo'q, emoji tugmasi pastki qatorda probelning chapida. Belgilar sahifalari
va raqam klaviaturasida ham toolbar yo'q. Eni barcha ekranlarda bir xil:

```
?123  ,  🌐  😊  [probel]  .  ⏎
1.25  1  1   1     3.5     1  1.25
```

Takliflar qatori yoqilgan bo'lsa joyida qoladi; emoji va bufer panellari uning ostidan ochiladi. `qwerty_uz`,
`qwerty_en`, `uz_cyrl`, boshqa tillar va planshet o'zgarmaydi.

### iPhone: toolbar'siz terilmalar

Faqat iOS telefon. `classic_uz`, `alphabet_wc`, `qwerty_wc`, `alphabet_uz`, `abc_uz`, `abc_wc` da toolbar
**yo'q** (harflar va belgilar qatlamlarida): uning o'rtasi bo'sh qolardi. Bufer tugmasi bu terilmalarda
yo'q. Emoji tugmasi pastki qatorda probelning chapida, vergul joyida:

```
?123  [🌐/UZ]  😊  [probel]  ,  ⏎
1.25    1.25  1.25    3.75  1.25  1.25     (globe bo'lmasa probel 5)
```

Probel va undan chapdagi tugmalar `qwerty_en` pastki qatori bilan bir xil kenglikda. Takliflar paneli, pastki
chekka va oraliqlar ham `qwerty_en` dagidek (panel va harflar orasi 8pt, tugmalar pastdan 4pt yuqori).
`qwerty_uz`, `uz_cyrl`, boshqa tillar, Android va iPad o'zgarmaydi. iPad'dagi suzuvchi (floating)
klaviatura telefon joylashuvini ishlatadi, shuning uchun unga ham tegishli.

### Yuqori panel (toolbar)

Harflar ustida bitta past qator (balandligi qator balandligining 0.8 qismi),
barcha qatlamlarda (harflar, belgilar 1 va 2) va barcha tillarda bir xil turadi,
shuning uchun qatlam almashganda klaviatura shakli o'zgarmaydi:

```
[😊 emoji]        [Ö] [Ğ] [ʼ]        [📋 clipboard]
 (1.5)    bo'sh   (1)(1)(1)   bo'sh      (1.5)
```

- Emoji va clipboard ikonkalari **fonsiz** (tugma sirti yo'q), faqat bosilganda
  sirt chiqadi. Clipboard paneli ochiq bo'lganda uning ikonkasi bosilgan holatda turadi.
- O'rtadagi `Ö` `Ğ` `ʼ` faqat **`qwerty_uz`** da bor va oddiy harf tugmalari kabi
  chiziladi (shift/CapsLock bilan `Ö` `Ğ`; `ʼ` ning katta shakli yo'q, shuning uchun
  shift unga ta'sir qilmaydi). Boshqa variantlarda va tillarda o'rta bo'sh qoladi
  (Android'da so'z takliflari ustidagi qatorda, quyida). Istisno: `uz_cyrl` telefonda o'rtada
  `Ў Қ Ғ Ҳ Ъ` turadi (5a).
- **So'z takliflari (Android, telefon, faqat `uz_new`)**: so'z yozilayotganda yoki keyingi so'z taklifi
  bor paytda toolbar ustidagi qatorda 3 ta taklif chiqadi (eng yaxshisi o'rtada; probelda avtomatik
  qo'yiladigani qalin; yozilgan asl shakl `«…»` ichida). Takliflar yoqilgan paytda toolbar ustida
  alohida qator bor (balandligi qator balandligining 0.68 qismi): to'liq kenglikda 3 ta teng taklif.
  Pastidagi toolbar o'zgarmaydi (emoji, `Ö` `Ğ` `ʼ`, clipboard); taklif yo'q bo'lsa yuqori qator bo'sh,
  balandlik o'zgarmaydi. O'chiq bo'lsa yuqori qator yo'q. Emoji va clipboard ikonkalari joyida qoladi. Parol, email, URL, filtr, raqam va
  `NO_SUGGESTIONS` maydonlarida panel yo'q. Planshetda (A, B) toolbar yo'q, lekin
  takliflar yoniq bo'lsa tugmalar ustida plastinka kengligida 3 ta taklifli qator bor (bo'sh paytda ham
  turadi; `Ö Ğ ʼ` unga qo'shilmaydi; bufer va emoji panellari uni ham yopadi).
- **Standart**: so'z takliflari yangi o'rnatishda yoniq, eski versiyadan yangilaganda o'chiq
  (birinchi ishga tushishda bir marta yoziladi). O'chiq bo'lsa avtomatik almashtirish ham ishlamaydi.
- **Avtomatik almashtirish (Android)**: probel yoki tinish belgisida `sh ch o' g'` yozilishi yangi
  alifboga o'giriladi, agar o'girilgan shakl lug'atda bo'lib, asl shakl lug'atda bo'lmasa. Darhol
  backspace asl so'zni qaytaradi. Batafsil: `SUGGESTIONS_PLAN.md`.
- **Emoji**: oddiy bosish emoji palitrasini ochadi va u **ochiq qoladi**; emoji
  bosilsa yoziladi va palitra yopiladi; boshqa joyga bosilsa yoki emoji tugmasi
  qayta bosilsa hech narsa yozilmasdan yopiladi. Bosib turib surish ham ishlaydi
  (surilgan emoji yoziladi). Bosib turib surmasdan qo'yib yuborilsa palitra
  ochiq qoladi, hech narsa yozilmaydi.
- **Clipboard**: ikonka tarix panelini ochadi. Panel faqat tugmalar o'rnini
  egallaydi, toolbar ko'rinib turadi va ishlaydi; ikonka qayta bosilsa panel yopiladi.
- **Teginish zonasi**: toolbar tugmasi o'z chegarasidan ko'pi bilan o'z kengligining
  yarmicha kengayadi va "eng yaqin tugma" qoidasi toolbar'da ishlamaydi: tugmalar
  orasidagi bo'sh joyga bosish hech narsa qilmaydi.

### Pastki qator

**Android (2026-11-24 dan, Gboard kabi):**
```
?123(1.25)  ,(1)  🌐(1)  [ bo'sh joy: "UZ" ](4)  .(1.25)  ⏎(1.5)
```

- Chapda vergul, o'ngda nuqta. Uzoq bosilganda ikkalasida ham bir xil palitra chiqadi (pastda).
- Nuqta `.` yozadi. Uzoq bosilganda ikki qatorli, tor kataklarli (oddiy tugma enining
  0.78 qismi) palitra ochiladi; **nuqta aynan tugmaning tepasida** turadi va
  ochilganda tanlangan bo'ladi (surmasdan qo'yib yuborilsa `.` yoziladi):
  ```
         :  ;  -        yuqori qator, o'ngga taqalgan
      !  ?  .  ʼ        pastki qator (tugmaga eng yaqin)
            [ . ]       nuqta tugmasi
  ```

**iOS (hozircha eski tartib, keyin Android'ga moslanadi):**
```
?123(1.25)  🌐(1)  [ bo'sh joy: "UZ" ](5)  ,(1.25)  ⏎(1.5)
```
- Bitta tinish tugmasi: o'ngdagi vergul, palitrasi yuqoridagi bilan bir xil (nuqta
  vergul tugmasi tepasida).
  Palitra ekran chetiga sig'masa butun palitra ichkariga suriladi, tartib o'zgarmaydi.
- **URL va email maydonlarida** (`TEXT_VARIATION_URI`, `EMAIL_ADDRESS`, `WEB_EMAIL_ADDRESS`)
  o'ngdagi tugma **nuqta** yozadi. Uzoq bosilganda URL'da `,` `/` `-` `_` `:`,
  email'da `,` `@` `-` `_`. Android'da chapdagi vergul tugmasi URL'da `/`, email'da `@`
  yozadi. Oddiy matn maydonlarida o'zgarishsiz.
- Arab va fors: o'z belgilari ham shu tugmada, 5d bo'limiga qarang.
- Belgilar sahifalaridagi pastki qator harflar sahifasidagi bilan bir xil (`?123` o'rnida `ABC`).
- Clipboard va emoji tugmalari pastki qatorda **yo'q**, ular toolbar'da (iPhone'ning
  va Android telefonning toolbar'siz terilmalari bundan mustasno, yuqoriga qarang).

**Raqamlar qatori** (`number_row_enabled`, faqat Android; iOS'da bu sozlama yo'q, qator har doim o'chiq, qarang "Android va iOS farqi") harflardan tepada alohida, to'liq qator
bo'lib turadi; barcha terilmalarda va barcha tillarda bir xil:

```
1  2  3  4  5  6  7  8  9  0
```

Standart qiymat **Android'da O'CHIQ**. **iOS'da hozircha YONIQ**: bu farq ataylab
qoldirilgan (iOS'ga tegilmagan); platformalarni tenglashtirish alohida qaror.
Foydalanuvchi o'zgartirgan qiymat har ikki platformada saqlanadi.

Raqam qatori yoqilganda harf klavishalaridagi **raqam** hint'lari ko'rsatilmaydi,
ortiqcha shovqin bo'lmasin; raqam uchun long-press esa baribir ishlaydi.
O'chirilganda 1-qatordagi dastlabki 10 klavishada hint qaytadi
(`1 2 3 4 5 6 7 8 9 0`) va long-press o'sha raqam. Istisno: `qwerty_uz` da `o` va `g`
tugmalarida `ö` va `ğ` hint'i **har doim** ko'rinadi (raqam qatori yoniq bo'lsa ham);
harf hint'i shift/CapsLock bilan katta bo'ladi (`Ö`, `Ğ`).

---

### `classic_uz` - Klassik · W va C siz

Dastlabki terilma: Gboard tartibi, `w→ş`, `c→ç`, `oʻ→ö`, `gʻ→ğ`.

```
Q  Ş  E  R  T  Y  U  I  O  P  Ö        (11)
A  S  D  F  G  H  J  K  L  Ğ  ʼ        (11)
⇧(1.5)  Z  X  Ç  V  B  N  M  ⌫(1.5)    (7 harf)
```

### `alphabet_wc` - Alifbo tartibi · W va C bilan

Yangi harflar o'z asosi yonida turadi: `O→Ö`, `S→Ş`, `G→Ğ`, `C→Ç`.

```
Q  W  E  R  T  Y  U  I  O  Ö  P         (11)
A  S  Ş  D  F  G  Ğ  H  J  K  L         (11)
⇧(1.5)  Z  X  C  Ç  V  B  N  M  ʼ  ⌫(1.5)   (9 harf + ʼ)
```

### `qwerty_wc` - QWERTY tartibi · W va C bilan

```
Q  W  E  R  T  Y  U  I  O  P  Ö         (11)
A  S  D  F  G  H  J  K  L  Ğ  ʼ         (11)
⇧(1.5)  Z  X  C  V  B  N  M  Ş  Ç  ⌫(1.5)   (9 harf)
```

### `alphabet_uz` - Alifbo tartibi · faqat o'zbek alifbosi (28 harf)

```
Q  E  R  T  Y  U  I  O  Ö  P            (10)
A  S  Ş  D  F  G  Ğ  H  J  K  L         (11)
⇧(1.5)  Z  X  Ç  V  B  N  M  ʼ  ⌫(1.5)      (7 harf + ʼ)
```

### `qwerty_uz` - QWERTY tartibi · faqat o'zbek alifbosi (28 harf) - **STANDART**

Qatorlarda 26 harf, `Ö` `Ğ` va tutuq `ʼ` yuqori panelning o'rtasida (yuqoriga qarang).
Hamma harf tugmasi bir xil kenglikda (1 birlik):

```
Q  Ş  E  R  T  Y  U  I  O  P                 (10 harf, 10 birlik)
 A  S  D  F  G  H  J  K  L                   (9 harf, chap va o'ngda 0.5 bo'sh joy)
⇧(1.5)  Z  X  Ç  V  B  N  M  ⌫(1.5)         (7 harf, 10 birlik)
```

2-qator chetidagi bo'sh joyga bosish eng yaqin tugmaga (`A` yoki `L`) tushadi.
`o` tugmasi burchagida `ö`, `g` tugmasida `ğ` hint'i turadi.

### `abc_uz` - Sof alifbo tartibi · faqat o'zbek alifbosi (28 harf)

Harflar alifbo tartibida, hech qanday QWERTY aralashmasdan - eng oson
o'rganiladigan variant.

```
A  B  D  E  F  G  Ğ  H  I  J            (10)
K  L  M  N  O  Ö  P  Q  R  S            (10)
⇧(1.5)  Ş  Ç  T  U  V  X  Y  Z  ʼ  ⌫(1.5)   (8 harf + ʼ)
```

### `abc_wc` - Sof alifbo tartibi · W va C bilan (30 harf)

```
A  B  D  E  F  G  Ğ  H  I  J  K         (11)
L  M  N  O  Ö  P  Q  R  S  Ş  Ç         (11)
⇧(1.5)  C  T  U  V  W  X  Y  Z  ʼ  ⌫(1.5)   (8 harf + ʼ)
```
C va W rasmiy alifboda yo'q - ular Ç va V ning yonidan joy oladi.

---

### `qwerty_en` - Inglizcha (QWERTY) - Android va iOS

Tizimning inglizcha klaviaturasi bilan aynan bir xil (iPhone'da iPhone kabi, Android'da Gboard kabi),
inglizcha klaviaturaga o'rgangan odam qayta o'rganmasin (2026-12-11):

```
q w e r t y u i o p
  a s d f g h j k l          (9 harf, markazda)
⇧ z x c v b n m ⌫
iOS:      123  [🌐/UZ]  😊  [probel]  ⏎          toolbar yo'q, takliflar qatori tizimning taklif paneli kabi
Android:  ?123  ,  🌐/UZ  [probel]  .  ⏎        bitta toolbar qatori: 😊 + 3 taklif + 📋 (takliflar o'chiq bo'lsa 😊 va 📋)
```

- Toolbar'da `Ö Ğ ʼ` yo'q, apostrof tugmasi yo'q. Apostrof (`o'zbek`, `ma'no`) belgilar sahifasidan
  yoziladi (yozilgach harflarga qaytadi, iPhone odati), Android'da nuqta palitrasida ham bor.
- Yangi harflar eskilari ortida (burchakda hint): `s` → `[s] ş ś`, `c` → `[c] ç ć`, `g` → `[g] ğ ģ`,
  `o` → `ō ô 9 ö` (`qwerty_uz` dagidek).
- iOS'da bufer tugmasi bu terilmada yo'q (iPhone'da ham yo'q).
- "Aqlli bosish" chegara surishi bu terilmada o'chiq.

### Long-press (uzoq bosish) variantlari

**Palitrada bosilgan harfning o'zi bor (hamma joyda: telefon, planshet, Android va iOS).** Harf tugmasi
uzoq bosilganda palitra ochiladi, unda bosilgan harfning o'zi ham turadi: u barmoq tepasida joylashadi va
**dastlab tanlangan** bo'ladi. Barmoq surilmasa, qo'yib yuborilganda o'sha harf yoziladi; chapga yoki o'ngga
surilsa boshqa variant tanlanadi (tizim klaviaturasidagidek). Oddiy harfda u palitraning birinchi katagi
(`e` → `[e] é è ê ...`); mahkamlangan palitrada (`qwerty_uz` dagi `o`: `ō ô [o] 9 ö`) harf ilgari tepada
turgan katakning o'rnini oladi, qolgan tartib o'zgarmaydi. Harf bo'lmagan tugmalar (belgilar, vergul,
toolbar) o'z ro'yxati va tayanch katagini saqlaydi. Kod: `LongPressPalette` (Android va iOS, bir xil
testlar).

Tutuq (`ʼ`) klavishasining long-press palitrasi **Gboard uslubida**: bitta
qatorda ketma-ket teriladigan tirnoq belgilari, barmoq surilib tanlanadi
(hozirgi `variantsFor`/slide-to-select mexanizmi bilan bir xil). Tartib:
to'g'ri tutuq (asosiy, birinchi) → ASCII apostrof → chap bitta qo'shtirnoq
→ o'ng bitta qo'shtirnoq → to'g'ri qo'shtirnoq → chap ikki qo'shtirnoq →
o'ng ikki qo'shtirnoq → past ikki qo'shtirnoq. Bu hozirgi bitta xat
elementlar ro'yxatiga umuman mos - variantlar sonini `8` ga oshirish kifoya
(asosiy belgi ham ro'yxatda, birinchi o'rinda).

**Belgilar qatlamidagi `"` klavishasi** ham xuddi shu oilani taklif qilsin -
faqat boshlang'ich/birinchi variant o'sha klavishaning o'z belgisi (`"`)
bo'lsin, qolgan 7 tasi xuddi tutuqnikidek ketma-ket keladi.


| Klavisha | Popup variantlari |
| --- | --- |
| 1-qatordagi dastlabki 10 klavisha | mos raqam: `1 2 3 4 5 6 7 8 9 0` |
| `o` (faqat `qwerty_uz`) | `ō` `ô` `9` `ö` bir qatorda: `9` tugma tepasida, `ö` uning o'ng tomonida, `ō` `ô` chap tomonida. Surmasdan qo'yib yuborilsa `9` yoziladi |
| `g` (faqat `qwerty_uz`) | `ğ` `ģ` |
| Ö (toolbar'da yoki qatorda) | `o` `ō` `ô` |
| Ğ (toolbar'da yoki qatorda) | `g` `ģ` |
| Ş | `s` `ś` |
| Ç | `ć` (+ quyidagi qoidaga qarang) |
| ʼ (toolbar'da, belgilar 1-sahifasida yoki boshqa variantlarda qatorda) | Gboard uslubidagi tirnoq oilasi, surilib tanlanadi: `ʼ` `'` `‘` `’` `"` `“` `”` `„` (shift ta'sir qilmaydi) |
| `"` (belgilar qatlamidagi qo'shtirnoq klavishasi) | XUDDI SHU oila, lekin boshlang'ich nuqta `"`: `"` `“` `”` `„` `'` `‘` `’` `ʼ` |
| `,` (pastki qatordagi yagona tinish tugmasi) | yuqori qator `:` `;` `-`, pastki qator `!` `?` **`.`** `ʼ` (nuqta tugma tepasida); URL maydonida `,` `/` `-` `_` `:`; email maydonida `,` `@` `-` `_`; arab/fors: 5d bo'limiga qarang |
| Emoji (toolbar) | emoji palitrasi, oddiy bosishda ochiq qoladi (yuqoriga qarang) |

**W/C siz variantlar uchun majburiy qoida** (`classic_uz`, `alphabet_uz`, `qwerty_uz`):
`www.` va email manzillarini yozish uchun

- **Ç** ni uzoq bosib, **o'ngga bitta katak** surilsa → **C** chiqadi (palitra: `[ç] c ć`),
- **V** ni uzoq bosib, o'ngga bitta katak surilsa → **W** chiqadi (palitra: `[v] w`).

(Ilgari barmoqni surmasdan `c` / `w` chiqardi; endi palitrada bosilgan harfning o'zi dastlab tanlanadi,
yuqoridagi umumiy qoida.)

`alphabet_wc` va `qwerty_wc` da C va W allaqachon klaviaturada bor - ularda bu
qoida qo'llanilmaydi (Ç uchun faqat `ć`, V uchun popup yo'q).

Katta harf holatida (shift/CapsLock) popup variantlari ham katta chiqadi: `C`, `W`, `Ö`.

---

## 2v. Matn yozilishi (MAJBURIY)

Ilovadagi va klaviaturadagi BARCHA o'zbekcha matnlarda to'g'ri Unicode belgilar:

| Belgi | Unicode | Ishlatilishi |
| --- | --- | --- |
| `ʻ` | U+02BB (modifier letter turned comma) | **oʻ**, **gʻ** - `o'` va `g'` emas |
| `ʼ` | U+02BC (modifier letter apostrophe) | tutuq belgisi: `aʼlo`, `sanʼat` |

ASCII apostrof (`'`) o'zbekcha matnda ishlatilmaydi. Bu qoida `strings.xml`,
`Localizable.strings`, README va klaviatura klavisha yorliqlariga ham tegishli.

---

## 3. Xulq-atvor talablari

1. **Shift**: bir marta bosish - bitta harf katta; ikki marta tez bosish - **CapsLock**
   (indikator yonadi); yana bosish - o'chadi. Gap boshida avtomatik katta harf (auto-capitalize).
2. **Backspace**: bosib turilsa tezlashib o'chiradi (500 ms dan keyin 50 ms interval);
   chapga surish butun so'zni o'chiradi. Bitta bosish bitta **ko'rinadigan belgini**
   o'chiradi: butun emoji (bayroq, teri rangi, oila va ZWJ ketma-ketliklari) bir
   bosishda ketadi, kod nuqtasi emas.
3. **Bo'sh joy**: chapga/o'ngga surish - kursorni belgima-belgi siljitish.
   **Ikki marta probel = nuqta** (iPhone kabi, `double_space_period`, standart YONIQ):
   so'zdan keyin probel bosilib, 500 ms ichida yana probel bosilsa, oldingi probel
   `. ` ga almashadi va maydon talab qilsa keyingi harf katta bo'ladi (auto-capitalize).
   Faqat probel oldida harf, raqam yoki yopuvchi belgi (`)` `]` `}` `"` `'` `»` `”` `’`)
   bo'lsa ishlaydi. Ketma-ket uchinchi probel oddiy probel. Parol, URL va email
   maydonlarida hamda matn bo'lmagan maydonlarda (raqam, telefon) o'chiq. Orada boshqa
   kiritish, backspace, enter, kursor siljishi yoki yopishtirish bo'lsa hisob qaytadan boshlanadi.
4. **🌐 globus**: tizimdagi keyingi klaviaturaga o'tish
   (Android: `switchToNextInputMethod`, uzoq bosish - `showInputMethodPicker`;
   iOS: `advanceToNextInputMode()`, uzoq bosish - `handleInputModeList`).
5. **?123**: belgilar qatlami, 2 sahifa (raqamlar + belgilar), qaytish uchun `ABC`.
   Tutuq (`ʼ`) 1-sahifada `'` yonida turadi va uzoq bosilganda tirnoq oilasini beradi.
   **Bosib surish (iPhone kabi)**: harflar qatlamidagi `?123` ni bosib, qo'yib
   yubormasdan belgiga surilsa (kamida yarim qator), belgilar sahifasi vaqtincha
   ochiladi; qo'yib yuborilganda ostidagi belgi yoziladi va klaviatura harflarga
   qaytadi. Funksional tugma yoki bo'sh joyda qo'yib yuborilsa hech narsa yozilmay
   harflarga qaytadi. Oddiy bosish belgilar sahifasini ochiq qoldiradi.
   **Probel belgilar sahifasida** (iPhone kabi): sahifa ochilgach kamida bitta belgi yozilgan
   bo'lsa, probel yoziladi va klaviatura harflarga qaytadi. Sahifa ochilib hech narsa
   yozilmagan bo'lsa probel faqat probel yozadi va sahifa ochiq qoladi. Ikki belgilar
   sahifasi orasida o'tish eslab qolishni saqlaydi; harflardan kelganda yoki harflarga
   qaytganda u boshidan boshlanadi.
6. **⏎ Enter**: `EditorInfo` / `returnKeyType` ga qarab nomi o'zgaradi
   (Qidirish / Keyingi / Yuborish / Bajarildi).
7. **Haptik**: har bosishda yengil tebranish (sozlamalarda o'chiriladi), ovoz - ixtiyoriy.
8. **Klavisha bosilganda** ustida preview "pufakcha" chiqadi (harf qatorlari va toolbar'dagi harflar uchun).
   Planshetda (A, B) funksional klavishalar (Tab, Caps, til, Shift, Backspace, Enter, yashirish, globus, ?123, emoji, buferga) belgisini klavisha o'rtasida emas, tizim klaviaturasidagidek pastki burchakda, klaviatura chetiga yaqin tomonda chizadi: chap yarmida chapda, o'ng yarmida o'ngda. Chetdan masofa: 13" da 14, 11" da 7.5; pastdan belgi markigacha: 18.5 / 13 (pt/dp, tizim skrinshotlaridan o'lchangan).
9. **Mavzu**: tizim light/dark ga avtomatik moslashadi.
10. **So'z takliflari va yangi alifboga avtomatik almashtirish** (Android va iOS; iOS farqlari `SUGGESTIONS_PLAN.md` oxirida).
    Xato bosishlarni tuzatish (spell correction) yo'q.

---

## 4. Dizayn

- Minimalistik, Gboard-ga yaqin lekin o'z yuzi bilan.
- Light: fon `#ECEFF4`, klavisha `#FFFFFF`, matn `#1B1B1F`, maxsus klavisha `#D8DCE4`,
  aksent (Enter) `#2E6BE6`.
- Dark: fon `#1B1C1F`, klavisha `#2C2F34`, matn `#F2F2F7`, maxsus klavisha `#3A3E45`,
  aksent `#4C8DFF`.
- Tugmadagi kichik belgi (raqam yoki `ö`) o'ng yuqori burchakda: o'ngdan 4dp, tepadan 3.5dp. Katta harf bilan ustma-ust tushmaydi.
- Klavisha radiusi 8dp. Qator ichida klavishalar orasi 6dp, qatorlar orasi 12dp (iPhone va Gboard kabi; landshaftda 8dp / 8dp). Toolbar qatori ichida 6dp. Qator balandligi (teginish maydoni) o'zgarmaydi.
- **Toolbar balandligi** = qator balandligi x 0.8 (preset bilan birga o'zgaradi).
  Umumiy balandlik: `qator x (3 + 0.8 + 1) + 12dp` (raqam qatori yoniq bo'lsa +1 qator);
  `normal` presetda raqam qatorisiz 280.8dp, raqam qatori bilan 336.8dp.
- **Qator balandligi sozlanadi** (`keyboard_height`): `compact` 48dp · `normal` **56dp (standart)**
  **iOS: tugma balandligi** iPhone'ning o'z klaviaturasidan olingan: `normal` 42pt, `compact` 36, `tall` 47, `xtall` 51;
  qatorlar orasi 12pt, tugmalar orasi 6.67pt, chetda 7pt (iOS tuzatmasi, IOS_PLAN.md). Android qiymatlari yuqoridagidek qoladi.
  · `tall` 62dp · `xtall` 68dp. Landshaft va planshetda qiymat kichrayadi.
- **Teginish maydoni klavishadan kattaroq**: hit-rect har tomondan `keyGap/2` ga kengayadi,
  qator chegarasida qo'shimcha 4dp. Agar teginish hech bir klavishaga tushmasa - 12dp radiusdagi
  eng yaqin klavisha tanlanadi.
- **Bosish javobi darhol**: klavisha fon rangi o'zgaradi + preview pufakcha (harf klavishalari uchun
  standart holatda YONIQ) + haptik.
- Harflar: tizim shrifti, 22sp, katta harf ko'rinishida (shift holatiga qarab Q/q).
- Barcha o'lchamlar density-independent; landshaft va planshetda qator balandligi kichrayadi.

---

## 5. Sozlamalar (host ilova)

Har ikkala platformada klaviaturani yoqish uchun kichik **host ilova** bo'ladi:
- "Klaviaturani yoqish" yo'riqnomasi (3 qadam, tizim sozlamalariga tugma),
- sinab ko'rish uchun matn maydoni,
- **tillar**: katalogdan bir nechta tilni yoqish/o'chirish va tartibini o'zgartirish,
- **terilma tanlash**: `uz_new` uchun 7 ta variant (Android'da 8: `qwerty_en` ham), har birining kichik vizual ko'rinishi
  (preview) bilan; tanlangani darhol klaviaturada qo'llanadi,
- **fon**: rang yoki rasm tanlash, qoraytirish va klavisha shaffofligi slayderlari,
  jonli preview,
- **klaviatura balandligi**: past / o'rtacha / baland / juda baland,
- sozlamalar: tebranish, klavisha ovozi, raqamlar qatori (doimiy ko'rsatish), mavzu,
- (Android) **yozish**: joylashuv (Yangi alifbo / Inglizcha QWERTY), so'z takliflari, avtomatik
  almashtirish, o'rganilgan so'zlarni tozalash,
- yangi alifbo haqida qisqa ma'lumot (eski→yangi jadval).

Sozlamalar umumiy joyda saqlanadi:
- Android: `SharedPreferences` (`uz.yangialifbo.keyboard_prefs`),
- iOS: `UserDefaults(suiteName: "group.uz.yangialifbo.keyboard")` - App Group.

Sozlama kalitlari (ikkala platformada bir xil nom):
`haptics_enabled` (bool, default true), `sound_enabled` (bool, default false),
`double_space_period` (bool, default true; hozircha faqat Android'da),
`number_row_enabled` (bool, default false; **faqat Android**: raqamlar harflar ustida alohida qatorda. iOS bu kalitni o'qimaydi va yozmaydi), `theme_mode` (string: `system|light|dark`),
`layout_variant` (string: `classic_uz|alphabet_wc|qwerty_wc|alphabet_uz|qwerty_uz|abc_uz|abc_wc|qwerty_en`,
**default `qwerty_uz`** - klavishalari eng keng variant), `keyboard_height`
(string: `compact|normal|tall|xtall`, default `normal`), `enabled_languages`,
`active_language`, `suggestions_enabled` va `autocorrect_enabled` (bool; Android'da standart true. iOS: `suggestions_enabled` yangi o'rnatishda yoniq, yangilaganda o'chiq),
`alphabet_variant` (Android va iOS: "Yangi alifbo" ga qaytiladigan variant), `bg_mode`, `bg_color`, `bg_image_path`, `bg_dim`, `key_style`,
`key_opacity` (5a va 5b bo'limlariga qarang).

---

## 5a. Tillar (ko'p tillilik)

Foydalanuvchi **sozlamalardan bir nechta tilni yoqadi**, globus tugmasi faqat
yoqilgan tillar orasida aylanadi (uzoq bosilganda - til tanlash ro'yxati).
Bo'sh joy klavishasida joriy til kodi ko'rinadi (`UZ`, `RU`, `EN`...).

Sozlama kalitlari:
- `enabled_languages` - tartibli ro'yxat (string, vergul bilan), **standart: `uz_new,uz_cyrl`**
  (yangi alifbo va kirill ikkalasi ham boshidanoq yoniq)
- `active_language` - oxirgi ishlatilgan til, standart: `uz_new`

### Til katalogi

| id | Nomi | Terilma |
| --- | --- | --- |
| `uz_new` | O'zbekcha (yangi alifbo) | 2-bo'limdagi **7 variant** (`layout_variant` faqat shu tilga tegishli) |
| `uz_cyrl` | Ўзбекча (кирилл) | ЙЦУКЕН, o'zbek kirill harflari bilan |
| `ru` | Русский | standart ЙЦУКЕН |
| `en` | English | standart QWERTY |
| `kaa` | Qaraqalpaqsha | QWERTY asos, qo'shimcha harflar long-press'da |

**`uz_cyrl`, telefon** (Android va iOS; 11/11/9, ruscha ЙЦУКЕН asosi, o'zbek harflari toolbar'da):
```
[😊]      [Ў] [Қ] [Ғ] [Ҳ] [Ъ]      [📋]
Й  Ц  У  К  Е  Н  Г  Ш  Щ  З  Х
Ф  Ы  В  А  П  Р  О  Л  Д  Ж  Э
⇧   Я  Ч  С  М  И  Т  Ь  Б  Ю   ⌫
```

- Uchta harf qatoridagi harflar ruscha tizim klaviaturasidagi o'rnida. 3-qatorda ⇧ va ⌫ 1.5 birlik
  (qator 12 birlik), 1 va 2-qator 11 birlik.
- `Ў Қ Ғ Ҳ Ъ` toolbar'da, `Ö Ğ ʼ` bilan bir xil o'lcham va uslubda (har biri 1 birlik); Shift va
  Caps Lock ularga ham ta'sir qiladi. Belgilar sahifalarida ham turadi.
- Raqamlar: `Й=1` ... `З=0` (`Х` da raqam yo'q).
- So'z takliflari yo'q, shuning uchun takliflar sozlamasi yoniq bo'lsa ham (Android va iOS)
  toolbar ustida takliflar qatori chiqmaydi: toolbar eng yuqori qator va klaviatura shu qator
  balandligicha past. Lotinga o'tganda qator va balandlik qaytadi. Boshqa tillar va planshet
  o'zgarmagan.
- Long-press: `Е→Ё`, `Ь→Ъ`, `И→Й`.
- Planshet (A va B) joylashuvi boshqacha va o'zgarmagan (5e bo'limi).

**`ru`** (12/11/9 - standart):
```
Й  Ц  У  К  Е  Н  Г  Ш  Щ  З  Х  Ъ
Ф  Ы  В  А  П  Р  О  Л  Д  Ж  Э
⇧  Я  Ч  С  М  И  Т  Ь  Б  Ю  ⌫
```
Long-press: `Е→Ё`, `Ь→Ъ`, `И→Й`.

**`en`** (10/9/7 - standart):
```
Q  W  E  R  T  Y  U  I  O  P
A  S  D  F  G  H  J  K  L
⇧  Z  X  C  V  B  N  M  ⌫
```
Long-press: diakritik variantlar (`a→à á â ä`, `e→è é ê ë`, `o→ò ó ô ö`, ...).

**`kaa`** (10/9/7 - qaraqalpoq lotin, qo'shimcha harflar long-press'da):
asos `en` bilan bir xil, long-press: `a→á`, `g→ǵ`, `n→ń`, `o→ó`, `u→ú`, `i→ı`,
`w` va `y` o'z o'rnida. Shuningdek `ʼ` 2-qator oxirida.

Har bir til uchun 1-qatordagi dastlabki 10 klavishada raqam hint'i (`1…0`) bir xil
qoidada ishlaydi. Pastki qator va belgilar qatlami **barcha tillarda bir xil**.

---

## Android va iOS farqi

| | Android | iOS |
| --- | --- | --- |
| Raqamlar qatori | `number_row_enabled` switch'i (standart o'chiq) | sozlama yo'q, qator **har doim o'chiq**; raqamlar 1-qator harflarini (`q`..`p`) bosib turganda va burchakdagi hint'da |
| Fon rangi, fon rasmi, tugma shaffofligi va uslubi, qoraytirish (§5b) | bor | **yo'q**: `bg_*`, `key_style`, `key_opacity` kalitlari iOS'da o'qilmaydi va yozilmaydi |
| Mavzu | `theme_mode`: tizim / yorug' / qorong'i | xuddi shu, boshqa tashqi ko'rinish sozlamasi yo'q |
| Toolbar balandligi | qator balandligining 0.8 qismi | iPhone tizim klaviaturasidagi taklif paneli balandligiga teng (qarang pastdagi §4 iOS eslatmasi) |

Bosish zonalari ikki platformada bir xil: hamma nuqta eng yaqin tugmaga tegishli (toolbar bundan mustasno,
u yerda bo'sh joy hech narsa qilmaydi), chap/o'ng yarmidagi chegaralar markazdan uzoqqa siljiydi va teginish
nuqtasi biroz pastroq deb olinadi. Sozlamalar `TouchTuning.kt` / `TouchTuning.swift` da.

## 5e. Katta ekranlar (planshet) — Android va iOS

Reja: `IPAD_PLAN.md`. Planshet joylashuvi va sozlamalari Android'da bajarildi (feat/large-layout).

### MEDIUM (11") planshet layouti - Android

**Yangi alifbo va Inglizcha QWERTY (`uz_new`)**, harf qatorlari terilmaning o'ziniki (Android):
- **1-qator**: Tab (1.295) + harflar + ⌫ (raqam qatori yoqilsa ⌫ o'sha qatorda)
- **2-qator**: UZ/RU yoki Caps Lock (1.2) + harflar (`qwerty_uz` da `ğ ö ʼ` bilan) + Enter (kamida 1.7,
  action label shu yerda). 12 harfli qatorda (`qwerty_uz`) harf tugmalari biroz torayadi
- **3-qator**: Shift + harflar + Shift (ikkalasi bir xil keng)
- **Pastki qator**: 🌐 ?123 😀 📋 [probel] `, !` `. ?` yashirish; o'ngdagi ?123 yo'q. `,` va `.` ni
  bosib turish yoki pastga tortish `!` va `?` yozadi
- **Bosib turish**: `s` → `ş`, `c` → `ç` birinchi

**Boshqa lotin va kirillmas tillar**: Tab + harflar + ⌫ / til + harflar (Enter yo'q) /
Shift + harflar + `, !` `. ?` + Enter / pastki qator ikki tomonda ?123 bilan.

**Kirill (uz_cyrl) — YANGI (A va B sinflari bir xil, QISM 6):**

Rus iPad klaviaturasi asosida to'liq qayta qurilgan. A (13") va B (11") sinflarida
bir xil joylashuv, alohida `cyrillicTablet()` builder (lotin `large()`/`medium()`
dan mustaqil). `number_row_enabled` switch kirill planshetga ta'sir qilmaydi.
*(iOS: bu bo'limning barcha qoidalari iOS da ham qo'llaniladi — keyinroq amalga oshiriladi)*

```
Qator 0 (13×1u + ⌫1.5u = 14.5u):
  Asosiy (bosish): ` 1 2 ў қ 5 6 ғ 8 9 0 ҳ =
  Qo'shimcha (pastga tort / uzoq bos): ~ ! " 3 4 % : 7 * ( ) - +
  — raqamlar ASOSIY; belgilar faqat pastga tortish/uzoq bosish orqali
  — ` / ~ va = / + juftliklari ham bir xil qoida bilan
  — ў қ ғ ҳ — Kirill harflari (Shift bilan bosh harf: Ў Қ Ғ Ҳ)
  — raqam/belgi tugmalarida kichik ikkinchi belgi tepada ko'rinadi (hint)
  — 0-qator balandligi harf qatorlari bilan bir xil (NUMBER_ROW_FACTOR yo'q)

Qator 1 (13×1u + Enter1.5u = 14.5u):
  ё й ц у к е н г ш щ з х ъ  Enter(1.5u, L-shakl yuqori qism ↓)
  — Tab olib tashlandi, uning o'rnida ё; burchak hint YO'Q

Qator 2 (ЎЗ1.5u + 11×1u + Enter2.0u = 14.5u):
  ЎЗ(1.5u)  ф ы в а п р о л д ж э  Enter(2.0u, L-shakl pastki qism)
  — ё olib tashlandi (1-qatorda); burchak hint bor (@#$&*()'"...)

Qator 3 (Shift2.0u + 9×1u + [?/]1u + Shift2.5u = 14.5u):
  Shift(2.0u) я ч с м и т ь б ю [?/](1u) Shift(2.5u)
  — [ ] olib tashlandi; [?/]: asosiy ?, pastga tort /

Qator 4 (?1231.5u + emoji1u + clipboard1u + space7.5u + ?1232u + hide1.5u = 14.5u):
  pastki qator
```

L-shakl Enter (`mergeWithBelow`):
- 1-qator Enter: `mergeWithBelow=true`, og'irligi 1.5u (L ning yuqori qismi)
- 2-qator Enter: oddiy, og'irligi 2.0u (L ning pastki qismi, 0.5u chapga kengayadi)
- O'ng qirralari bir xil (ikkisi ham qator o'ng chetida tugaydi: 14.5u)
- Renderer: ikki to'rtburchakni bitta organik shakl sifatida chizadi —
  tashqi 4 burchak yumaloq, ichki bot-chap burchak silliq (qavariq)
- Bosilgan holat: istalgan Enter bosilsa, L-shakl butun yoritiladi
- Hit-tester: o'zgarmaydi (har biri o'z qatorida ishlaydi)
- Ikon bir marta, pastki qism markazida

Jami birlik: barcha qatorlar = 14.5u

Planshet renderer qoidasi (Android va iOS) — QISM 7:
- Asosiy belgi **har doim** tugmaning vertikal markazida turadi (hint bo'lsa ham bo'lmasa ham)
- Hint tugmaning tepasida, kichik ichki chekinish (HINT_TOP_DP ≈ 3.5dp) bilan joylashadi
- Asosiy belgining yuqori cheti hint'ning pastki chetidan kamida 4dp pastda bo'lishi kerak
  (planshet qator balandligi ≈ 78dp, label ≈ 24sp, hint ≈ 11sp → bo'shliq ≈ 8dp; shart bajarilgan)
- Bu qoida planshetdagi barcha tugmalarga tegishli: kirill va lotin, MEDIUM va LARGE

- **Raqam qatori**: MEDIUM'da `number_row_enabled` switch'iga qarab ixtiyoriy (LARGE'da har doim bor)

### Raqam qatori sozlamasi (number_row_enabled)

Hozir fix: MEDIUM planshetda `number_row_enabled` preference shunaqa ishlaydi:
- **LARGE (13")**:  raqam qatori **har doim bor** (o'chirilmaydi)
- **MEDIUM (11")**:  raqam qatori `number_row_enabled` switch'iga bog'langan (yoqilsa chiqadi, o'chirilsa yo'q)
- **Telefon**: `number_row_enabled` switch'iga bog'langan (o'zgarmagan)

Raqam qatori yoqilganda:
- Qator balandligi NUMBER_ROW_FACTOR (45.5 / 61 = 0.746)
- 1-qatordan Backspace olib tashlanadi (raqam qatoriga ko'chadi)
- Raqam qatoridagi 13 tugma ikki belgi (pastki asosiy, ustki Shift orqali)
- Symbol pages'da ham bir xil qoida

### iOS

iOS planshet joylashuvi keyinga ko'chiriladi. Hozir Android'da bajarilgan.

- **Ekran sinfi** (`LargeScreen`): `W` — klaviatura ko'rinishining kengligi (dp), `sw` — ekranning qisqa tomoni (dp).
  `telefon`: `W < 600` yoki `sw < 600` (telefon landshafti ham, floating ham); `o'rta (B)`: planshet, `W < 900` yoki `sw < 900`;
  `katta (A)`: `W ≥ 900` va `sw ≥ 900`.
- **Plastinka**: planshetda klaviatura ko'rinish markazida, eng ko'pi bilan **900dp** (o'rta) yoki **1040dp** (katta) kenglikda;
  qolgani bo'sh (fon butun kenglikda). Telefonda plastinka = butun ko'rinish. Konstantalar `TouchTuning.PLATE_*`.
- **Bo'sh yonga bosish**: plastinka (tugmalar + yon chekka) tashqarisida, `EDGE_SLOP` (0.25 tugma kengligi) dan keyin
  bosish **hech bir tugmaga tegmaydi**: hech narsa yozilmaydi va so'z omboriga/aqlli bosishga tushmaydi.
  Plastinka ichidagi chekka oldingidek chetki tugmaga tegishli.
- **O'lchamlar** (`values-sw600dp`): harf 24sp, `?123` 16sp, hint 11sp, ikonka 24dp, tugmalar orasi 8dp, qatorlar orasi 12dp, qator balandligi 44/50/56/60dp.
  Uzoq bosish palitrasining katagi tugma kengligicha, lekin **72dp dan oshmaydi** (planshetda).
- Emoji va bufer panellari hozircha butun kenglikda (keyingi qism).

### Planshet joylashuvi (2-qism, A4) — Android

Telefon joylashuvi o'zgarmaydi. Planshetda toolbar yo'q; harf sahifalari `LargeLayouts` dan.
- **Katta (A)**: raqam qatori `` ` 1 2 … 0 - = ``, ⌫; `⇥ Q…P Ö Ğ \|`; `til/Caps A…L ; ʼ ⏎`; `⇧ Z…M , . / ⇧`; pastki qator `🌐 ?123 😀 📋 probel ?123 ⌨↓`.
  Ö Ğ `[ ]` o'rnida, ʼ `'` o'rnida (`ʼ "` tugmasi, to'g'ri `'` palitrada); `[ ] { }` `\|` tugmasi palitrasida.
- **O'rta (B)**: raqam qatorisiz; harf tugmalarida 11" tizim klaviaturasi belgilari burchakda; Ö Ğ P dan keyin, ʼ L dan keyin.
- **Ikki belgili tugma**: bosish — pastki belgi, qo'lda bosilgan Shift — ustki belgi (avtomatik bosh harf va Caps Lock tegmaydi).
- Chap tugma (2-qator A, 2-qator B): ≥2 til bo'lsa **til tugmasi** (bosish — keyingi til, uzoq bosish — ro'yxat), aks holda **Caps Lock**.
  Til tugmasi bor sahifada 🌐 faqat tizim klaviaturasini almashtiradi.

## 5b. Fon va ko'rinish (foydalanuvchi sozlaydi) — faqat Android


Klaviatura foniga **rang** yoki **rasm** qo'yish mumkin.

Sozlama kalitlari:
- `bg_mode` - `theme` (standart) | `color` | `image`
- `bg_color` - ARGB int, `bg_mode = color` bo'lganda
- `bg_image_path` - ilovaning **o'z xotirasidagi** fayl yo'li (Android: `filesDir/backgrounds/`,
  iOS: App Group konteyneri). Galereya URI'si TO'G'RIDAN-TO'G'RI saqlanmaydi - rasm
  nusxalanadi, chunki IME/kengaytma galereyaga kira olmaydi.
- `bg_dim` - 0…80 (standart 35): rasm ustidagi qoraytirish/oqartirish pardasi
- `key_style` - `light` | `dark` | `auto` (standart `auto`): rasm ustida klavisha va
  harf ranglari
- `key_opacity` - 40…100 (standart 85 - rasm rejimida, aks holda 100)

Qoidalar:
- Rasm **nusxalanganda** klaviatura o'lchamiga qarab kichraytiriladi (eng ko'pi ~2 MP,
  JPEG sifat 85) - IME xotirasi chegaralangan.
- Rasm `centerCrop` bilan chiziladi, bitmap bir marta yuklanadi va keshlanadi
  (konfiguratsiya o'zgarganda qayta yuklanadi).
- `key_style = auto` bo'lsa rasmning o'rtacha yorqinligi hisoblanadi va kontrast
  avtomatik tanlanadi - harflar har doim o'qilishi SHART.
- Fon sozlamalari host ilovada **jonli preview** bilan ko'rsatiladi.
- "Tiklash" tugmasi - standart mavzuga qaytaradi.

---

## 5c. Bufer joylashuvi

Bufer (clipboard) paneli **toolbar ostida** ochiladi: faqat harf/belgi tugmalarining
o'rnini egallaydi, toolbar esa ko'rinib turadi va ishlaydi (clipboard ikonkasi
bosilgan holatda turadi, qayta bosilsa panel yopiladi; emoji va `Ö` `Ğ` `ʼ` ham
ishlashda qoladi). Panel ichida sarlavha ("Bufer") + yopish tugmasi, ostida
nusxalangan matnlar ro'yxati. Klaviatura balandligi O'ZGARMAYDI: panelning tepa
chegarasi va balandligi piksellarda aniq qo'yiladi (toolbar balandligi + qolgan joy).

Maxfiylik: parol maydonlaridan va `android.content.extra.IS_SENSITIVE` belgisi
qo'yilgan nusxalar (parol menejerlari, bank ilovalari) tarixga yozilmaydi.
Tarix faylga asosiy oqimdan tashqarida yoziladi.

## 5d. Til-xos uzoq bosish qoidalari

Ba'zi tillarda pastki qatordagi vergul tugmasi uzoq bosilganda o'sha tilga xos
belgilarni taklif qiladi - umumiy lotincha ro'yxat emas.

**Arabcha (`ar`) va Forscha (`fa`):** vergul tugmasining uzoq bosishida **harakat
(tashkil) belgilari** ham chiqadi - boshqa arab klaviaturalarida bo'lgani kabi:
```
َ (fatha)  ُ (damma)  ِ (kasra)  ْ (sukun)  ّ (shadda)
ً (tanwin fath)  ٌ (tanwin damm)  ٍ (tanwin kasr)
```
Bu ikki til uchun o'ngdagi tinish tugmasining palitrasi ikkala override'ni bitta
shaklda birlashtiradi: **yuqorida tashkil belgilari** (4 tadan ikki qator), **pastki
qatorda arabcha belgilar** (tugmaga eng yaqin qator). iOS'da asosiy `،` (arabcha
vergul) tugma tepasida. Android'da tugma nuqta yozadi va tepasida `.` turadi, chapdagi
vergul tugmasi esa `،` yozadi:
```
  َ  ُ  ِ  ْ
  ّ  ً  ٌ  ٍ
  ؟  ؛  ،  .        <- `،` tugma tepasida
        [ , ]
```
(`؟` arabcha so'roq belgisi, `؛` arabcha nuqtali vergul.) Boshqa tillar umumiy
palitrani ishlatadi; faqat `ar` va `fa` o'z ro'yxatlari bilan override qiladi.
Bu ikkala til uchun ham bir xil - `model/languages/RtlLanguages.kt` da
(yoki iOS'da mos joyda) har bir til o'zining `periodLongPress` /
`commaLongPress` ro'yxatini e'lon qiladi; `CommonKeys.punctuationVariants` ularni
birlashtiradi, boshqa tillar umumiy `COMMA_VARIANTS` ni ishlatadi.

## 6. Umumiy mantiq - bir xil nomlar bilan

Ikkala platformada ham quyidagi tushunchalar bir xil nomlanadi (keyin sinxron
ushlash oson bo'lsin):

```
KeyboardLayout      - qatorlar to'plami (letters, symbols1, symbols2)
KeyRow              - bitta qator
Key                 - label, output, weight, type(letter|shift|backspace|space|enter|symbols|globe|comma
                      |clipboard|emoji_picker|spacer), longPress, hint, flat
                      (spacer: faqat joy oladi, chizilmaydi va bosilmaydi)
KeyboardLayout      - qatorlar + ixtiyoriy toolbar (balandligi qator x 0.8)
LongPressOptions    - variantlar ro'yxati
ShiftState          - off | shifted | capsLocked
LayerState          - letters | symbols1 | symbols2
```

Harf jadvali bitta joyda (Android: `UzAlphabet.kt`, iOS: `UzAlphabet.swift`);
barcha 7 variantning qatorlari yuqoridagi 2-bo'limdan AYNAN ko'chiriladi.
(Eslatma: iOS hali yangi `qwerty_uz` qatorlari, toolbar va pastki qatorga o'tkazilmagan.)

```
LayoutVariant       - classic_uz | alphabet_wc | qwerty_wc | alphabet_uz
                      | qwerty_uz | abc_uz | abc_wc
KeyboardLanguage    - uz_new | uz_cyrl | ru | en | kaa  (katalog kengaytiriladigan)
BackgroundMode      - theme | color | image
KeyboardHeight      - compact | normal | tall | xtall
```
Sozlama o'zgarganda klaviatura jonli yangilanadi (prefs listener), lekin faqat
kerakli qismi (Android: `KeyboardPrefs.updateFor`):
- **qayta qurish**: `number_row_enabled`, `layout_variant`, `keyboard_height`,
  `enabled_languages`, `active_language`;
- **faqat ko'rinish**: `theme_mode`, `bg_*`, `key_style`, `key_opacity`;
- **hech narsa qayta qurilmaydi**: `haptics_enabled`, `sound_enabled`, `double_space_period`.


## Emoji paneli

Toolbar'dagi emoji tugmasi bosilsa tugmalar o'rnida panel ochiladi (clipboard paneli kabi: toolbar ko'rinib turadi,
klaviatura balandligi o'zgarmaydi). Tepada aylantiriladigan to'r (kategoriya sarlavhalari bilan), pastda:
`ABC` (panelni yopadi), 10 ta kategoriya tugmasi (oxirgilar, yuzlar, odamlar, hayvonlar, ovqat, sayohat, faoliyat,
buyumlar, belgilar, bayroqlar) va backspace (bosib turilsa takrorlanadi, emoji'ni butunicha o'chiradi).
Bosish emoji yozadi, panel ochiq qoladi. Teri rangi bor emoji'ni bosib turish 6 shaklni (asosiy + 5 rang) ko'rsatadi:
barmoqni surib tanlanadi yoki barmoq surilmasa qator ochiq qoladi va bosiladi. Rang har emoji uchun eslab qolinadi
(200 ta gacha). Oxirgilar: 30 ta. Telefon chiza olmaydigan emoji'lar yashiriladi (Android `PaintCompat.hasGlyph`,
iOS `CTLine`), natija bir marta hisoblanib keshlanadi. Ma'lumot: `emoji/emoji.txt` (Unicode emoji-test.txt dan,
`tools/emoji/build_emoji.py`). Qidiruv v1 da yo'q.

## v1.4: belgilar sahifalari, ranglar, popup'lar, raqam paneli

**Bu bo'lim yuqoridagi eski qoidalarni almashtiradi** (belgilar sahifalari, `=\<`, klavisha ranglari, enter rangi).

### Belgilar sahifalari (iPhone kabi)

```
1-sahifa (?123)             2-sahifa (#+=)
1 2 3 4 5 6 7 8 9 0         [ ] { } # % ^ * + =
- / : ; ( ) $ & @ "         _ \ | ~ < > € £ ¥ •
#+=  .  ,  ?  !  ʼ  ⌫      123  .  ,  ?  !  ʼ  ⌫
```

- 3-qatordagi 5 ta belgi (`. , ? ! ʼ`) har biri 1.4 birlik, sahifa tugmasi va backspace 1.5 (qator jami 10 birlik).
- `ʼ` tutuq belgisi (U+02BC). Pastki qator harflardagidek (`ABC`, til, probel, vergul, enter).
- Raqam qatori yoqilganda (faqat Android) 1-sahifa o'z raqam qatorini tashlaydi va tinish belgilarini 5+5 ikki qatorga bo'ladi; qatorlar soni harflar sahifasiga teng qoladi.
- Belgilar sahifasida apostrof oilasidan (`ʼ ' ‘ ’ ‚`) biri yozilsa, klaviatura harflarga qaytadi. Probel bilan qaytish qoidasi o'zgarmagan.

### Bosib turish palitralari (birinchisi tugmaning o'zi, tugma tepasida)

| Tugma | Palitra |
| --- | --- |
| `.` | `.` `…` |
| `?` | `?` `¿` |
| `!` | `!` `¡` |
| `ʼ` | `ʼ` `'` `‘` `’` `‚` |
| `"` | `"` `“` `”` `„` `«` `»` |
| `-` | `-` `–` `—` `•` |
| `$` | `$` `€` `£` `¥` `₽` `₸` `₹` `¢` |
| `0` | `0` `°` |

Harflar sahifasidagi vergul palitrasi o'zgarmagan.

### Ranglar

- Hamma klavisha bir xil rangda (shift, backspace, ?123/ABC, til, probel, vergul, enter ham). Bosilgan klavisha biroz to'qroq.
- Enter faqat Go / Search / Send / Done amallarida accent (ko'k). Oddiy return, Next, Previous, Join va boshqalarda boshqa klavishalar kabi.
- Shift yoqilganda (bir marta ham, caps lock ham) klavisha teskari bo'yaladi: katak matn rangida, o'q klavisha rangida. Ikkalasini ikonka farqlaydi (to'ldirilgan o'q / caps lock belgisi).
- Preview va bosib turish palitrasi klavisha rangidan 10% to'qroq (Android: `KeyboardTheme.darken`, iOS: temalardagi `popupBackground`). Fon rasmi rejimida ham palitra to'liq noshaffof.
- 1-qator: preview va palitra tugma tepasidan, toolbar ustidan chiqadi (iOS'da toolbar balandligi, 45pt, shunga yetadi; klaviatura chegarasidan chiqmaydi).

### Raqam paneli

Matnsiz maydonlarda harflar o'rniga Gboard kabi 4 ustunli panel (2026-11-24): uchta ustun
raqamlar, to'rtinchisi amallar. Raqam va o'nlik maydonlariga bir xil panel (Gboard kabi;
faqat raqam qabul qiladigan maydon ortiqchasini o'zi tashlab yuboradi).

```
Raqam, o'nlik:     Telefon:               Sana/vaqt (faqat Android):
1  2  3  -         1    2ABC 3DEF  -      1  2  3  -
4  5  6  ␣         4GHI 5JKL 6MNO  ␣      4  5  6  ␣
7  8  9  ⌫         7PQRS 8TUV 9WXYZ ⌫     7  8  9  ⌫
,  0  .  ⏎         *#   0+    .    ⏎      /  0  :  ⏎
```

- Telefonda harflar raqam tugmasining burchagida (hint). `* #` tugmasi `*` yozadi, bosib turilsa `* #`; `0` bosib turilsa `+`.
- `␣` oddiy probel yozadi (ikki probel = nuqta bu yerda ishlamaydi).
- Raqam tugmalarida ham preview chiqadi.
- Toolbar yo'q (iOS'da bo'sh toolbar qatori qoladi), to'rt qator harf klaviaturasi balandligini to'liq egallaydi.
- Android: `TYPE_CLASS_NUMBER` (+ `SIGNED`, `DECIMAL`), `TYPE_CLASS_PHONE`, `TYPE_CLASS_DATETIME` (`: / - probel` qo'shimcha). Balandligi harflar klaviaturasi bilan teng.
- iOS: `numberPad`, `asciiCapableNumberPad` raqam paneli; `decimalPad` (o'nlik ajratgichi bilan) va `phonePad` kodda bor. **Simulyatorda (iOS 26.5) tekshirilgani:** `numberPad` da bizning panel chiqadi, `decimalPad` va `phonePad` da tizim klaviaturasi chiqadi (kengaytmaga berilmaydi). Haqiqiy qurilmada tekshirilmagan; Apple hujjati xavfsiz maydonlar va telefon turi uchun tizim klaviaturasini majburlashi mumkinligini aytadi.

### Planshetda ko'rinish pufakchasi yo'q (A/B sinflar)

Katta ekranda (Android planshet, iPad) oddiy bosishda tugma ustida ko'rinish pufakchasi (preview) chiqmaydi:
tizim klaviaturasidagidek faqat tugma qorayadi. Telefon o'zgarmagan. Uzoq bosish palitrasi ixcham:
tugma tepasida, katak kengligi tugma kengligicha (Android: 72 dp dan oshmaydi), tanlangan katak ko'k.
