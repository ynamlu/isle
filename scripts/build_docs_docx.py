#!/usr/bin/env python3
"""Build Word (.docx) documents from the Markdown sources in docs/markdown.

Each document gets a full-bleed brand cover, a table of contents with page
numbers, a running header and page-numbered footer, styled tables, code
blocks and figures.

Usage:
  python3 scripts/build_docs_docx.py            # build every document
  python3 scripts/build_docs_docx.py 测试报告    # build one document by key

Requires: python-docx, Pillow, pypdf (for TOC page numbers), Google Chrome
(for covers and SVG rasterisation) and the WPS command line (for the
docx -> pdf pass used to compute TOC page numbers).
"""

from __future__ import annotations

import html
import re
import subprocess
from dataclasses import dataclass, field
from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING, WD_TAB_ALIGNMENT, WD_TAB_LEADER
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / "tmp" / "docbuild"
CHROME = Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
WPS = Path("/Applications/wpsoffice.app/Contents/MacOS/wpscli")

INK = RGBColor(0x1A, 0x24, 0x2C)
MUTED = RGBColor(0x5B, 0x6B, 0x73)
ACCENT = RGBColor(0x0E, 0x6B, 0x66)
ACCENT_LIGHT = "E7F2EF"
RULE = "D7E2E4"

DOCS = [
    {
        "key": "作品介绍",
        "src": "docs/markdown/作品介绍.md",
        "out": "docs/word/作品介绍.docx",
    },
    {
        "key": "需求分析",
        "src": "docs/markdown/需求分析.md",
        "out": "docs/word/需求分析.docx",
    },
    {
        "key": "技术文档",
        "src": "docs/markdown/技术文档.md",
        "out": "docs/word/技术文档-心屿.docx",
    },
    {
        "key": "用户使用说明书",
        "src": "docs/markdown/用户使用说明书.md",
        "out": "docs/word/用户使用说明书.docx",
    },
    {
        "key": "测试报告",
        "src": "docs/markdown/测试报告.md",
        "out": "docs/word/测试报告.docx",
    },
    {
        "key": "开发与AI协同全记录",
        "src": "docs/markdown/开发与AI协同全记录.md",
        "out": "docs/word/开发与AI协同全记录.docx",
    },
]


# --------------------------------------------------------------------------- #
# small utilities
# --------------------------------------------------------------------------- #

def run_quiet(cmd: list[str], timeout: int = 180) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)


def set_cell_fill(cell, hex_color: str) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), hex_color)
    tc_pr.append(shd)


def set_table_borders(table, color: str = RULE, size: int = 4) -> None:
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        el = OxmlElement(f"w:{edge}")
        el.set(qn("w:val"), "single")
        el.set(qn("w:sz"), str(size))
        el.set(qn("w:space"), "0")
        el.set(qn("w:color"), color)
        borders.append(el)
    tbl_pr.append(borders)


def remove_table_borders(table) -> None:
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        el = OxmlElement(f"w:{edge}")
        el.set(qn("w:val"), "nil")
        borders.append(el)
    tbl_pr.append(borders)


def shade_paragraph(paragraph, fill: str) -> None:
    p_pr = paragraph._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    p_pr.append(shd)


def paragraph_border_left(paragraph, color: str, size: int = 18, space: int = 8) -> None:
    p_pr = paragraph._p.get_or_add_pPr()
    p_bdr = OxmlElement("w:pBdr")
    left = OxmlElement("w:left")
    left.set(qn("w:val"), "single")
    left.set(qn("w:sz"), str(size))
    left.set(qn("w:space"), str(space))
    left.set(qn("w:color"), color)
    p_bdr.append(left)
    p_pr.append(p_bdr)


def paragraph_border_bottom(paragraph, color: str, size: int = 6, space: int = 4) -> None:
    p_pr = paragraph._p.get_or_add_pPr()
    p_bdr = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), str(size))
    bottom.set(qn("w:space"), str(space))
    bottom.set(qn("w:color"), color)
    p_bdr.append(bottom)
    p_pr.append(p_bdr)


def add_field(paragraph, instruction: str, placeholder: str = "1") -> None:
    begin_run = paragraph.add_run()
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    begin_run._r.append(begin)

    instr_run = paragraph.add_run()
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = f" {instruction} "
    instr_run._r.append(instr)

    sep_run = paragraph.add_run()
    sep = OxmlElement("w:fldChar")
    sep.set(qn("w:fldCharType"), "separate")
    sep_run._r.append(sep)

    paragraph.add_run(placeholder)

    end_run = paragraph.add_run()
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    end_run._r.append(end)


