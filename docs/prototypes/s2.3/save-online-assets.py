"""Optional helper: download public reference screenshots and artwork where accessible.
Run in this folder with Python 3. No dependency installation. Does not log in or bypass access restrictions.
Only successful image downloads are used; original files/links stay intact.
"""
from pathlib import Path
import json, urllib.request, base64, html, re
root=Path(__file__).resolve().parent
manifest=json.loads((root/'references/manifest.json').read_text(encoding='utf-8'))
site=root/'index.html'; ref=root/'references/index.html'
main=site.read_text(encoding='utf-8'); gallery=ref.read_text(encoding='utf-8')
cache={}

def fetch(url,folder,name):
    if not url: return None
    if url in cache: return cache[url]
    try:
        req=urllib.request.Request(url,headers={'User-Agent':'Mozilla/5.0','Accept':'image/*'})
        with urllib.request.urlopen(req,timeout=15) as response:
            kind=response.headers.get_content_type()
            if kind not in {'image/jpeg','image/png','image/webp','image/gif','image/avif'}: raise ValueError('not a supported image: '+kind)
            data=response.read(25*1024*1024+1)
            if not data or len(data)>25*1024*1024: raise ValueError('empty or image too large')
        folder.mkdir(parents=True,exist_ok=True)
        suffix={'image/jpeg':'.jpg','image/png':'.png','image/webp':'.webp','image/gif':'.gif','image/avif':'.avif'}[kind]
        output=folder/(name+suffix);output.write_bytes(data)
        cache[url]=(output,'data:'+kind+';base64,'+base64.b64encode(data).decode('ascii'))
        print('OK',output.relative_to(root));return cache[url]
    except Exception as e:
        print('SKIP',name,str(e));cache[url]=None;return None

for item in manifest['gameAssets']:
    for field in ('coverUrl','heroUrl'):
        url=item.get(field);result=fetch(url,root/'assets/real',item['id']+'-'+field)
        if result:
            # Replace only JSON value; source provenance remains in manifest.
            main=main.replace(json.dumps(url),json.dumps(result[1]))
for item in manifest['sources']:
    url=item.get('imageUrl');result=fetch(url,root/'references/assets',item['id'])
    if result:
        # Preserve the image's href, changing only its local display src.
        gallery=gallery.replace('src="'+html.escape(url,quote=True)+'"','src="assets/'+result[0].name+'"')
(root/'index.local.html').write_text(main.replace('references/index.html','references/index.local.html'),encoding='utf-8')
(root/'references/index.local.html').write_text(gallery,encoding='utf-8')
print('Saved index.local.html and references/index.local.html; originals unchanged. Unavailable images retain remote link or labeled fallback.')
