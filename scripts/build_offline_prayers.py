import json, re, urllib.request, time

URL = "https://raw.githubusercontent.com/aminpaydar/Mafatih/master/mafatih-server/chapters.json"
LICENSE_URL = "https://raw.githubusercontent.com/aminpaydar/Mafatih/master/LICENSE"
REPOSITORY_URL = "https://github.com/aminpaydar/Mafatih/blob/master/mafatih-server/chapters.json"
req = urllib.request.Request(URL, headers={"User-Agent":"ZadAlMaad-offline-library/1.0"})
for attempt in range(5):
    try:
        with urllib.request.urlopen(req, timeout=60) as response:
            source = json.loads(response.read().decode("utf-8"))
        break
    except Exception:
        if attempt == 4: raise
        time.sleep(2 + attempt * 2)

targets = [
    ("دعای فرج (بلدالأمین)", "دعای فرج", "مفاتیح الجنان؛ باب اول، فصل هفتم؛ نقل از بلدالأمین", "https://persianquran.com/dua/mafatih/48/"),
    ("دعای فرج امام زمان (ع)؛ إلهی عَظُمَ البلاء", "دعای فرج امام زمان (ع)", "مفاتیح الجنان؛ باب اول، فصل هفتم؛ نقل از بلدالأمین", "https://persianquran.com/dua/mafatih/56/"),
    ("دعای سلامتی امام زمان (ع)", "اعمال مخصوصه شب بیست و سوم", "مفاتیح الجنان؛ اعمال مخصوصه شب بیست و سوم ماه رمضان؛ عبارت جایگزین «فلان بن فلان» مطابق متن مؤلف", "https://persianquran.com/dua/mafatih/164/"),
    ("دعای توسل", "دعای توسل", "مفاتیح الجنان؛ باب اول، فصل هفتم", REPOSITORY_URL),
    ("دعای کمیل", "دعای کمیل", "مفاتیح الجنان؛ باب اول، فصل ششم؛ نقل از مصباح المتهجد", REPOSITORY_URL),
    ("دعای عهد", "دعای عهد", "مفاتیح الجنان؛ ادعیه", REPOSITORY_URL),
    ("مناجات شعبانیه", "مناجات ائمه (ع) در ماه شعبان و مناجات شعبانیه", "مفاتیح الجنان؛ اعمال ماه شعبان", REPOSITORY_URL),
    ("زیارت عاشورا", "متن زیارت عاشورای معروفه", "مفاتیح الجنان؛ باب زیارات", REPOSITORY_URL),
    ("زیارت امین‌الله", "زیارت دوم ( امین الله)", "مفاتیح الجنان؛ زیارات مطلقه امیرالمؤمنین (ع)", REPOSITORY_URL),
    ("زیارت وارث", "زیارت هفتم(وارث)", "مفاتیح الجنان؛ زیارات امام حسین (ع)", REPOSITORY_URL),
    ("زیارت جامعه کبیره", "زیارت جامعه کبیره", "مفاتیح الجنان؛ زیارات جامعه", REPOSITORY_URL),
    ("دعای صباح", "دعای صباح", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای عشرات", "دعای عشرات", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای سمات", "دعای سمات", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای مشلول", "دعای مشلول", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای یستشیر", "دعای یستشیر", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای مجیر", "دعای مجیر", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای عدیله", "دعای عدیله", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای جوشن کبیر", "دعای جوشن کبیر", "مفاتیح الجنان؛ اعمال شب‌های قدر", REPOSITORY_URL),
    ("دعای جوشن صغیر", "دعای جوشن صغیر", "مفاتیح الجنان؛ باب اول، فصل ششم", REPOSITORY_URL),
    ("دعای افتتاح", "دعای افتتاح", "مفاتیح الجنان؛ اعمال شب‌های ماه رمضان", REPOSITORY_URL),
    ("دعای ابوحمزه ثمالی", "ابوحمزه ثمالی", "مفاتیح الجنان؛ اعمال سحرهای ماه رمضان", REPOSITORY_URL),
    ("دعای سحر", "دعای سحر معروف", "مفاتیح الجنان؛ اعمال سحرهای ماه رمضان", REPOSITORY_URL),
    ("مناجات توبه‌کنندگان", "مناجات اول: راز و نیاز توبه کنندگان", "مفاتیح الجنان؛ مناجات خمس عشر", REPOSITORY_URL),
    ("مناجات دلدادگان", "مناجات پنجم: راز و نیاز دلدادگان", "مفاتیح الجنان؛ مناجات خمس عشر", REPOSITORY_URL),
    ("مناجات شاکران", "مناجات ششم: راز و نیاز شاکران", "مفاتیح الجنان؛ مناجات خمس عشر", REPOSITORY_URL),
    ("مناجات توسل‌جویان", "مناجات دهم: راز و نیاز توسل جویان", "مفاتیح الجنان؛ مناجات خمس عشر", REPOSITORY_URL),
    ("زیارت پیامبر (ص) در روز شنبه", "زیارت حضرت رسول (ص) در روز شنبه", "مفاتیح الجنان؛ زیارات ایام هفته", REPOSITORY_URL),
    ("زیارت حضرت زهرا (س) در روز یکشنبه", "زیارت حضرت زهرا (س) در روز یکشنبه", "مفاتیح الجنان؛ زیارات ایام هفته", REPOSITORY_URL),
    ("زیارت امام حسن (ع) در روز دوشنبه", "زیارت امام حسن (ع) در روز دوشنبه", "مفاتیح الجنان؛ زیارات ایام هفته", REPOSITORY_URL),
    ("زیارت امام حسین (ع) در روز دوشنبه", "زیارت امام حسین (ع) در روز دوشنبه", "مفاتیح الجنان؛ زیارات ایام هفته", REPOSITORY_URL),
    ("زیارت امام زمان (ع) در روز جمعه", "زیارت امام زمان (ع) در روز جمعه", "مفاتیح الجنان؛ زیارات ایام هفته", REPOSITORY_URL),
    ("زیارت روز غدیر", "زیارت روز غدیر", "مفاتیح الجنان؛ اعمال روز عید غدیر", REPOSITORY_URL),
    ("زیارت رجبیه", "زیارت رجبیه (الحمد الله الذی اشهدنا)", "مفاتیح الجنان؛ اعمال ماه رجب", REPOSITORY_URL),
]

articles = {}
def normalize_title(value):
    return re.sub(r"\s+", " ", str(value or "")).strip()

def walk(node):
    if isinstance(node, list):
        for item in node: walk(item)
    elif isinstance(node, dict):
        title = node.get("title")
        if title and isinstance(node.get("items"), list):
            articles.setdefault(normalize_title(title), node)
        for value in node.values():
            if isinstance(value, (dict, list)): walk(value)
walk(source)

def clean(value):
    return re.sub(r"\s+", " ", str(value or "")).strip()

out = []
for display, source_title, source_label, source_url in targets:
    article = articles.get(normalize_title(source_title))
    if not article:
        raise SystemExit("Missing Mafatih article: " + source_title)
    lines, pending = [], []
    source_items = article["items"]
    if source_title == "اعمال مخصوصه شب بیست و سوم":
        # The Imam-safety supplication ends after the explicit al-Hujjah replacement.
        # The following "Ya Mudabbir al-umur" is a separate invocation, not part of it.
        source_items = source_items[:10]
    for item in source_items:
        kind, content = item.get("type"), clean(item.get("content"))
        if kind == "Text" and content:
            pending.append(content)
        elif kind == "Translate":
            arabic = clean(" ".join(pending))
            persian = content
            pending = []
            if arabic and persian:
                arabic = re.sub(r"^بِسْمِ\s+اللَّهِ\s+الرَّحْمَٰنِ\s+الرَّحِيمِ\s*", "", arabic)
                lines.append({"ar": arabic, "fa": persian})
    if pending:
        # Keep any final Arabic-only segment only when it is a meaningful part of the text.
        arabic = clean(" ".join(pending))
        if arabic and len(arabic) > 24:
            lines.append({"ar": arabic, "fa": ""})

    # Mafatih gives the nightly Imam-safety supplication in two consecutive parts:
    # the placeholder "فلان بن فلان", followed by the explicit replacement.
    # Join them and remove the placeholder so the displayed invocation is complete.
    if source_title == "اعمال مخصوصه شب بیست و سوم":
        placeholder_pattern = r"ف[\u064B-\u065F\u0670]*ل[\u064B-\u065F\u0670]*ا[\u064B-\u065F\u0670]*ن[\u064B-\u065F\u0670]*\s+ب[\u064B-\u065F\u0670]*ن[\u064B-\u065F\u0670]*\s+ف[\u064B-\u065F\u0670]*ل[\u064B-\u065F\u0670]*ا[\u064B-\u065F\u0670]*ن[\u064B-\u065F\u0670]*"
        for index, line in enumerate(lines):
            if re.search(placeholder_pattern, line["ar"]) and index + 1 < len(lines):
                following = lines[index + 1]
                line["ar"] = clean(re.sub(placeholder_pattern, "", line["ar"], count=1) + " " + following["ar"])
                line["fa"] = clean(line["fa"].replace("فلان بن فلان", "") + " " + following["fa"])
                del lines[index + 1]
                break

    arabic_chars = sum(len(line["ar"]) for line in lines)
    persian_chars = sum(len(line["fa"]) for line in lines)
    translated = sum(1 for line in lines if line["fa"])
    if len(lines) < 1 or translated < 1 or arabic_chars < 100 or persian_chars < 80:
        raise SystemExit(f"Incomplete extraction {display}: lines={len(lines)}, Arabic={arabic_chars}, Persian={persian_chars}")
    out.append({
        "title": display,
        "category": "زیارت" if display.startswith("زیارت") else ("مناجات" if display.startswith("مناجات") else "دعا"),
        "lines": lines,
        "source": source_label,
        "source_title": source_title,
        "source_url": source_url
    })

with open("app/src/main/assets/prayers_offline.json", "w", encoding="utf-8") as file:
    json.dump({"prayers": out}, file, ensure_ascii=False, separators=(",", ":"))
print("Bundled Mafatih entries:", len(out), [(p["title"], len(p["lines"])) for p in out])