def add_hyperlink(paragraph, url: str, text: str, font_size: float = 10.5) -> None:
    part = paragraph.part
    rel_id = part.relate_to(
        url,
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink",
        is_external=True,
    )
    hyperlink = OxmlElement("w:hyperlink")
    hyperlink.set(qn("r:id"), rel_id)
    new_run = OxmlElement("w:r")
    r_pr = OxmlElement("w:rPr")
    color = OxmlElement("w:color")
    color.set(qn("w:val"), "0E6B66")
    underline = OxmlElement("w:u")
    underline.set(qn("w:val"), "single")
    r_pr.append(color)
    r_pr.append(underline)
    new_run.append(r_pr)
    t = OxmlElement("w:t")
    t.text = text
    new_run.append(t)
    hyperlink.append(new_run)
    paragraph._p.append(hyperlink)


# --------------------------------------------------------------------------- #
# markdown model
# --------------------------------------------------------------------------- #

@dataclass
class Block:
    kind: str
    text: str = ""
    level: int = 0
    rows: list[list[str]] = field(default_factory=list)
    lang: str = ""
    images: list[tuple[str, str]] = field(default_factory=list)
    ordered: bool = False
    index: int = 0


IMAGE_RE = re.compile(r"!\[([^\]]*)\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
HTML_IMG_RE = re.compile(r"<img[^>]*src=\"([^\"]+)\"[^>]*>", re.I)
PAGE_BREAK_RE = re.compile(r"<div[^>]*page-break[^>]*>\s*</div>", re.I)
TAG_RE = re.compile(r"<[^>]+>")


def parse_front_matter(text: str) -> tuple[dict[str, str], str]:
    if not text.startswith("---"):
        return {}, text
    end = text.find("\n---", 3)
    if end == -1:
        return {}, text
    block = text[3:end].strip().splitlines()
    meta: dict[str, str] = {}
    for line in block:
        if ":" in line:
            k, v = line.split(":", 1)
            meta[k.strip()] = v.strip()
    return meta, text[end + 4:]


def split_row(line: str) -> list[str]:
    line = line.strip()
    if line.startswith("|"):
        line = line[1:]
    if line.endswith("|"):
        line = line[:-1]
    return [cell.strip() for cell in line.split("|")]


def is_separator_row(line: str) -> bool:
    cells = split_row(line)
    return bool(cells) and all(re.fullmatch(r":?-{2,}:?", c.strip()) for c in cells)


def parse_markdown(text: str) -> list[Block]:
    lines = text.replace("\r\n", "\n").split("\n")
    blocks: list[Block] = []
    i = 0
    ordered_counter: dict[int, int] = {}

    while i < len(lines):
        raw = lines[i]
        line = raw.strip()

        if not line:
            i += 1
            continue

        if PAGE_BREAK_RE.search(line):
            blocks.append(Block("pagebreak"))
            i += 1
            continue

        fence = re.match(r"^```(\w*)\s*$", line)
        if fence:
            lang = fence.group(1)
            i += 1
            code_lines = []
            while i < len(lines) and not lines[i].strip().startswith("```"):
                code_lines.append(lines[i])
                i += 1
            i += 1
            blocks.append(Block("code", text="\n".join(code_lines), lang=lang))
            continue

        heading = re.match(r"^(#{1,6})\s+(.*)$", line)
        if heading:
            blocks.append(Block("heading", text=heading.group(2).strip(), level=len(heading.group(1))))
            i += 1
            continue

        if re.fullmatch(r"(-{3,}|\*{3,}|_{3,})", line):
            blocks.append(Block("hr"))
            i += 1
            continue

        if line.startswith(">"):
            quote_lines = []
            while i < len(lines) and lines[i].strip().startswith(">"):
                quote_lines.append(lines[i].strip()[1:].strip())
                i += 1
            blocks.append(Block("quote", text=" ".join(q for q in quote_lines if q)))
            continue

        if line.startswith("|") and i + 1 < len(lines) and is_separator_row(lines[i + 1]):
            header = split_row(line)
            i += 2
            rows = [header]
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(split_row(lines[i]))
                i += 1
            blocks.append(Block("table", rows=rows))
            continue

        bullet = re.match(r"^(\s*)([-*+]|\d+\.)\s+(.*)$", raw)
        if bullet:
            indent = len(bullet.group(1))
            level = min(2, indent // 2)
            ordered = bullet.group(2).endswith(".")
            if ordered:
                ordered_counter[level] = ordered_counter.get(level, 0) + 1
                index = ordered_counter[level]
                for deeper in [k for k in ordered_counter if k > level]:
                    ordered_counter.pop(deeper, None)
            else:
                index = 0
                ordered_counter.pop(level, None)
            blocks.append(
                Block("list", text=bullet.group(3).strip(), level=level, ordered=ordered, index=index)
            )
            i += 1
            continue

        # paragraph or image group
        para_lines = []
        while i < len(lines):
            probe = lines[i].strip()
            if not probe:
                break
            if re.match(r"^(#{1,6})\s", probe) or probe.startswith("```") or probe.startswith("|") or probe.startswith(">"):
                break
            if re.match(r"^(\s*)([-*+]|\d+\.)\s+", lines[i]):
                break
            if PAGE_BREAK_RE.search(probe):
                break
            para_lines.append(probe)
            i += 1
        text_block = " ".join(para_lines)

        images = [(m.group(1), m.group(2)) for m in IMAGE_RE.finditer(text_block)]
        images += [(alt or "图", src) for alt, src in
                   [(None, m.group(1)) for m in HTML_IMG_RE.finditer(text_block)]]
        if images:
            stripped = IMAGE_RE.sub("", text_block)
            stripped = HTML_IMG_RE.sub("", stripped)
            stripped = TAG_RE.sub("", stripped).strip()
            if stripped:
                blocks.append(Block("paragraph", text=stripped))
            blocks.append(Block("images", images=images))
        else:
            blocks.append(Block("paragraph", text=text_block))

    return blocks


EMOJI_RE = re.compile(
    "[\U0001F300-\U0001FAFF\U00002600-\U000027BF\U0001F000-\U0001F2FF"
    "\U0000FE0F\U0000200D]+"
)


def clean_heading(text: str) -> str:
    text = text.replace("**", "").replace("`", "")
    text = EMOJI_RE.sub("", text)
    return re.sub(r"\s+", " ", text).strip()


def inline_text(md: str) -> str:
    text = TAG_RE.sub("", md)
    text = text.replace("&nbsp;", " ")
    return html.unescape(text)


# --------------------------------------------------------------------------- #
# styling
# --------------------------------------------------------------------------- #

def set_east_asian(style_or_run, latin: str, east: str, size: float | None = None,
                   bold: bool | None = None, color: RGBColor | None = None) -> None:
    font = style_or_run.font
    font.name = latin
    if size is not None:
        font.size = Pt(size)
    if bold is not None:
        font.bold = bold
    if color is not None:
        font.color.rgb = color
    r_pr = style_or_run.element.get_or_add_rPr()
    r_fonts = r_pr.find(qn("w:rFonts"))
    if r_fonts is None:
        r_fonts = OxmlElement("w:rFonts")
        r_pr.append(r_fonts)
    r_fonts.set(qn("w:ascii"), latin)
    r_fonts.set(qn("w:hAnsi"), latin)
    r_fonts.set(qn("w:eastAsia"), east)


def configure_styles(doc: Document) -> None:
    normal = doc.styles["Normal"]
    set_east_asian(normal, "Times New Roman", "宋体", 10.5, color=INK)
    normal.paragraph_format.line_spacing = 1.5
    normal.paragraph_format.space_after = Pt(5)
    normal.paragraph_format.space_before = Pt(0)

    heading_specs = {
        "Heading 1": (18, 20, 10, ACCENT, "黑体"),
        "Heading 2": (14, 16, 7, INK, "黑体"),
        "Heading 3": (11.5, 13, 5, ACCENT, "黑体"),
    }
    header_style = doc.styles["Header"]
    header_style.paragraph_format.tab_stops.clear_all()
    for name, (size, before, after, color, east) in heading_specs.items():
        style = doc.styles[name]
        set_east_asian(style, "Times New Roman", east, size, bold=True, color=color)
        style.paragraph_format.space_before = Pt(before)
        style.paragraph_format.space_after = Pt(after)
        style.paragraph_format.keep_with_next = True
        style.paragraph_format.line_spacing = 1.25
    doc.styles["Heading 1"].paragraph_format.page_break_before = False
    doc.styles["Heading 1"].paragraph_format.space_before = Pt(26)


# --------------------------------------------------------------------------- #
# cover + assets
# --------------------------------------------------------------------------- #

COVER_HTML = """<!doctype html>
<html><head><meta charset="utf-8"><style>
*{{margin:0;padding:0;box-sizing:border-box}}
body{{width:794px;height:1123px;font-family:"PingFang SC","Hiragino Sans GB",sans-serif;
background:radial-gradient(760px 560px at 88% 2%,rgba(58,196,197,.30),transparent 62%),
radial-gradient(700px 560px at 2% 96%,rgba(92,116,214,.22),transparent 66%),
linear-gradient(158deg,#071B33 0%,#05162A 44%,#072537 78%,#082C3E 100%);
color:#EAF3FB;position:relative;overflow:hidden}}
.grid{{position:absolute;inset:0;background-image:linear-gradient(to right,rgba(160,214,236,.06) 1px,transparent 1px),linear-gradient(to bottom,rgba(160,214,236,.06) 1px,transparent 1px);background-size:64px 64px;mask-image:radial-gradient(120% 80% at 70% 30%,#000 20%,transparent 78%)}}
.r{{position:absolute;border-radius:50%;border:1px solid rgba(126,226,214,.14)}}
.r1{{width:820px;height:820px;right:-300px;top:-430px}}
.r2{{width:1040px;height:1040px;right:-420px;top:-540px;border-color:rgba(126,226,214,.09)}}
.wrap{{position:relative;padding:86px 78px;height:100%;display:flex;flex-direction:column}}
.brand{{display:flex;align-items:center;gap:16px}}
.brand img{{width:54px;height:54px;border-radius:15px;box-shadow:0 10px 26px rgba(0,0,0,.45)}}
.brand b{{font-size:24px;letter-spacing:.18em}}
.brand small{{display:block;font-size:9.5px;letter-spacing:.34em;color:rgba(190,222,238,.6);margin-top:5px}}
.mid{{margin-top:190px}}
.kicker{{font-size:12px;letter-spacing:.32em;color:#7FE3D2}}
h1{{font-size:50px;font-weight:700;letter-spacing:.06em;margin-top:26px;line-height:1.25}}
h1 span{{font-size:26px;font-weight:400;color:rgba(200,232,244,.6);margin-left:12px;letter-spacing:.1em}}
.rule{{width:64px;height:3px;background:linear-gradient(90deg,#6FE6CE,rgba(111,230,206,0));margin:30px 0 26px;border-radius:3px}}
.sub{{font-size:32px;font-weight:600;letter-spacing:.28em;color:#F2FAFD}}
.meta{{margin-top:22px;font-size:12px;letter-spacing:.16em;color:rgba(170,205,222,.62)}}
.bottom{{margin-top:auto}}
.bottom .line{{height:1px;background:linear-gradient(90deg,rgba(127,227,210,.45),rgba(127,227,210,0));margin-bottom:20px}}
.bottom p{{font-size:14px;letter-spacing:.1em;color:rgba(214,236,245,.78)}}
.bottom small{{display:block;margin-top:10px;font-size:9px;letter-spacing:.3em;color:rgba(150,195,215,.45)}}
</style></head><body>
<div class="grid"></div><div class="r r2"></div><div class="r r1"></div>
<div class="wrap">
  <div class="brand"><img src="{icon}"><div><b>心屿</b><small>ISLE · EMOTIONAL SUPPORT</small></div></div>
  <div class="mid">
    <div class="kicker">参 赛 文 档</div>
    <h1>{title}</h1>
    <div class="rule"></div>
    <div class="sub">{subtitle}</div>
    <div class="meta">{date} · v{version}</div>
  </div>
  <div class="bottom">
    <div class="line"></div>
    <p>一座会记住你的心灵小岛</p>
    <small>NATIVE ANDROID · EMOTIONAL SUPPORT</small>
  </div>
</div>
</body></html>
"""


def build_cover(meta: dict[str, str], build_dir: Path) -> Path:
    key = meta.get("subtitle", "doc")
    png = build_dir / f"cover-{key}.png"
    out = build_dir / f"cover-{key}.jpg"
    icon = (ROOT / "docs" / "心屿-新图标.png").resolve()
    html_text = COVER_HTML.format(
        icon=icon.as_uri(),
        title=html.escape(meta.get("title", "心屿（Isle）")),
        subtitle=html.escape(meta.get("subtitle", "")),
        version=html.escape(meta.get("version", "").lstrip("v")),
        date=html.escape(meta.get("date", "")),
    )
    html_path = build_dir / f"cover-{key}.html"
    html_path.write_text(html_text, encoding="utf-8")
    run_quiet([
        str(CHROME), "--headless=new", "--disable-gpu", "--hide-scrollbars",
        "--force-device-scale-factor=2", "--window-size=794,1123",
        f"--screenshot={png}", html_path.as_uri(),
    ])
    with Image.open(png) as img:
        img.convert("RGB").save(out, "JPEG", quality=92, optimize=True)
    return out


def compress_image(path: Path, build_dir: Path) -> Path:
    out = build_dir / (path.stem + "-print.jpg")
    if out.exists() and out.stat().st_mtime >= path.stat().st_mtime:
        return out
    with Image.open(path) as img:
        img = img.convert("RGB")
        if img.width > 1400:
            ratio = 1400 / img.width
            img = img.resize((1400, int(img.height * ratio)), Image.LANCZOS)
        img.save(out, "JPEG", quality=88, optimize=True)
    return out


def svg_to_png(svg: Path, build_dir: Path) -> Path:
    out = build_dir / (svg.stem + ".png")
    if out.exists() and out.stat().st_mtime >= svg.stat().st_mtime:
        return out
    head = svg.read_text(encoding="utf-8", errors="ignore")[:800]
    w = re.search(r'width="([\d.]+)"', head)
    h = re.search(r'height="([\d.]+)"', head)
    if not (w and h):
        vb = re.search(r'viewBox="([\d.]+) ([\d.]+) ([\d.]+) ([\d.]+)"', head)
        w, h = (vb.group(3), vb.group(4)) if vb else (1200, 700)
    width, height = float(w.group(1) if hasattr(w, "group") else w), float(h.group(1) if hasattr(h, "group") else h)
    run_quiet([
        str(CHROME), "--headless=new", "--disable-gpu", "--hide-scrollbars",
        "--force-device-scale-factor=2", "--default-background-color=ffffff",
        f"--window-size={int(width)},{int(height)}", f"--screenshot={out}", svg.as_uri(),
    ])
    return out


# --------------------------------------------------------------------------- #
# rendering
# --------------------------------------------------------------------------- #

class Builder:
    def __init__(self, meta: dict[str, str], blocks: list[Block], md_path: Path,
                 pages: dict[str, int] | None = None):
        self.meta = meta
        self.blocks = blocks
        self.md_path = md_path
        self.pages = pages or {}
        self.doc = Document()
        self.build_dir = BUILD
        self.headings: list[tuple[int, str]] = []
        self.first_chapter = False
        level3 = [b for b in blocks if b.kind == "heading" and b.level == 3]
        include_level3 = len(level3) <= 60
        for block in blocks:
            if block.kind == "heading" and block.level == 2:
                self.headings.append((block.level, block.text))
            elif block.kind == "heading" and block.level == 3 and include_level3:
                self.headings.append((block.level, block.text))
        configure_styles(self.doc)

    # ---------------- section helpers ----------------

    def setup_page(self, section, margins: bool = True, header_footer: bool = False) -> None:
        section.page_width = Cm(21)
        section.page_height = Cm(29.7)
        if margins:
            section.top_margin = Cm(2.2)
            section.bottom_margin = Cm(2.0)
            section.left_margin = Cm(2.4)
            section.right_margin = Cm(2.4)
            section.header_distance = Cm(1.1)
            section.footer_distance = Cm(1.0)
        else:
            section.top_margin = Cm(0)
            section.bottom_margin = Cm(0)
            section.left_margin = Cm(0)
            section.right_margin = Cm(0)

    def add_cover(self) -> None:
        section = self.doc.sections[0]
        self.setup_page(section, margins=False)
        cover = build_cover(self.meta, self.build_dir)
        paragraph = self.doc.add_paragraph()
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(0)
        paragraph.paragraph_format.space_after = Pt(0)
        paragraph.paragraph_format.line_spacing = 1
        paragraph.add_run().add_picture(str(cover), width=Cm(21), height=Cm(29.7))

    def add_toc(self) -> None:
        section = self.doc.add_section(WD_SECTION.NEW_PAGE)
        self.setup_page(section, margins=True)

        import math
        entries = self.headings
        capacity = 29
        page_count = max(1, math.ceil(len(entries) / capacity))
        per_page = math.ceil(len(entries) / page_count) if entries else 0

        title = self.doc.add_paragraph()
        title.paragraph_format.space_before = Pt(6)
        title.paragraph_format.space_after = Pt(14)
        run = title.add_run("目　录")
        set_east_asian(run, "Times New Roman", "黑体", 20, bold=True, color=ACCENT)

        usable = Cm(21 - 4.8)
        for position, (level, text) in enumerate(entries):
            if per_page and position and position % per_page == 0:
                self.doc.add_page_break()
                cont = self.doc.add_paragraph()
                cont.paragraph_format.space_before = Pt(6)
                cont.paragraph_format.space_after = Pt(12)
                crun = cont.add_run("目　录（续）")
                set_east_asian(crun, "Times New Roman", "黑体", 14, bold=True, color=ACCENT)

            paragraph = self.doc.add_paragraph()
            pf = paragraph.paragraph_format
            pf.space_before = Pt(3 if level == 2 else 0)
            pf.space_after = Pt(0)
            pf.line_spacing = 1.15
            pf.left_indent = Cm(0.8 if level == 3 else 0)
            pf.tab_stops.add_tab_stop(usable, WD_TAB_ALIGNMENT.RIGHT, WD_TAB_LEADER.DOTS)
            label = clean_heading(text)
            if level == 3:
                label = "　" + label
            run = paragraph.add_run(label)
            set_east_asian(run, "Times New Roman", "宋体", 10 if level == 3 else 10.5,
                           bold=(level == 2), color=INK if level == 2 else MUTED)
            paragraph.add_run("\t")
            page = self.pages.get(position, "")
            page_run = paragraph.add_run(str(page) if page else "—")
            set_east_asian(page_run, "Times New Roman", "宋体", 10, color=MUTED)

    def add_body_section(self) -> None:
        section = self.doc.add_section(WD_SECTION.NEW_PAGE)
        self.setup_page(section, margins=True)
        sect_pr = section._sectPr
        pg_num = OxmlElement("w:pgNumType")
        pg_num.set(qn("w:start"), "1")
        sect_pr.append(pg_num)

        section.header.is_linked_to_previous = False
        section.footer.is_linked_to_previous = False
        header = section.header
        hp = header.paragraphs[0]
        hp.paragraph_format.tab_stops.clear_all()
        hp.paragraph_format.tab_stops.add_tab_stop(Cm(21 - 4.8), WD_TAB_ALIGNMENT.RIGHT)
        hp.paragraph_format.space_after = Pt(6)
        left = hp.add_run(f"心屿（Isle） · {self.meta.get('subtitle', '')}")
        set_east_asian(left, "Times New Roman", "宋体", 8.5, color=MUTED)
        hp.add_run("\t")
        right = hp.add_run(self.meta.get("version", ""))
        set_east_asian(right, "Times New Roman", "宋体", 8.5, color=MUTED)
        paragraph_border_bottom(hp, RULE, size=4, space=2)

        footer = section.footer
        fp = footer.paragraphs[0]
        fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = fp.add_run("— ")
        set_east_asian(run, "Times New Roman", "宋体", 9, color=MUTED)
        add_field(fp, "PAGE", "1")
        run = fp.add_run(" —")
        set_east_asian(run, "Times New Roman", "宋体", 9, color=MUTED)

    # ---------------- inline ----------------

    INLINE_RE = re.compile(r"(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))")

    def add_inline(self, paragraph, text: str, size: float = 10.5, color: RGBColor = INK,
                   bold: bool = False) -> None:
        text = inline_text(text)
        for part in self.INLINE_RE.split(text):
            if not part:
                continue
            if part.startswith("**") and part.endswith("**"):
                run = paragraph.add_run(part[2:-2])
                set_east_asian(run, "Times New Roman", "宋体", size, bold=True, color=color)
            elif part.startswith("`") and part.endswith("`"):
                run = paragraph.add_run(part[1:-1])
                set_east_asian(run, "Consolas", "宋体", size - 1, color=RGBColor(0x0B, 0x4F, 0x5A))
                run._r.get_or_add_rPr().append(self._shading("F2F5F6"))
            elif part.startswith("["):
                match = re.match(r"\[([^\]]+)\]\(([^)]+)\)", part)
                if match:
                    add_hyperlink(paragraph, match.group(2), match.group(1), size)
                else:
                    run = paragraph.add_run(part)
                    set_east_asian(run, "Times New Roman", "宋体", size, color=color)
            else:
                run = paragraph.add_run(part)
                set_east_asian(run, "Times New Roman", "宋体", size, bold=bold, color=color)

    @staticmethod
    def _shading(fill: str):
        shd = OxmlElement("w:shd")
        shd.set(qn("w:val"), "clear")
        shd.set(qn("w:color"), "auto")
        shd.set(qn("w:fill"), fill)
        return shd

    # ---------------- blocks ----------------

    def render(self) -> None:
        self.add_cover()
        self.add_toc()
        self.add_body_section()

        for block in self.blocks:
            if block.kind == "heading":
                self.render_heading(block)
            elif block.kind == "paragraph":
                self.render_paragraph(block.text)
            elif block.kind == "table":
                self.render_table(block)
            elif block.kind == "code":
                self.render_code(block)
            elif block.kind == "quote":
                self.render_quote(block.text)
            elif block.kind == "list":
                self.render_list(block)
            elif block.kind == "images":
                self.render_images(block)
            elif block.kind == "hr":
                p = self.doc.add_paragraph()
                p.paragraph_format.space_before = Pt(4)
                p.paragraph_format.space_after = Pt(8)
                paragraph_border_bottom(p, RULE, size=4, space=1)
            elif block.kind == "pagebreak":
                self.doc.add_page_break()

    def render_heading(self, block: Block) -> None:
        if block.level == 1:
            return  # title lives on the cover
        level = 4 if block.level >= 5 else block.level
        style = {2: "Heading 1", 3: "Heading 2", 4: "Heading 3"}[level]
        paragraph = self.doc.add_paragraph(style=style)
        run = paragraph.add_run(clean_heading(block.text))
        east = "黑体"
        size = {2: 18, 3: 14, 4: 11.5}[level]
        color = ACCENT if level in (2, 4) else INK
        set_east_asian(run, "Times New Roman", east, size, bold=True, color=color)
        if level == 2:
            paragraph_border_bottom(paragraph, ACCENT_LIGHT, size=10, space=3)
            paragraph.paragraph_format.page_break_before = False

    def render_paragraph(self, text: str) -> None:
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.first_line_indent = Cm(0)
        self.add_inline(paragraph, text)

    def render_quote(self, text: str) -> None:
        paragraph = self.doc.add_paragraph()
        paragraph.paragraph_format.left_indent = Cm(0.5)
        paragraph.paragraph_format.space_before = Pt(4)
        paragraph.paragraph_format.space_after = Pt(8)
        paragraph_border_left(paragraph, "7FD8CB", size=18, space=8)
        self.add_inline(paragraph, text, size=10, color=MUTED)

    def render_list(self, block: Block) -> None:
        paragraph = self.doc.add_paragraph()
        pf = paragraph.paragraph_format
        pf.left_indent = Cm(0.75 + 0.55 * block.level)
        pf.first_line_indent = Cm(-0.4)
        pf.space_after = Pt(3)
        pf.tab_stops.add_tab_stop(Cm(0.75 + 0.55 * block.level))
        if block.ordered:
            marker = f"{block.index}."
        else:
            marker = "•" if block.level == 0 else "–"
        run = paragraph.add_run(marker + "\t")
        set_east_asian(run, "Times New Roman", "宋体", 10.5, color=ACCENT if block.level == 0 else MUTED)
        self.add_inline(paragraph, block.text)

    def render_table(self, block: Block) -> None:
        rows = block.rows
        cols = max(len(r) for r in rows)
        table = self.doc.add_table(rows=0, cols=cols)
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        table.style = "Table Grid"
        set_table_borders(table)
        table.autofit = True

        for r_index, row in enumerate(rows):
            table_row = table.add_row()
            tr_pr = table_row._tr.get_or_add_trPr()
            cant_split = OxmlElement("w:cantSplit")
            tr_pr.append(cant_split)
            if r_index == 0:
                header = OxmlElement("w:tblHeader")
                header.set(qn("w:val"), "true")
                tr_pr.append(header)
            cells = table_row.cells
            for c_index in range(cols):
                cell = cells[c_index]
                text = row[c_index] if c_index < len(row) else ""
                cell.text = ""
                paragraph = cell.paragraphs[0]
                paragraph.paragraph_format.space_before = Pt(2)
                paragraph.paragraph_format.space_after = Pt(2)
                paragraph.paragraph_format.line_spacing = 1.3
                self.add_inline(paragraph, text, size=9, bold=(r_index == 0))
                if r_index == 0:
                    set_cell_fill(cell, ACCENT_LIGHT)
        spacer = self.doc.add_paragraph()
        spacer.paragraph_format.space_after = Pt(2)
        spacer.paragraph_format.line_spacing = 0.6

    def render_code(self, block: Block) -> None:
        lines = block.text.split("\n") if block.text else [""]
        paragraph = self.doc.add_paragraph()
        pf = paragraph.paragraph_format
        pf.left_indent = Cm(0.3)
        pf.right_indent = Cm(0.3)
        pf.space_before = Pt(4)
        pf.space_after = Pt(8)
        pf.line_spacing = 1.25
        shade_paragraph(paragraph, "F4F7F7")
        for index, line in enumerate(lines):
            run = paragraph.add_run(line)
            set_east_asian(run, "Consolas", "宋体", 8.5, color=RGBColor(0x23, 0x33, 0x3B))
            if index < len(lines) - 1:
                run.add_break()

    def render_images(self, block: Block) -> None:
        usable = 21 - 4.8
        entries = []
        for alt, src in block.images:
            path = (self.md_path.parent / src).resolve()
            if not path.exists():
                continue
            if path.suffix.lower() == ".svg":
                path = svg_to_png(path, self.build_dir)
            elif "screenshots" in str(path):
                path = compress_image(path, self.build_dir)
            with Image.open(path) as img:
                width, height = img.size
            entries.append((alt, path, width, height))

        if not entries:
            return

        if len(entries) == 1:
            alt, path, width, height = entries[0]
            ratio = height / width
            if ratio > 1.2:          # phone screenshot
                target = min(7.6, 12.5 / ratio)
            elif ratio > 1.0:
                target = min(9.0, 12.0 / ratio)
            else:
                target = min(15.6, usable)
            paragraph = self.doc.add_paragraph()
            paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
            paragraph.paragraph_format.space_before = Pt(6)
            paragraph.paragraph_format.space_after = Pt(2)
            paragraph.add_run().add_picture(str(path), width=Cm(target))
            if alt and alt != "图":
                caption = self.doc.add_paragraph()
                caption.alignment = WD_ALIGN_PARAGRAPH.CENTER
                caption.paragraph_format.space_after = Pt(10)
                run = caption.add_run(f"图：{alt}")
                set_east_asian(run, "Times New Roman", "宋体", 8.5, color=MUTED)
            return

        # up to three images side by side
        count = min(3, len(entries))
        table = self.doc.add_table(rows=1, cols=count)
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        remove_table_borders(table)
        cell_width = usable / count - 0.3
        for index in range(count):
            alt, path, width, height = entries[index]
            target = min(cell_width, 11.0 / (height / width))
            cell = table.rows[0].cells[index]
            cell.text = ""
            paragraph = cell.paragraphs[0]
            paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
            paragraph.paragraph_format.space_after = Pt(2)
            paragraph.add_run().add_picture(str(path), width=Cm(target))
            cap = cell.add_paragraph()
            cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
            run = cap.add_run(alt)
            set_east_asian(run, "Times New Roman", "宋体", 8, color=MUTED)
        spacer = self.doc.add_paragraph()
        spacer.paragraph_format.space_after = Pt(6)
        spacer.paragraph_format.line_spacing = 0.6

    def save(self, out_path: Path) -> None:
        out_path.parent.mkdir(parents=True, exist_ok=True)
        props = self.doc.core_properties
        props.title = f"{self.meta.get('title', '')} · {self.meta.get('subtitle', '')}"
        props.subject = self.meta.get("subtitle", "")
        props.author = "Isle"
        props.last_modified_by = "Isle"
        props.comments = ""
        settings = self.doc.settings.element
        update = OxmlElement("w:updateFields")
        update.set(qn("w:val"), "true")
        settings.append(update)
        self.doc.save(out_path)


# --------------------------------------------------------------------------- #
# pdf helpers
# --------------------------------------------------------------------------- #

def docx_to_pdf(docx_path: Path, pdf_path: Path) -> bool:
    result = run_quiet([str(WPS), "word2pdf", str(docx_path), "-o", str(pdf_path)], timeout=240)
    return pdf_path.exists()


def body_pages_from_pdf(pdf_path: Path, headings: list[str], first_heading: str) -> dict[int, int]:
    from pypdf import PdfReader
    reader = PdfReader(str(pdf_path))

    # Preferred source: the outline WPS writes from Word heading styles.
    outline: dict[str, list[int]] = {}
    try:
        def walk(items):
            for item in items:
                if isinstance(item, list):
                    walk(item)
                else:
                    title = re.sub(r"\s+", "", clean_heading(item.title))
                    page = reader.get_destination_page_number(item)
                    if title and page is not None:
                        outline.setdefault(title, []).append(page)
        walk(reader.outline)
    except Exception:
        outline = {}

    target = re.sub(r"\s+", "", first_heading)
    body_start = outline[target][0] if outline.get(target) else None
    if body_start is None:
        texts = [(page.extract_text() or "").replace(" ", "").replace("\n", "") for page in reader.pages]
        toc_end = -1
        for index in range(min(8, len(texts))):
            text = texts[index]
            if text.count("......") >= 4 or (index < 3 and "目录" in text and len(text) > 300):
                toc_end = index
        body_start = toc_end + 1 if toc_end >= 0 else 0
        if target and body_start < len(texts) and target not in texts[body_start]:
            for index in range(body_start, len(texts)):
                if target in texts[index]:
                    body_start = index
                    break

    pages: dict[int, int] = {}
    used: dict[str, int] = {}
    texts = None
    for position, heading in enumerate(headings):
        key = re.sub(r"\s+", "", clean_heading(heading))
        candidates = outline.get(key, [])
        taken = used.get(key, 0)
        if taken < len(candidates):
            pages[position] = candidates[taken] - body_start + 1
            used[key] = taken + 1
            continue
        # Fallback: first page containing the heading text.
        if texts is None:
            texts = [(page.extract_text() or "").replace(" ", "").replace("\n", "") for page in reader.pages]
        for index in range(body_start, len(texts)):
            if key in texts[index]:
                pages[position] = index - body_start + 1
                break
    return pages


# --------------------------------------------------------------------------- #
# main
# --------------------------------------------------------------------------- #

def build_one(spec: dict[str, str]) -> None:
    src = ROOT / spec["src"]
    text = src.read_text(encoding="utf-8")
    meta, body = parse_front_matter(text)
    blocks = parse_markdown(body)
    level3 = [b for b in blocks if b.kind == "heading" and b.level == 3]
    headings = [
        clean_heading(b.text)
        for b in blocks
        if b.kind == "heading" and (b.level == 2 or (b.level == 3 and len(level3) <= 60))
    ]
    first_heading = next((h for h in headings), "")

    out = ROOT / spec["out"]
    BUILD.mkdir(parents=True, exist_ok=True)

    # pass 1: pages unknown, used to measure real page numbers
    builder = Builder(meta, blocks, src)
    builder.render()
    builder.save(out)
    probe_pdf = BUILD / f"{spec['key']}.probe.pdf"
    pages: dict[str, int] = {}
    if docx_to_pdf(out, probe_pdf):
        pages = body_pages_from_pdf(probe_pdf, headings, first_heading)

    # pass 2: TOC filled with measured page numbers
    builder = Builder(meta, blocks, src, pages=pages)
    builder.render()
    builder.save(out)
    final_pdf = BUILD / f"{spec['key']}.pdf"
    if docx_to_pdf(out, final_pdf):
        from pypdf import PdfReader
        count = len(PdfReader(str(final_pdf)).pages)
        print(f"  {spec['key']}: {count} pages -> {spec['out']}")
    else:
        print(f"  {spec['key']}: built (pdf check skipped) -> {spec['out']}")


def main() -> None:
    import sys
    wanted = sys.argv[1] if len(sys.argv) > 1 else ""
    for spec in DOCS:
        if wanted and wanted not in (spec["key"], spec["out"]):
            continue
        print(f"Building {spec['key']} ...")
        build_one(spec)


if __name__ == "__main__":
    main()
