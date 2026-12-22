# 1-bosqich natijasi (simulyator)

Manba: Common Voice o'zbek jumlalari (CC0), 148 360 jumla, 969 464 so'z, yangi alifboga o'tkazilgan
(`prep.py`). Korpus 3 ga bo'lingan: lug'at (50%), foydalanuvchi o'quvi (25%), sinov (25%).
Sinov har katakda 10 000 so'z. Qayta ishlatish: `python3 prep.py && python3 sim.py table`.

Tanlangan konstantalar: LAMBDA 2, SIGMA 0.20, MAX_LANG_SHIFT 0.25, HARD_LIMIT 0.30, N_MIN 3, K 4,
boshlang'ich lug'at 12 000 so'z, massasi 20 000 so'z-ekvivalent.

Taxminlar: teginish Gauss (sx tugma kengligida, sy = 0.18 qator balandligida), barmoq pastroq
bosadi (0.10) va chetdagi tugmalarni markazga tomon bosadi (TouchTuning shuni qoplaydi);
foydalanuvchi xatolarini tuzatib yozadi (model niyat qilingan so'zdan o'qiydi, haqiqatda yozilgan
prefiks bilan bashorat qilinadi); toolbar harflari (ö ğ ʼ) aniq teginiladi.
