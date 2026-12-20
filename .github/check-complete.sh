#!/usr/bin/env bash
# Build se PEHLE chalta hai. Koi adhoori ya aadhi-lagi cheez mile to build ruk jaata hai (lal ❌) aur APK nahi banti.
# Apni taraf se kuch adhoora chhodna ho to us jagah comment mein ADHOORA likh do (jaise: // ADHOORA: ...), build tab tak nahi banegi jab tak hata na do.
set -u
bad=0
fail() { echo "::error title=Adhoora kaam::$1"; bad=1; }

# 1) patch ke beech mein toot jaane ke nishaan (conflict / bina bhare placeholder)
if grep -rnE '^(<<<<<<<|>>>>>>>)|@@[A-Z_]+@@' --include=*.kt --include=*.xml --include=*.kts app/src app/build.gradle.kts 2>/dev/null; then
  fail "Conflict ya bina bhara placeholder (@@NAAM@@) mila, upar ki lines dekho"
fi

# 2) TODO(...) chalte hi app crash karta hai, aur ADHOORA/UNFINISHED likha hua kaam
if grep -rnE '\bTODO\(' --include=*.kt app/src; then
  fail "TODO(...) mila: ye chalte hi app crash kar deta hai. Kaam poora karo ya hata do"
fi
if grep -rnE '(//|/\*|^\s*\*)\s*(ADHOORA|UNFINISHED)\b' --include=*.kt --include=*.xml app/src; then
  fail "ADHOORA/UNFINISHED likha hua kaam mila (upar ki lines). Poora karke ye shabd hatao"
fi

# 3) Manifest mein jo Activity/Service/Receiver likha hai, uski class sach mein maujood ho
python3 - <<'PY' || bad=1
import re, glob, sys
import xml.etree.ElementTree as ET
NS = '{http://schemas.android.com/apk/res/android}'
PKG = 'com.jarvis.app'
root = ET.parse('app/src/main/AndroidManifest.xml').getroot()
src = ''.join(open(f, encoding='utf8', errors='ignore').read()
              for f in glob.glob('app/src/main/java/**/*.kt', recursive=True))
miss = []
def check(name):
    if not name: return
    if name.startswith('.'): cls = name[1:]
    elif name.startswith(PKG + '.'): cls = name[len(PKG) + 1:]
    else: return
    simple = cls.split('.')[-1]
    if not re.search(r'\b(class|object)\s+' + re.escape(simple) + r'\b', src): miss.append(name)
for tag in ('activity', 'service', 'receiver', 'provider'):
    for e in root.iter(tag): check(e.get(NS + 'name'))
for e in root.iter('activity-alias'): check(e.get(NS + 'targetActivity'))
for m in miss: print('::error title=Class nahi mili::Manifest mein %s likha hai par uski class code mein nahi hai' % m)
sys.exit(1 if miss else 0)
PY

if [ "$bad" -ne 0 ]; then echo "❌ Adhoora kaam mila: build roki gayi."; exit 1; fi
echo "✅ Poora-pan check pass"
