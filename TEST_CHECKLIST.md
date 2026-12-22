# Telefonda sinash ro'yxati (overnight branch)

Bu ro'yxat `overnight` branch'idagi hamma o'zgarishlar uchun. Har bandda: **nima qilaman**
va **nima bo'lishi kerak**. Natijani `[ ]` ga `x` qo'yib belgilang, xato bo'lsa yoniga yozing.

## O'rnatish

Test qurilmalar (commit `f9ab042`, repo ichidagi `test-builds/` papkasi, git'ga kirmaydi):

| Fayl | Nima |
| --- | --- |
| `test-builds/yangi-alifbo-debug-f9ab042.apk` | debug qurilma (asosiy sinov uchun) |
| `test-builds/yangi-alifbo-release-debugsigned-f9ab042.apk` | release qurilma (R8 bilan kichraytirilgan), debug kalit bilan imzolangan, faqat sinov uchun |

To'liq yo'l: `test-builds/`. Debug APK qayta yig'ilsa ham
`android/app/build/outputs/apk/debug/app-debug.apk` da turadi, lekin sinov uchun yuqoridagi nusxani ishlating.

O'rnatish (kompyuterda; ikkita qurilma ulangan bo'lsa `-s <serial>` kerak):

```bash
adb install -r test-builds/yangi-alifbo-debug-f9ab042.apk
```

