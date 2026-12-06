#!/usr/bin/env python3
"""Exports docs/REPORT.md to PDF.

The Markdown file is the source of truth; this script is the export step, kept in the
repository so the PDF can be regenerated rather than hand-edited. It renders the Markdown to
HTML with print CSS and lets a headless Chromium-based browser (Edge or Chrome) print it,
which keeps tables, code blocks and the SVG figure intact without a LaTeX installation.

Usage:
    python docs/build_report.py --out "C:/somewhere/report.pdf"
"""

from __future__ import annotations

import argparse
import pathlib
import shutil
import subprocess
import sys

import markdown

CSS = """
@page { size: A4; margin: 18mm 16mm 18mm 16mm; }
body {
  font-family: "Georgia", "Times New Roman", serif;
  font-size: 10.5pt;
  line-height: 1.45;
  color: #1a1a1a;
  margin: 0;
}
h1 { font-size: 19pt; margin: 0 0 4pt 0; line-height: 1.2; }
h2 { font-size: 13pt; margin: 16pt 0 6pt 0; border-bottom: 0.6pt solid #cccccc; padding-bottom: 2pt; }
h3 { font-size: 11pt; margin: 12pt 0 4pt 0; }
p { margin: 0 0 7pt 0; text-align: justify; }
ul, ol { margin: 0 0 7pt 0; padding-left: 16pt; }
li { margin-bottom: 2.5pt; }
hr { border: none; border-top: 0.6pt solid #dddddd; margin: 12pt 0; }
code {
  font-family: "Consolas", "Courier New", monospace;
  font-size: 9pt;
  background: #f4f4f4;
  padding: 0 2pt;
}
pre {
  background: #f6f6f6;
  border-left: 2.5pt solid #bdbdbd;
  padding: 6pt 8pt;
  margin: 0 0 8pt 0;
  white-space: pre-wrap;
  page-break-inside: avoid;
}
pre code { background: none; font-size: 8.7pt; }
table {
  border-collapse: collapse;
  width: 100%;
  margin: 0 0 9pt 0;
  font-size: 9.2pt;
  page-break-inside: auto;
}
th, td { border: 0.6pt solid #bbbbbb; padding: 3pt 5pt; vertical-align: top; text-align: left; }
tr { page-break-inside: avoid; }
th { background: #eeeeee; font-weight: bold; }
img { max-width: 100%; margin: 4pt 0 10pt 0; page-break-inside: avoid; }
strong { font-weight: bold; }
blockquote { margin: 0 0 8pt 0; padding-left: 8pt; border-left: 2pt solid #cccccc; color: #333333; }
h2, h3 { page-break-after: avoid; }
"""

BROWSERS = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
    "/usr/bin/microsoft-edge",
    "/usr/bin/google-chrome",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
]


def find_browser(explicit: str | None) -> str:
    if explicit:
        return explicit
    for candidate in BROWSERS:
        if pathlib.Path(candidate).exists():
            return candidate
    found = shutil.which("msedge") or shutil.which("chrome") or shutil.which("chromium")
    if found:
        return found
    raise SystemExit("no Chromium-based browser found; pass --browser <path>")


def render(repo: pathlib.Path) -> pathlib.Path:
    source = repo / "docs" / "REPORT.md"
    body = markdown.markdown(
        source.read_text(encoding="utf-8"),
        extensions=["tables", "fenced_code", "sane_lists"],
    )
    figure = (repo / "docs" / "architecture.svg").as_uri()
    body = body.replace('src="architecture.svg"', f'src="{figure}"')
    html = (
        '<!doctype html><html lang="en"><head><meta charset="utf-8">'
        f"<title>Assignment 1 report</title><style>{CSS}</style></head>"
        f"<body>{body}</body></html>"
    )
    out_html = repo / "build" / "report" / "report.html"
    out_html.parent.mkdir(parents=True, exist_ok=True)
    out_html.write_text(html, encoding="utf-8")
    return out_html


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", required=True, help="path of the PDF to write")
    parser.add_argument("--browser", default=None, help="path to Edge or Chrome")
    args = parser.parse_args()

    repo = pathlib.Path(__file__).resolve().parents[1]
    html = render(repo)
    pdf = pathlib.Path(args.out).resolve()
    pdf.parent.mkdir(parents=True, exist_ok=True)
    browser = find_browser(args.browser)

    subprocess.run(
        [
            browser,
            "--headless=new",
            "--disable-gpu",
            "--no-pdf-header-footer",
            "--virtual-time-budget=10000",
            f"--print-to-pdf={pdf}",
            html.as_uri(),
        ],
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    if not pdf.exists():
        print("the browser did not write the PDF", file=sys.stderr)
        return 1
    print(f"{pdf} ({pdf.stat().st_size // 1024} KB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
