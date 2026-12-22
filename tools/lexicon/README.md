# tools/lexicon

So'z takliflari va avtomatik almashtirish lug'ati (`../../SUGGESTIONS_PLAN.md`). Ilovaga faqat
natija kiradi: `android/app/src/main/assets/lexicon/uz.bin`.

## Manbalar

| Manba | Litsenziya | Nima olinadi |
| --- | --- | --- |
| [tahrirchi/uz-crawl](https://huggingface.co/datasets/tahrirchi/uz-crawl) | Apache-2.0 | `telegram_blogs`, `news` shard 00002 va 00004 |
| [MLDataScientist/Uzbek_news_dataset](https://huggingface.co/datasets/MLDataScientist/Uzbek_news_dataset) (Kuriyozov va boshq.) | CC BY 4.0 | 3 ta shard |
| [Mozilla Common Voice](https://github.com/common-voice/common-voice) uz gaplari | CC0 | `../adaptive_touch_sim/out/tokens.txt` |

## Yuklab olish (taxminan 1.1 GB, git'ga kirmaydi)

```bash
cd tools/lexicon/data && mkdir -p uz-crawl uz-news
for f in telegram_blogs-00000-of-00001 news-00002-of-00007 news-00004-of-00007; do curl -fL -o uz-crawl/$f.parquet https://huggingface.co/datasets/tahrirchi/uz-crawl/resolve/main/data/$f.parquet; done
for i in 0 1 2; do curl -fL -o uz-news/train-0000$i-of-00003.parquet https://huggingface.co/datasets/MLDataScientist/Uzbek_news_dataset/resolve/main/data/train-0000$i-of-00003.parquet; done
```

Common Voice tokenlari: `../adaptive_touch_sim/README.md`, `build_lexicon.py`.

## Yasash

```bash
python3 -m venv tools/lexicon/data/venv && tools/lexicon/data/venv/bin/pip install pyarrow numpy
```

```bash
tools/lexicon/data/venv/bin/python tools/lexicon/build.py
```

Vaqtincha `data/tokens/` ga bir necha GB yozadi va oxirida o'chiradi. `REPORT.md` ni har safar
qayta yozadi.
