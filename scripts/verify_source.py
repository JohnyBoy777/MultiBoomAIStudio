#!/usr/bin/env python3
"""Lightweight source checks; not a substitute for compiling the Android app."""
from pathlib import Path
import xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[1]
required=['settings.gradle.kts','build.gradle.kts','app/build.gradle.kts',
          'app/src/main/AndroidManifest.xml',
          'app/src/main/java/com/multiboom/studio/MainActivity.kt',
          'app/src/main/java/com/multiboom/studio/StudioViewModel.kt',
          'app/src/main/java/com/multiboom/studio/data/StudioDatabase.kt',
          'app/src/main/java/com/multiboom/studio/media/VideoExporter.kt',
          '.github/workflows/android.yml']
for f in required:
 assert (p/f).exists(),f
ET.parse(p/'app/src/main/AndroidManifest.xml')
ET.parse(p/'app/src/main/res/drawable/ic_multiboom.xml')
for f in (p/'app/src/main/java').rglob('*.kt'):
    text=f.read_text()
    assert '\x00' not in text,f
print('PASS: required sources and Android XML are present. Android compilation still required.')
