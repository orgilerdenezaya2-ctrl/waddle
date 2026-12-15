#!/bin/sh
# Copies the shared page into app/ and adds the app-only head tags.
set -e
cd "$(dirname "$0")"
python3 - <<'PY'
s=open('index.html').read()
head='''<link rel="manifest" href="manifest.webmanifest">
<link rel="icon" href="icon-192.png">
<link rel="apple-touch-icon" href="apple-touch-icon.png">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent">
<meta name="apple-mobile-web-app-title" content="Waddle">
<script src="firebase-config.js"></script>'''
assert '<!--APP-HEAD-->' in s
open('app/index.html','w').write(s.replace('<!--APP-HEAD-->',head,1))
PY
