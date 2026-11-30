#!/usr/bin/env python3
"""Build the offline Planet Explorer ZIP and refresh the public game catalog."""
from __future__ import annotations

import hashlib
import json
import re
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "planet-source" / "planet-explorer-v6.html"
PACKAGE_DIR = ROOT / "catalog" / "games"
PACKAGE = PACKAGE_DIR / "planet-explorer-0.6.0.zip"
CATALOG = ROOT / "catalog" / "catalog.json"
STATUS = ROOT / "PROJECT_STATUS.md"

VERSION = "0.6.0"
THREE_URL = "https://raw.githubusercontent.com/mrdoob/three.js/r128/build/three.min.js"
LOADER_URL = "https://raw.githubusercontent.com/mrdoob/three.js/r128/examples/js/loaders/GLTFLoader.js"
LICENSE_URL = "https://raw.githubusercontent.com/mrdoob/three.js/r128/LICENSE"

CDN_THREE = "https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"
CDN_LOADER = "https://cdn.jsdelivr.net/npm/three@0.128.0/examples/js/loaders/GLTFLoader.js"

def download(url: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": "Al3ab-Planet-Explorer-Packager/1.0"})
    with urllib.request.urlopen(request, timeout=90) as response:
        if response.status != 200:
            raise RuntimeError(f"Download failed: {url} (HTTP {response.status})")
        return response.read()

def main() -> None:
    if not SOURCE.is_file():
        raise SystemExit(f"Missing source HTML: {SOURCE}")

    html = SOURCE.read_text(encoding="utf-8-sig")
    if html.count(CDN_THREE) != 1 or html.count(CDN_LOADER) != 1:
        raise SystemExit("Expected pinned Three.js r128 CDN references were not found exactly once.")

    html = html.replace(CDN_THREE, "libs/three.min.js")
    html = html.replace(CDN_LOADER, "libs/GLTFLoader.js")

    if re.search(r"<script\b[^>]*\bsrc\s*=\s*['\"]https?://", html, re.IGNORECASE):
        raise SystemExit("An external script reference remains in the game HTML.")
    if "cdnjs.cloudflare.com" in html or "cdn.jsdelivr.net" in html:
        raise SystemExit("A runtime CDN URL remains in the game HTML.")

    three_js = download(THREE_URL)
    gltf_loader = download(LOADER_URL)
    three_license = download(LICENSE_URL)

    if b"THREE" not in three_js[:3000]:
        raise SystemExit("Downloaded Three.js file does not look valid.")
    if b"class GLTFLoader" not in gltf_loader[:2000]:
        raise SystemExit("Downloaded GLTFLoader file does not look valid.")
    if b"The MIT License" not in three_license[:200]:
        raise SystemExit("Three.js license file is missing or invalid.")

    manifest = {
        "id": "planet-explorer",
        "name": "Planet Explorer",
        "version": VERSION,
        "entry": "index.html",
        "format": "al3ab-html5-zip",
        "offlineSupported": True,
        "bundledDependencies": [
            {"name": "three.js", "version": "r128", "license": "MIT"},
            {"name": "GLTFLoader", "version": "r128", "license": "MIT"},
        ],
        "notes": [
            "Three.js and GLTFLoader are bundled locally for offline startup.",
            "Terrain textures, model payload, and audio are embedded in the HTML.",
            "WebGL support is required.",
            "One embedded sound is licensed CC BY-NC 4.0; see ATTRIBUTION.txt.",
        ],
    }

    attribution = """Planet Explorer — Al3ab offline package

Game source:
https://github.com/mostafasiho928-commits/planet-explorer-v6

Runtime dependencies bundled locally:
- Three.js r128 — Copyright 2010–2021 Three.js Authors — MIT License.
- GLTFLoader from Three.js r128 — MIT License.
See licenses/THREE-LICENSE.txt.

Embedded audio attribution preserved from the original game:
- “Grad BM-21 MLRS.wav” by SoundFX.studio.
- Source: https://freesound.org/people/SoundFX.studio/sounds/456266/
- License: Creative Commons Attribution-NonCommercial 4.0 International (CC BY-NC 4.0).
- License URL: https://creativecommons.org/licenses/by-nc/4.0/

Packaging changes:
- External Three.js and GLTFLoader CDN script URLs were replaced with local package paths.
- The existing in-game audio attribution was retained.

Commercial-use note:
The cited CC BY-NC audio is restricted to non-commercial use unless separate permission
is obtained from its rightsholder. Commercial distribution or monetization must not be
assumed to be permitted for this audio.
"""

    PACKAGE_DIR.mkdir(parents=True, exist_ok=True)
    files = {
        "index.html": html.encode("utf-8"),
        "libs/three.min.js": three_js,
        "libs/GLTFLoader.js": gltf_loader,
        "licenses/THREE-LICENSE.txt": three_license,
        "manifest.json": (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8"),
        "ATTRIBUTION.txt": attribution.encode("utf-8"),
    }

    with zipfile.ZipFile(PACKAGE, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name, payload in files.items():
            info = zipfile.ZipInfo(name)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            archive.writestr(info, payload, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)

    with zipfile.ZipFile(PACKAGE, "r") as archive:
        bad_member = archive.testzip()
        names = set(archive.namelist())
        if bad_member:
            raise SystemExit(f"ZIP integrity check failed at: {bad_member}")
        required = {"index.html", "libs/three.min.js", "libs/GLTFLoader.js", "manifest.json"}
        if not required.issubset(names) or len(names) != len(files):
            raise SystemExit("ZIP is missing required files or contains duplicate entries.")

    digest = hashlib.sha256(PACKAGE.read_bytes()).hexdigest()
    size = PACKAGE.stat().st_size
    package_url = "https://raw.githubusercontent.com/mostafasiho928-commits/al3ab-android/main/catalog/games/planet-explorer-0.6.0.zip"

    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    games = catalog.setdefault("games", [])
    game = next((item for item in games if item.get("id") == "planet-explorer"), None)
    if game is None:
        game = {"id": "planet-explorer"}
        games.append(game)

    game.update({
        "id": "planet-explorer",
        "name": "Planet Explorer",
        "version": VERSION,
        "description": "لعبة استكشاف كواكب ثلاثية الأبعاد. حزمة منصة ألعاب تضم اعتماديات التشغيل محلياً؛ يلزم دعم WebGL.",
        "category": "adventure",
        "iconUrl": "",
        "packageUrl": package_url,
        "size": size,
        "sha256": digest,
        "offlineSupported": True,
        "availability": "available",
        "sourceRepository": "https://github.com/mostafasiho928-commits/planet-explorer-v6",
        "licenseNotice": "Contains embedded CC BY-NC 4.0 audio; commercial use requires separate permission.",
    })
    catalog["updatedAt"] = "2026-11-30"
    CATALOG.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    status = STATUS.read_text(encoding="utf-8")
    status = status.replace(
        "| 6 — Planet Explorer | غير مكتملة |",
        "| 6 — Planet Explorer | حزمة جاهزة مبدئياً؛ اختبار الهاتف قيد الانتظار |",
    )
    old_phase_description = (
        "اللعبة ما زالت " + chr(96) + "coming_soon" + chr(96)
        + ". المستودع الحالي يحتوي ملف HTML واحداً بحجم 13,485,670 بايت؛ لم تُجهّز حزمة ZIP نهائية ولم تُفحص جميع الموارد والاعتماديات الخارجية."
    )
    status = status.replace(
        old_phase_description,
        "أُنشئت حزمة ZIP مستقلة تتضمن HTML واعتماديات Three.js r128 وGLTFLoader محلياً، مع manifest وتراخيص. جرى فحص الروابط والموارد النصية للتأكد من عدم وجود اعتماد وقت تشغيل على CDN. يلزم اختبار التنزيل والتشغيل والأداء الفعلي على Redmi 9 قبل اعتبار المرحلة مكتملة.",
    )
    section = f"""## حزمة Planet Explorer — مرشح الاختبار

- الإصدار: {VERSION} (نسخة اللعبة الأصلية مع تهيئة حزمة المنصة).
- الملف: catalog/games/planet-explorer-0.6.0.zip.
- الحجم: {size:,} بايت.
- SHA-256: {digest}.
- تم تحويل روابط Three.js r128 وGLTFLoader إلى ملفات محلية مضمنة داخل ZIP.
- صور الخامات والبيانات الصوتية والنموذج المضمنة موجودة داخل HTML كبيانات مضمّنة.
- تم التحقق من سلامة ZIP ووجود index.html والمكتبات المطلوبة.
- الحالة available مؤقتاً بغرض اختبار التكامل؛ لا تعتبر المرحلة 6 مكتملة قبل اختبار الهاتف.
- تحذير الترخيص: تتضمن اللعبة صوتاً مرخصاً CC BY-NC 4.0. الاستخدام التجاري أو تحقيق الدخل يتطلب إذناً منفصلاً من صاحب الحقوق.

"""
    marker = "## اختبار المنصة المؤقت"
    if "## حزمة Planet Explorer — مرشح الاختبار" in status:
        before, rest = status.split(marker, 1)
        start = before.find("## حزمة Planet Explorer — مرشح الاختبار")
        status = before[:start] + section + marker + rest
    else:
        status = status.replace(marker, section + marker)
    STATUS.write_text(status, encoding="utf-8")

    print(f"PACKAGE={PACKAGE.relative_to(ROOT)}")
    print(f"SIZE={size}")
    print(f"SHA256={digest}")
    print(f"ZIP_ENTRIES={len(files)}")
    print("ZIP_TEST=passed")
    print("LOCAL_RUNTIME_DEPENDENCIES=passed")

if __name__ == "__main__":
    main()
