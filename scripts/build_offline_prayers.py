import json, re, urllib.request, time
URL = "https://raw.githubusercontent.com/aminpaydar/Mafatih/master/mafatih-server/chapters.json"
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
    ("دعای فرج", "دعای فرج"),
    ("دعای توسل", "دعای توسل"),
    ("دعای کمیل", "دعای کمیل"),
    ("دعای عهد", "دعای عهد"),
    ("مناجات شعبانیه", "مناجات ائمه (ع) در ماه شعبان و مناجات شعبانیه"),
    ("زیارت عاشورا", "متن زیارت عاشورای معروفه"),
    ("زیارت امین‌الله", "زیارت دوم ( امین الله)"),
    ("زیارت وارث", "زیارت هفتم(وارث)"),
    ("زیارت جامعه کبیره", "زیارت جامعه کبیره"),
]
articles = {}
def walk(node):
    if isinstance(node, list):
        for item in node: walk(item)
    elif isinstance(node, dict):
        title = node.get("title")
        if title and isinstance(node.get("items"), list):
            norm = re.sub(r"\s+", " ", title).strip()
            articles.setdefault(norm, node)
        for value in node.values():
            if isinstance(value, (dict, list)): walk(value)
walk(source)

def clean(value):
    return re.sub(r"\s+", " ", str(value or "")).strip()

out = []
for display, source_title in targets:
    article = articles.get(re.sub(r"\s+", " ", source_title).strip())
    if not article:
        raise SystemExit("Missing Mafatih article: " + source_title)
    lines, pending = [], []
    for item in article["items"]:
        kind, content = item.get("type"), clean(item.get("content"))
        if kind == "Text" and content:
            pending.append(content)
        elif kind == "Translate":
            arabic = clean(" ".join(pending))
            persian = content
            pending = []
            if arabic:
                arabic = re.sub(r"^بِسْمِ\s+اللَّهِ\s+الرَّحْمَٰنِ\s+الرَّحِيمِ\s*", "", arabic)
                lines.append({"ar": arabic, "fa": persian})
    if pending:
        arabic = clean(" ".join(pending))
        if arabic:
            lines.append({"ar": arabic, "fa": ""})
    translated = sum(1 for line in lines if line["fa"])
    if len(lines) < 3 or translated < 2:
        raise SystemExit(f"Incomplete extracted prayer {display}: {len(lines)} lines, {translated} translations")
    out.append({"title": display, "lines": lines, "source_title": source_title})
with open("app/src/main/assets/prayers_offline.json", "w", encoding="utf-8") as file:
    json.dump({"prayers": out}, file, ensure_ascii=False, separators=(",", ":"))
print("Bundled full Mafatih texts:", [(p["title"], len(p["lines"])) for p in out])