Eslatma:
- Ikkala APK ham shu Mac'ning debug kaliti bilan imzolangan. Telefonda boshqa kalit bilan
  imzolangan "Yangi alifbo" (masalan Play'dan) bo'lsa `-r` xato beradi: avval uni o'chirish kerak
  (sozlamalari ham o'chadi).
- Debug va release bir xil kalitda, shuning uchun biri ustiga ikkinchisini `-r` bilan qo'yish mumkin.
- O'rnatgach: Sozlamalar > Tizim > Klaviatura bo'limida "Yangi alifbo" ni yoqing va tanlang
  (yoki ilovadagi 3 qadam). Ilova ochilganda sarlavha ostida `1.1.0` versiyasini tekshiring
  (Sozlamalar > Ilovalar > Yangi alifbo > Ilova haqida).
- Boshlashdan oldin: sozlamalarda "Raqamlar qatori" **o'chiq**, "Ikki marta probel nuqta qo'yadi"
  **yoniq**, terilma **QWERTY (Uzbek only)**, til **O'zbekcha (yangi alifbo)** bo'lsin. Boshqacha
  bo'lsa ayrim bandlar farq qiladi.
- Sinov maydoni: ilovadagi "Try it out" yoki Qaydlar/Xabarlar. Bosh harf va ikki probel
  bandlari uchun bosh harf talab qiladigan maydon kerak (Xabarlar, Qaydlar).

## 1. Harf qatorlari va toolbar

- [ ] **Qatorlar.** Klaviaturani oching. **Kutilgan:** tepada past toolbar, ostida 3 qator: 1-qatorda 10 harf
  (`q ş e r t y u i o p`), 2-qatorda 9 harf (`a s d f g h j k l`), chapda va o'ngda yarim tugmalik bo'sh joy,
  3-qatorda shift, 7 harf (`z x ç v b n m`), backspace. Hamma harf tugmasi bir xil kenglikda.
- [ ] **Toolbar.** **Kutilgan:** chapda emoji ikonka, o'rtada `ö` `ğ` `ʼ` (harf tugmalari kabi), o'ngda clipboard ikonka.
  Emoji va clipboard ikonkalari fonsiz (tugma sirti yo'q).
- [ ] **Hint'lar.** **Kutilgan:** 1-qatorda burchakda `1..0` raqamlari, lekin `o` da `ö`, 2-qatorda `g` da `ğ`.
- [ ] **Toolbar harflari.** `ö`, `ğ`, `ʼ` ni bosing. **Kutilgan:** mos belgi yoziladi.
- [ ] **Shift.** Shift'ni bosing. **Kutilgan:** harflar katta, toolbar `Ö` `Ğ`, hint'lar `Ö` `Ğ`, `ʼ` o'zgarmaydi.
  Bitta harf yozilgach shift o'chadi. Shift'ni tez ikki marta bosing: CapsLock, hamma katta.
- [ ] **Toolbar bo'sh joyi.** Emoji va `ö` orasidagi bo'sh joyga, `ʼ` va clipboard orasidagi bo'sh joyga bosing.
  **Kutilgan:** hech narsa bo'lmaydi (tasodifiy `Ö` yoki emoji ochilmaydi).
- [ ] **Qator chetlari.** 2-qatordagi `a` ning chap tomonidagi bo'sh joyga va `l` ning o'ng tomoniga bosing.
  **Kutilgan:** `a` va `l` yoziladi.
- [ ] **Balandlik.** Toolbar qo'shilgani uchun klaviatura avvalgidan balandroq. Sozlamalardan balandlikni
  o'zgartirib ko'ring. **Kutilgan:** hamma o'lchamda toolbar past qator, tugmalar bosishga qulay.

## 2. Long-press popup'lar

- [ ] **`o` palitrasi.** `o` ni bosib turing. **Kutilgan:** bir qatorda `ō ô 9 ö`, `9` aynan `o` tepasida
  va tanlangan (ko'k), `ö` uning o'ng tomonida, `ō ô` chap tomonida.
- [ ] **`o`: surmasdan.** Bosib turib surmasdan ko'taring. **Kutilgan:** `9` yoziladi.
- [ ] **`o`: surish.** Bosib turib o'ngga suring va ko'taring: `ö`. Chapga suring: `ô`, `ō`.
- [ ] **`g` palitrasi.** `g` ni bosib turing. **Kutilgan:** `ğ ģ`; surmasdan ko'tarsangiz `ğ`.
- [ ] **`ç` va `v`.** `ç` ni bosib turib ko'taring: `c`. `v` ni: `w`. Shift bilan: `C`, `W`.
- [ ] **Barmoq ustidagi variant (o'ng chet).** Ekranning o'ng chetidagi tugmani (`p`, `l`, `o`) bosib turing.
  **Kutilgan:** palitra ichkariga suriladi va birinchi variant emas, **barmoq ustida turgan** variant tanlangan.
  Surmasdan ko'tarsangiz shu variant yoziladi.
- [ ] **Chap chet.** `q`, `a`, `z` ni bosib turing. **Kutilgan:** birinchi variant tanlangan.
- [ ] **Surib tanlash.** Istalgan palitrada barmoqni suring. **Kutilgan:** tanlov barmoq bilan birga yuradi.
- [ ] **`ş`, `ʼ`.** `ş` ni bosib turing (`2 s ś` ga o'xshash ro'yxat), toolbar'dagi `ʼ` ni bosib turing
  (tirnoq oilasi `ʼ ' ‘ ’ " “ ” „`). Shift'dan `ʼ` ro'yxati o'zgarmasin.

## 3. Pastki qator va vergul palitrasi

- [ ] **Qator.** **Kutilgan:** `?123`, globe, keng probel (`UZ`), vergul, enter. Chapda ikkinchi vergul va nuqta tugmasi yo'q.
  Kengliklar: probel keng, vergul `?123` dan sal torroq, enter eng keng.
- [ ] **Vergul.** Bosing. **Kutilgan:** `,`.
- [ ] **Vergul palitrasi.** Bosib turing. **Kutilgan:** ikki qator tor kataklar: yuqorida `: ; -` (o'ngga taqalgan),
  pastda `! ? . ʼ`; nuqta aynan vergul tepasida va tanlangan.
- [ ] **Nuqta.** Palitrani surmasdan ko'taring. **Kutilgan:** `.` yoziladi.
- [ ] **Tanlash.** Palitrada barmoqni chapga/yuqoriga suring: `! ? ʼ : ; -` ni yozib ko'ring.
- [ ] **Tartib.** Vergul tugmasi ekran chetiga yaqin bo'lsa palitra butunlay ichkariga suriladi, lekin
  belgilar tartibi o'zgarmaydi.
- [ ] **Belgilar sahifasi.** `?123` bosing. **Kutilgan:** pastki qator xuddi shunday (faqat `ABC`), vergul palitrasi ham xuddi shunday.
- [ ] **Arab yoki fors** (Sozlamalar > Tillar dan yoqing). Vergulni bosib turing. **Kutilgan:** yuqorida tashkil
  belgilari (4 tadan ikki qator), pastda `؟ ؛ ، .`, `،` tugma tepasida.

## 4. URL va email maydonlari

- [ ] **Brauzer manzil qatori.** Chrome manzil qatorini bosing. **Kutilgan:** vergul o'rnida tugmada `.` ko'rinadi,
  bosganda `.` yoziladi. Enter yorlig'i "Go".
- [ ] **URL palitrasi.** Shu tugmani bosib turing. **Kutilgan:** bir qator `, / - _ :`; surmasdan ko'tarsangiz `/` yoziladi.
- [ ] **Email.** Email maydonini oching (Kontaktlar > yangi kontakt > Email, yoki Gmail "Kimga"). **Kutilgan:** tugmada `.`.
- [ ] **Email palitrasi.** Bosib turing. **Kutilgan:** `, @ - _`, `@` aynan tugma tepasida va tanlangan; surmasdan ko'tarsangiz `@` yoziladi.
- [ ] **Oddiy matn.** Qaydlar/Xabarlar maydoniga qayting. **Kutilgan:** tugma yana `,`, palitra 3-bo'limdagidek.
- [ ] **Belgilar sahifasi URL maydonida.** `?123` bosing. **Kutilgan:** pastki qatordagi tugma yana `.`.

## 5. Ikki marta probel = nuqta

Bosh harf talab qiladigan maydonda (Xabarlar, Qaydlar):

- [ ] **Asosiy holat.** `salom` yozing, probelni tez ikki marta bosing. **Kutilgan:** `salom. ` va keyingi harf **katta**.
- [ ] **Sekin.** Ikkinchi probelni yarim soniyadan keyin bosing. **Kutilgan:** oddiy ikki probel, nuqta yo'q.
- [ ] **Uchinchi probel.** Ketma-ket uch marta tez probel. **Kutilgan:** `salom.  ` (nuqta bitta, uchinchisi oddiy probel).
- [ ] **Vergul, nuqta, `!`, `?` dan keyin.** `ha,` va probel, probel. **Kutilgan:** nuqta qo'shilmaydi (ikki probel).
- [ ] **Raqam va yopuvchi belgi.** `5` probel probel: `5. `. `(ok)` probel probel: `(ok). `. `"hi"` probel probel: `"hi". `.
- [ ] **Maydon boshida.** Bo'sh maydonda probel probel. **Kutilgan:** nuqta yo'q.
- [ ] **Orada boshqa tugma.** `ab`, probel, `c`, probel. **Kutilgan:** `ab c ` (nuqta yo'q). Orada backspace bo'lsa ham.
- [ ] **O'chiq maydonlar.** Parol maydoni, brauzer manzil qatori, email maydonida probel probel. **Kutilgan:** nuqta qo'shilmaydi.
- [ ] **Switch.** Ilovada "Ikki marta probel nuqta qo'yadi" ni o'chiring, 1-bandni takrorlang. **Kutilgan:** oddiy ikki probel.
  Qayta yoqing. Switch klaviatura qayta ochilmasdan ham darhol ishlaydi.
- [ ] **Matnlar.** Switch yozuvi o'zbekcha, inglizcha (telefon tili) va ruscha chiqadi.

## 6. Belgilar sahifasi va `?123` surish

- [ ] **Tutuq.** `?123` bosing. **Kutilgan:** `'` yonida `ʼ`. Bosing: `ʼ`. Bosib turing: tirnoq oilasi.
- [ ] **Probel hech narsa yozilmasa.** `?123` bosing, darhol probel. **Kutilgan:** probel yoziladi, sahifa ochiq qoladi.
- [ ] **Probel belgidan keyin.** `?123`, bitta belgi (masalan `5` yoki `@`), probel. **Kutilgan:** belgi va probel yoziladi, klaviatura **harflarga qaytadi**.
- [ ] **Ikkinchi sahifa.** `?123` > `=\<` (2-sahifa) > belgi > probel. **Kutilgan:** harflarga qaytadi.
  1-sahifada belgi yozib 2-sahifaga o'tsangiz ham probel harflarga qaytaradi. 2-sahifani ochib hech narsa yozmay probel: sahifada qoladi.
- [ ] **`?123` surish.** `?123` ni bosib, qo'yib yubormasdan bir belgiga (`@`, raqam) suring. **Kutilgan:** belgilar
  sahifasi ochiladi, ostidagi tugma ajraladi, qo'yib yuborsangiz belgi yoziladi va harflarga qaytadi.
- [ ] **Surib, funksional tugmada qo'yish.** `?123` dan surib shift/backspace/enter ustida qo'yib yuboring. **Kutilgan:** hech narsa
  yozilmaydi, harflarga qaytadi.
- [ ] **Oddiy bosish.** `?123` ni oddiy bosing. **Kutilgan:** belgilar sahifasi ochiq qoladi. `ABC` bilan qaytiladi.
  Sal siljigan bosish ham oddiy bosish.
- [ ] **Faqat harf sahifasidan.** Belgilar sahifasida `ABC` va `=\<` ni suring. **Kutilgan:** surish xulqi yo'q, eskicha ishlaydi.

## 7. Emoji

- [ ] **Oddiy bosish.** Toolbar'dagi emoji ikonkani bosing. **Kutilgan:** emoji palitrasi ochiladi va **ochiq qoladi**.
- [ ] **Tanlash.** Palitradan emoji bosing. **Kutilgan:** emoji yoziladi, palitra yopiladi.
- [ ] **Yopish.** Palitrani oching, klaviaturadagi harfga yoki ilovaga yoki emoji ikonkaga bosing. **Kutilgan:** hech narsa yozilmay yopiladi.
- [ ] **Bosib turib surish.** Emoji ikonkani bosib turing, emojiga suring, ko'taring. **Kutilgan:** o'sha emoji yoziladi.
- [ ] **Bosib turib surmasdan.** Bosib turing, ko'taring. **Kutilgan:** palitra ochiq qoladi, hech narsa yozilmaydi.
- [ ] **Toolbar ishlashda.** Palitra ochiq turganda `ö` ni bosing: yoziladi.

## 8. Clipboard

- [ ] **Panel.** Biror matnni nusxalang, clipboard ikonkani bosing. **Kutilgan:** panel faqat tugmalar o'rnida ochiladi,
  toolbar ko'rinib turadi, ikonka bosilgan holatda. Klaviatura balandligi o'zgarmaydi.
- [ ] **Joylash.** Tarixdagi yozuvni bosing. **Kutilgan:** matn joylashadi.
- [ ] **Yopish.** Ikonkani qayta bosing yoki "Yopish". **Kutilgan:** tugmalar qaytadi.
- [ ] **Panel ochiq paytda.** `ö` va emoji ikonka ishlaydi.
- [ ] **Maxfiylik.** Parol menejeridan (Bitwarden, Google Parollari) parolni "Nusxalash" qiling. **Kutilgan:** tarixda **ko'rinmaydi** (Android 13 va yuqori).
  Parol maydonidan nusxalangan matn ham yozilmaydi.
- [ ] **Tozalash.** Bir necha matn nusxalang. Ilovada "Clear clipboard" ni bosing, keyin yangi matn nusxalang. **Kutilgan:**
  panelda faqat yangisi, eskilari qaytmaydi.
- [ ] **Bir soatlik muddat.** Pin qilinmagan yozuvlar 1 soatdan keyin yo'qoladi; pin qilinganlari qoladi (uzoq bosish).

## 9. Backspace

- [ ] **Emoji.** Palitradan ❤️, 👍, 🔥 yozib, backspace bosing. **Kutilgan:** har biri bitta bosishda to'liq ketadi.
- [ ] **Bayroq, oila, teri rangi.** Bayroq (🇺🇿), oila (👨‍👩‍👧‍👦), teri rangli emoji qo'ying (boshqa klaviaturadan yoki nusxalab). **Kutilgan:**
  bitta backspace bilan ketadi.
- [ ] **Oddiy harflar.** `ö`, `ğ`, `ʼ`, kirill harflar bitta bosishda bittadan ketadi.
- [ ] **Tanlangan matn.** Matnni belgilab backspace. **Kutilgan:** tanlangan qism o'chadi.
- [ ] **Bosib turish.** Backspace ni bosib turing. **Kutilgan:** tezlashib o'chiradi, emojilar birin-ketin ketadi.
- [ ] **So'z o'chirish.** Backspace'ni chapga suring. **Kutilgan:** butun so'z o'chadi.
- [ ] **Uzun so'z.** 64 belgidan uzun so'z yozing (ichida emoji bo'lsin), backspace'ni chapga suring. **Kutilgan:**
  yarim emoji (`�`) qolmaydi.

## 10. Sozlamalar

- [ ] **Vibration va Key sound.** O'zgartiring. **Kutilgan:** klaviatura miltillamasdan darhol (keyingi bosishdan) yangi holatda.
- [ ] **Number row.** Yoqing. **Kutilgan:** harflar ustida `1..0` qatori, raqam hint'lari yo'qoladi, lekin `o` da `ö`, `g` da `ğ` hint'i qoladi.
  `o` ni bosib turganda baribir `9` bor. O'chiring: qator yo'qoladi, hint'lar qaytadi. Klaviatura qayta ochilgach ham sozlama saqlanadi.
- [ ] **Standart (toza o'rnatish).** Ilova ma'lumotlarini tozalagandan keyin number row **o'chiq** bo'lishi kerak.
- [ ] **Terilma.** Layout ekranida qwerty_uz kartasida mini ko'rinish: tepada `Ö Ğ ʼ` qatori, 2-qator indentli. Bosh ekran kartasi "QWERTY · Uzbek only · 28 letters".
  Boshqa terilmani tanlab ko'ring (`Classic`): toolbar o'rtasi bo'sh, harflar o'z o'rnida.
- [ ] **Balandlik.** Compact/Normal/Tall/Extra tall almashtiring: klaviatura mos o'zgaradi.
- [ ] **Tema.** Tizim/Yorug'/Qorong'i almashtiring: toolbar, palitralar va clipboard paneli moslashadi.
- [ ] **Tillar.** Globe bilan tilni almashtiring, uzoq bosib ro'yxatni oching.

## 11. Fon

- [ ] **Rang.** Tashqi ko'rinishdan rang tanlang. **Kutilgan:** klaviatura foni o'zgaradi, harflar o'qiladi, toolbar ham.
- [ ] **Rasm.** Galereyadan rasm tanlang (portret rasm ham). **Kutilgan:** to'g'ri burilgan, kesilgan, harflar o'qiladi.
- [ ] **Rasmni almashtirish.** Boshqa rasm tanlang. **Kutilgan:** klaviatura yangi rasmga o'tadi.
- [ ] **Qoraytirish va shaffoflik.** Slayderlarni suring: tugma shaffofligi va qoraytirish jonli o'zgaradi.
- [ ] **Tiklash.** "Tiklash" tugmasi standart ko'rinishga qaytaradi.

## 12. Kirill tili

- [ ] **Yoqish.** Globe bilan `ЎЗ` ga o'ting. **Kutilgan:** kirill harflar, toolbar chetlarda (emoji va clipboard), o'rtasi bo'sh (`Ö Ğ ʼ` yo'q).
- [ ] **Pastki qator.** `?123 | globe | probel (ЎЗ) | vergul | enter`, vergul palitrasi xuddi shu shaklda.
- [ ] **Harflar.** Bir necha harf, `ў`, `қ`, `ғ`, `ҳ` yozing. Long-press: `е` > `ё` va boshqalar ishlaydi.
- [ ] **Backspace, ikki probel, emoji, clipboard.** 5, 7, 8, 9-bo'limlardagidek ishlaydi.
- [ ] **Globe qaytish.** `UZ` ga qayting: `ö ğ ʼ` toolbar qaytadi.

## 13. Boshqa tillar va maxsus holatlar

- [ ] **Koreys (Hangul).** Tillardan koreysni yoqing. Bir-ikki jamo yozing, kursorni qo'lda boshqa joyga o'tkazing, yana jamo yozing.
  **Kutilgan:** yangi blok boshlanadi, eskisiga yopishmaydi. Oddiy ketma-ket yozuv (masalan `한글`) buzilmaydi.
- [ ] **Qurilma aylantirish.** Landshaftga o'ting. **Kutilgan:** klaviatura qayta quriladi, toolbar va qatorlar joyida, hech narsa kesilmaydi.
- [ ] **Navigatsiya paneli.** Pastki qator navigatsiya panelining tagida qolmaydi (3 tugmali yoki imo-ishorali).

## 14. Release qurilma

`yangi-alifbo-release-debugsigned-f9ab042.apk` ni o'rnating (debug ustiga `-r`).

- [ ] **Ishga tushadi.** Ilova ochiladi, klaviatura yoqiladi va tanlanadi, versiya `1.1.0`.
- [ ] **Qisqa yurish.** 1, 2, 3, 5, 6, 7, 8 bo'limlardan har biridan kamida bittadan band: harf, `o` palitrasi, vergul palitrasi, emoji, clipboard,
  `?123` surish, ikki probel. **Kutilgan:** debug bilan bir xil ishlaydi, crash yo'q.
- [ ] **Sozlamalar ekranlari.** Layout, Tillar, Tashqi ko'rinish, rasm tanlash ochiladi.
- [ ] **Eslatma.** Bu qurilma debug kalit bilan imzolangan. Play'ga yuklash uchun haqiqiy keystore va to'g'ri `versionCode` kerak
  (`OVERNIGHT_REPORT.md` dagi "Release uchun yetishmayotgan narsalar").

## Xato topilsa

Qaysi band, qaysi ilova va maydon turi (oddiy, URL, email, parol), telefon modeli va Android versiyasini yozing. Imkon bo'lsa skrinshot.


## Emoji paneli (qurilmada)

- [ ] Toolbar'dagi emoji tugmasi paneli ochadi/yopadi; clipboard tugmasi bosilsa emoji paneli yopiladi va aksincha.
- [ ] Bosilgan emoji matnga yoziladi, panel ochiq qoladi; ketma-ket bir nechta yozish ishlaydi.
- [ ] Kategoriya tugmasi to'rni o'sha joyga olib boradi; aylantirganda faol tugma almashadi.
- [ ] 👋 ni bosib turish: 6 shakl; surib tanlash; barmoq qo'yib yuborilsa (surilmasa) qator ochiq qoladi va bosiladi.
- [ ] Tanlangan rang shu emoji uchun eslab qolinadi (boshqa emoji'ga ta'sir qilmaydi), ilova qayta ochilgandan keyin ham.
- [ ] Oxirgilar: eng yangisi boshida, 30 tadan oshmaydi; hech narsa ishlatilmagan bo'lsa panel «Yuzlar» dan ochiladi.
- [ ] Backspace bosib turilsa tezlashib o'chiradi; teri rangli/oila emoji'ni butunicha o'chiradi.
- [ ] Eski telefonda yangi emoji (kvadrat/tofu) ko'rinmaydi.
- [ ] (iOS) Telegram/Instagram kabi og'ir host'da panel ochiq: kengaytma qayta yuklanmaydi (Xcode Memory Gauge).


## Planshet (katta ekranlar, 1-qism)

Planshet yoki emulyator (Pixel Tablet, 1280×800dp) va telefon.

- [ ] **Landshaft planshet.** Klaviatura ekran o'rtasida, ~900dp kenglikda; chap va o'ng bo'sh joy fon rangida. Harflar va tugmalar oldingidan sal kattaroq (24sp).
- [ ] **Portret planshet** (800dp): klaviatura butun kenglikda (plastinka torayib ketmaydi).
- [ ] **Bo'sh yonga bosish.** Plastinkadan tashqariga (chap/o'ng bo'sh joyga) bosish hech narsa yozmaydi. Eng chetki harfni (Q, P) bosish yoziladi.
- [ ] **Uzoq bosish palitrasi** (O, vergul): katak 72dp dan keng emas; palitra tugma ustida, ekrandan chiqmaydi (chetdagi Q va P da ham).
- [ ] **Emoji va bufer** paneli ishlaydi (hozircha butun kenglikda).
- [ ] **Telefon** (portret va landshaft): hech narsa o'zgarmagan; chetki harflar ko'rinish chetigacha bosiladi.
- [ ] **Aqlli bosish** (debug): planshetda ham yozilgan so'z o'rganiladi; bo'sh yonga bosish hisoblanmaydi.

## Planshet (katta ekranlar, 2-qism: feat/large-layout)

- [ ] **A (13" sinfi, sw ≥ 900dp) va B (11" sinfi):** raqam qatori ikki belgili tugmalar bilan (A), burchak belgilari (B); Ö Ğ ʼ qoidasi; til kodi probelning burchagida; ʼ tugmasi aniq ko'rinadi (yorug' va qorong'i mavzuda).
- [ ] **Til tugmasi:** ≥2 til bo'lsa UZ ⇄ ЎЗ almashadi; bitta til bo'lsa Caps Lock. Globus tizim klaviaturasini almashtiradi; boshqa klaviatura bo'lmasa (API 28+) globus yo'q, probel kengroq.
- [ ] **Flick:** raqam tugmasini pastga tortish ustki belgini yozadi (`1` → `!`); oddiy bosish pastki belgi; qiya tortish flick emas; Shift bosilgach boshqa belgi. B da tez yozganda tasodifiy flick bo'lmasligini 100 harf bilan tekshiring (kerak bo'lsa B uchun `FLICK_MIN_DISTANCE` ni 0.40 gacha ko'taring).
- [ ] **`?123` va `#+=`:** harf sahifasi bilan bir xil o'lcham va qatorlar soni; tugmalar harf kengligida; takrorlangan belgi yo'q.
- [ ] **Emoji va bufer** paneli plastinka ichida; bufer planshetda 2 ustun (to'ldirilgan bufer bilan tekshiring).
- [ ] **Tizim til almashtirgichi** (navigatsiya paneli yoki Ctrl+Space): ikkala o'zbek subtype'i yoqilgan bo'lsa Lotin ⇄ Kirill; bizning UZ tugmasi tizim subtype'ini ham o'zgartiradi. "Tillar" ekranidagi izoh va tugma subtype'lar yoqilmaganda ko'rinadi.
- [ ] **Aqlli bosish (debug):** flick tap statistikasiga kirmaydi (`onTapCommitted` chaqirilmaydi); 70, 86, 116dp tugmalarda bias bir xil nisbatda (birlik testlar: `KeyHitTesterBiasScaleTest`, `LanguageBiasTest`).

## So'z takliflari, inglizcha joylashuv, avto almashtirish (feat/suggestions, telefonda)

- [ ] **Joylashuv.** Ilovada "Yozish" kartasi: "Inglizcha QWERTY" ni tanlang. Klaviaturada oddiy QWERTY, `L` dan keyin `'`, `Ş Ç` tugmalari yo'q. "Yangi alifbo" ga qaytganda avval tanlangan terilma qaytadi.
- [ ] **Uzoq bosish (inglizcha).** `s` → `s ş ś`, `c` → `c ç ć`, `g` → `g ğ ģ`, `o` → `ō ô 9 ö`. Yangi harfga barmoqni surib tanlang.
- [ ] **To'ldirish.** `bug` yozing: panelda Bugun, Bugungi kabi 3 taklif. Bosing: so'z almashadi, probel qo'yiladi.
- [ ] **Keyingi so'z.** `men ` yozing: keyingi so'z takliflari. Takliflar sizga ma'qulmi (yangiliklar tili sezilarlimi)?
- [ ] **Avto almashtirish (yoniq).** `yaxshimisiz ` → `yaxşimisiz `. Panel chapida `«yaxshimisiz»`; bossangiz asl so'z qaytadi.
- [ ] **Backspace bilan qaytarish.** Almashgandan keyin darhol backspace: asl so'z (probelsiz) qaytadi, yana probel bosilsa almashmaydi. `.` bilan almashganda nuqta qoladi.
- [ ] **O'chiq holat.** "Avtomatik almashtirish" ni o'chiring: matn o'zgarmaydi, `yaxşimisiz` panelda turadi, bosilsa almashadi.
- [ ] **Tegilmaydigan so'zlar.** `cash`, `check`, `show`, `Chrome`, `WhatsApp` yozib probel bosing: o'zgarmaydi.
- [ ] **Qo'sh probel.** So'z almashgandan keyin tez ikkinchi probel: `. ` va keyingi harf katta.
- [ ] **Kursor so'z o'rtasida / matn tanlangan.** Hech narsa almashmaydi.
- [ ] **Standart.** Toza o'rnatishda takliflar yoniq; eski versiya ustiga yangilaganda (sozlama o'zgartirilmagan bo'lsa ham) o'chiq. O'chiq paytda "Avtomatik almashtirish" kaliti bosilmaydi va "Soʻz takliflarini yoqing" izohi chiqadi.
- [ ] **Ikki qatorli toolbar.** Yuqorida to'liq kenglikda 3 ta taklif, pastda emoji, `Ö Ğ ʼ`, bufer; yozganda ham, bo'sh paytda ham balandlik bir xil. Bo'sh yuqori qatorga bosilsa hech narsa yozilmaydi. Takliflar o'chirilsa yuqori qator yo'q. So'z ichida `ö`, `ğ` yozish qulaymi (o, g ni bosib turish)?
- [ ] **Maxfiy maydonlar.** Parol, email, URL, raqam: panel ham, almashtirish ham yo'q. Inkognito (Chrome): panel bor, lekin yozilgan yangi so'z keyin taklif qilinmaydi.
- [ ] **O'rganish.** O'zingizga xos so'zni 2-3 marta yozing, boshini yozing: taklifda chiqadi. "O'rganilgan so'zlarni tozalash" dan keyin chiqmaydi.
- [ ] **Tezlik.** Klaviatura birinchi ochilganda kechikish yo'q (takliflar bir lahza keyin paydo bo'lishi mumkin); tez yozganda qotish yo'q.
- [ ] **Biz haqimizda.** "Lug'at manbalari": UzCrawl, Uzbek News Dataset, Common Voice; havolalar ochiladi.
- [ ] **Planshet.** Tugmalar ustida plastinka kengligida takliflar qatori; bo'sh paytda balandlik o'zgarmaydi, bo'sh qatorga bosilsa hech narsa yozilmaydi; takliflar o'chiq bo'lsa qator yo'q. Probelda almashtirish va backspace bilan qaytarish ishlaydi.

