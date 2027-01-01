"""Download the exact Create and Valkyrien Skies jars the mod targets and unpack their bundled jars."""
import io, json, os, urllib.parse, urllib.request, zipfile

WANTED = {
    'create-fabric': 'create-fabric-6.0.8.1+build.1744-mc1.20.1.jar',
    'valkyrien-skies': 'valkyrienskies-120-2.4.11.jar',
}
OUT = 'libs'

def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'drivebywire-port-build'})
    return urllib.request.urlopen(req, timeout=300).read()

def unpack(name, data):
    path = os.path.join(OUT, name)
    if os.path.exists(path):
        return
    open(path, 'wb').write(data)
    print('lib', name)
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for entry in z.namelist():
            if entry.startswith('META-INF/') and entry.endswith('.jar'):
                unpack(os.path.basename(entry), z.read(entry))

os.makedirs(OUT, exist_ok=True)
for slug, filename in WANTED.items():
    query = urllib.parse.urlencode({'game_versions': '["1.20.1"]', 'loaders': '["fabric"]'})
    versions = json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version?{query}'))
    files = {f['filename']: f['url'] for v in versions for f in v['files']}
    if filename not in files:
        raise SystemExit(f'{filename} not found. Available: {sorted(files)[:40]}')
    unpack(filename, get(files[filename]))

# Our Drive-By-Wire port, used to wire the controls
name = 'drivebywire-port.jar'
unpack(name, get('https://github.com/rashidovazamat87-coder/obsidian-golem/releases/download/drivebywire-2/'
                 + 'drivebywire-fabric-2.0.0%2Bcreate6.jar'))
