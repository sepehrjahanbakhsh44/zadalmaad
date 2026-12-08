#!/usr/bin/env python3
"""Build a searchable offline JSON archive from Leader.ir's official EPUB."""
import json
import re
import sys
import zipfile
import xml.etree.ElementTree as ET
from html.parser import HTMLParser
from pathlib import PurePosixPath

SOURCE = "https://www.leader.ir/fa/book/2/اجوبة‌الاستفتائات"
WANTED = {"matn", "answer", "subTitle", "innova", "alert", "alert-success", "inline-alert"}

class BlockParser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.active = []
        self.blocks = []
    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        classes = set((attrs.get("class") or "").split())
        if classes & WANTED:
            self.active.append([tag, 1, []])
        elif self.active:
            self.active[-1][1] += 1
        if tag == "br" and self.active:
            self.active[-1][2].append(" ")
    def handle_startendtag(self, tag, attrs):
        if tag == "br" and self.active:
            self.active[-1][2].append(" ")
    def handle_data(self, data):
        if self.active:
            self.active[-1][2].append(data)
    def handle_endtag(self, tag):
        if not self.active:
            return
        # The EPUB uses simple, well-formed XHTML blocks. Decrease nesting depth.
        self.active[-1][1] -= 1
        if self.active[-1][1] <= 0:
            _, _, parts = self.active.pop()
            text = re.sub(r"[\t\r\n ]+", " ", "".join(parts)).strip()
            if text:
                self.blocks.append(text)

def local(tag):
    return tag.rsplit("}", 1)[-1]

def page_text(zf, href):
    if not href:
        return ""
    name = str(PurePosixPath("OEBPS") / href.split("#", 1)[0])
    try:
        raw = zf.read(name).decode("utf-8-sig")
    except KeyError:
        return ""
    parser = BlockParser()
    parser.feed(raw)
    parser.close()
    return "\n\n".join(parser.blocks)

def main():
    if len(sys.argv) != 3:
        raise SystemExit("usage: build_offline_fiqh.py input.epub output.json")
    with zipfile.ZipFile(sys.argv[1]) as zf:
        ncx = ET.fromstring(zf.read("OEBPS/book.ncx"))
        navmap = next((e for e in ncx.iter() if local(e.tag) == "navMap"), None)
        if navmap is None:
            raise SystemExit("EPUB navigation map not found")
        chapters = []
        current = None
        page_refs = set()
        def visit(node, depth):
            nonlocal current
            label = ""
            href = ""
            for child in node:
                kind = local(child.tag)
                if kind == "navLabel":
                    label = " ".join("".join(child.itertext()).split())
                elif kind == "content":
                    href = child.attrib.get("src", "")
            if not label or label == "Log":
                return
            content = page_text(zf, href)
            if href:
                page_refs.add(href.split("#", 1)[0])
            if depth == 0:
                current = {"title": label, "topics": []}
                chapters.append(current)
                if content:
                    current["topics"].append({"title": label, "content": content})
            elif current is not None:
                current["topics"].append({"title": label, "content": content})
            for child in node:
                if local(child.tag) == "navPoint":
                    visit(child, depth + 1)
        for node in navmap:
            if local(node.tag) == "navPoint":
                visit(node, 0)
    if len(chapters) < 50:
        raise SystemExit("Unexpectedly incomplete EPUB navigation: " + str(len(chapters)))
    topic_count = sum(len(c["topics"]) for c in chapters)
    text_count = sum(bool(t["content"]) for c in chapters for t in c["topics"])
    char_count = sum(len(t["content"]) for c in chapters for t in c["topics"])
    if text_count < 150 or char_count < 500000:
        raise SystemExit(f"Incomplete EPUB extraction: {text_count} content entries, {char_count} chars")
    result = {
        "source": SOURCE,
        "bookTitle": "اجوبة‌الاستفتائات",
        "publisher": "Leader.ir",
        "language": "fa",
        "chapters": chapters,
        "stats": {"chapters": len(chapters), "topics": topic_count,
                  "contentEntries": text_count, "sourcePages": len(page_refs),
                  "characters": char_count}
    }
    with open(sys.argv[2], "w", encoding="utf-8") as out:
        json.dump(result, out, ensure_ascii=False, separators=(",", ":"))
    print(json.dumps(result["stats"], ensure_ascii=False))

if __name__ == "__main__":
    main()
