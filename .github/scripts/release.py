"""Release automation. No external Python packages; network calls only in explicit commands."""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zipfile

PROJECT = 1516529
RECEIPT = 'curseforge-publication.json'
PENDING = 'curseforge-publication-pending.json'


def version(tag):
    if not re.fullmatch(r'v?\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?', tag):
        raise ValueError('Use a version tag such as v1.5.0 or v1.5.1-beta.1')
    return tag.removeprefix('v')


def notes(text, tag):
    wanted = version(tag)
    sections = list(re.finditer(r'^##\s+(?:\[)?(v?\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?)(?:\])?(?=\s|$).*$', text, re.M))
    matches = [(i, m) for i, m in enumerate(sections) if version(m[1]) == wanted]
    if len(matches) != 1:
        raise ValueError('Changelog must contain exactly one section for ' + wanted)
    i, match = matches[0]
    # Any next level-two heading ends the section, including non-version headings.
    tail = text[match.end():]
    end = re.search(r'^##\s+', tail, re.M)
    body = (tail[:end.start()] if end else tail).strip()
    if '### English' not in body or '### 中文' not in body or not re.search(r'^1\. ', body, re.M):
        raise ValueError('Version notes must contain English and Chinese ordered lists')
    return body + '\n'


def validate_jar(data, expected):
    if not data:
        raise ValueError('Empty JAR')
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        if jar.testzip() is not None:
            raise ValueError('Corrupt JAR')
        config = jar.read('META-INF/mods.toml').decode('utf-8')
        if not re.search(r'modId\s*=\s*"mekccupgrades"', config):
            raise ValueError('Wrong mod JAR')
        if not re.search(r'version\s*=\s*"' + re.escape(expected) + '"', config):
            raise ValueError('JAR version differs from release tag')
        if not any(n.endswith('.class') for n in jar.namelist()):
            raise ValueError('Sources-only JAR is not publishable')
        if any(n.startswith('com/direwolf20/buildinggadgets2/') for n in jar.namelist()):
            raise ValueError('Compiler stubs leaked into release')
    return hashlib.sha256(data).hexdigest()


def gh(*args, binary=False):
    result = subprocess.run(['gh', *args], check=True, stdout=subprocess.PIPE)
    return result.stdout if binary else result.stdout.decode('utf-8')


def repository():
    return os.environ['GITHUB_REPOSITORY']


def get_release(tag):
    return json.loads(gh('api', f'repos/{repository()}/releases/tags/{urllib.parse.quote(tag, safe="")}'))


def asset_bytes(asset):
    if asset.get('state') != 'uploaded' or asset.get('size', 0) <= 0:
        raise ValueError('Release asset is not fully uploaded')
    return gh('api', f'repos/{repository()}/releases/assets/{asset["id"]}', '-H', 'Accept: application/octet-stream', binary=True)


def upload_asset(tag, path, clobber=False):
    args = ['release', 'upload', tag, str(path), '--repo', repository()]
    if clobber:
        args.append('--clobber')
    gh(*args)


def prepare(tag):
    ver = version(tag)
    props = dict(line.split('=', 1) for line in Path('gradle.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
    if props['mod_version'] != ver:
        raise ValueError('Tag must equal gradle.properties mod_version; do not silently override it')
    folder = Path('build/publication')
    folder.mkdir(parents=True, exist_ok=True)
    (folder / 'notes.md').write_text(notes(Path('CHANGELOG.md').read_text(encoding='utf-8'), tag), encoding='utf-8')
    jar = Path(f'build/libs/mekccupgrades-{ver}.jar')
    if not jar.is_file():
        raise ValueError('Missing exact main JAR: ' + str(jar))
    validate_jar(jar.read_bytes(), ver)
    return jar, folder / 'notes.md'


def github_release(tag):
    jar, body_path = prepare(tag)
    # List rather than interpreting authentication/network errors as "release absent".
    releases = json.loads(gh('api', '--paginate', '--slurp', f'repos/{repository()}/releases?per_page=100'))
    current = next((r for page in releases for r in page if r['tag_name'] == tag), None)
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
    provenance = body_path.parent / 'release-build.json'
    provenance.write_text(json.dumps({'commit': commit, 'sha256': validate_jar(jar.read_bytes(), version(tag))}), encoding='utf-8')
    if current:
        assets = {a['name']: a for a in current['assets']}
        existing = assets.get(jar.name)
        if existing:
            digest = validate_jar(asset_bytes(existing), version(tag))
            if 'release-build.json' in assets:
                recorded = json.loads(asset_bytes(assets['release-build.json']))
                if recorded.get('commit') != commit or recorded.get('sha256') != digest:
                    raise ValueError('Tag moved or published JAR changed; use a new version')
                # Reuse the original binary: ZIP timestamps make a rebuild byte-different.
            elif digest != validate_jar(jar.read_bytes(), version(tag)):
                raise ValueError('Existing JAR has no verified build provenance; manual adoption is required')
            else:
                upload_asset(tag, provenance)
        else:
            if not current['draft'] or any(n.startswith('curseforge-publication') for n in assets):
                raise ValueError('Published Release lost its JAR; restore the original asset, do not rebuild it')
            upload_asset(tag, jar)
            upload_asset(tag, provenance, clobber=True)
    else:
        args = ['release', 'create', tag, str(jar), str(provenance), '--draft', '--repo', repository(), '--verify-tag', '--title', f'Mekanism Config Card Upgrades {version(tag)}', '--notes-file', str(body_path)]
        if '-' in version(tag):
            args.append('--prerelease')
        gh(*args)
    gh('release', 'edit', tag, '--repo', repository(), '--notes-file', str(body_path), '--draft=false')
    print('GitHub Release has its main JAR and version-specific notes.')


def cf_post(endpoint, metadata, jar=None):
    boundary = 'mekcc-' + uuid.uuid4().hex
    parts = [f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n\r\n'.encode(), json.dumps(metadata, ensure_ascii=False).encode(), b'\r\n']
    if jar is not None:
        name, data = jar
        parts += [f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{name}"\r\nContent-Type: application/java-archive\r\n\r\n'.encode(), data, b'\r\n']
    parts.append(f'--{boundary}--\r\n'.encode())
    req = urllib.request.Request(f'https://minecraft.curseforge.com/api/projects/{PROJECT}/{endpoint}', data=b''.join(parts), headers={'X-Api-Token': os.environ['CURSEFORGE_TOKEN'], 'Content-Type': 'multipart/form-data; boundary=' + boundary, 'User-Agent': 'mekccupgrades-release-ci'}, method='POST')
    # No automatic POST retries: a timeout may occur after the platform accepted the file.
    with urllib.request.urlopen(req, timeout=180) as response:
        return json.load(response)


def sync_cf(tag):
    ver = version(tag)
    release = get_release(tag)  # Always refresh; event payload may predate asset upload.
    if release['draft']:
        raise ValueError('Draft release cannot be published')
    body = release.get('body') or ''
    if not body.strip():
        raise ValueError('Release text is empty')
    expected_name = f'mekccupgrades-{ver}.jar'
    assets = {a['name']: a for a in release['assets']}
    if expected_name not in assets:
        raise ValueError('Release has no main JAR; CurseForge publication is blocked')
    data = asset_bytes(assets[expected_name])
    digest = validate_jar(data, ver)
    metadata = {'changelog': body, 'changelogType': 'markdown', 'displayName': release['name'] or tag,
                'releaseType': 'beta' if release['prerelease'] else 'release',
                'gameVersionNames': ['1.20.1', 'Forge', 'Java 17'],
                'relations': {'projects': [{'slug': 'mekanism', 'projectID': 268560, 'type': 'requiredDependency'}]}}
    folder = Path('build/publication')
    folder.mkdir(parents=True, exist_ok=True)
    if RECEIPT in assets:
        receipt = json.loads(asset_bytes(assets[RECEIPT]))
        if receipt.get('project') != PROJECT or receipt.get('tag') != tag or receipt.get('sha256') != digest:
            raise ValueError('Publication receipt does not match this JAR/project/tag; use a new version')
        metadata['fileID'] = int(receipt['file_id'])
        cf_post('update-file', metadata)
        print('Updated CurseForge release text for existing JAR:', receipt['file_id'])
        return
    # This project already published 1.5.0 before automation was installed.
    # Historical releases must be explicitly adopted with a verified receipt, not uploaded twice.
    if tuple(map(int, ver.split('-')[0].split('.'))) <= (1, 5, 0):
        raise ValueError('Versions through 1.5.0 predate automation; use a new version or adopt an existing CF file with a verified receipt')
    if PENDING in assets:
        raise ValueError('Previous upload outcome is uncertain. Check CurseForge before retrying; see docs/publishing.md')
    pending = folder / PENDING
    pending.write_text(json.dumps({'project': PROJECT, 'tag': tag, 'sha256': digest}), encoding='utf-8')
    upload_asset(tag, pending)  # Durable guard BEFORE the non-idempotent external upload.
    result = cf_post('upload-file', metadata, (expected_name, data))
    file_id = int(result['id'])
    receipt = folder / RECEIPT
    receipt.write_text(json.dumps({'project': PROJECT, 'tag': tag, 'sha256': digest, 'file_id': file_id}, indent=2), encoding='utf-8')
    print('CurseForge file ID (retain for recovery):', file_id)
    upload_asset(tag, receipt)
    gh('release', 'delete-asset', tag, PENDING, '--yes', '--repo', repository())


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('command', choices=['prepare', 'github', 'curseforge'])
    parser.add_argument('--tag', required=True)
    args = parser.parse_args()
    {'prepare': prepare, 'github': github_release, 'curseforge': sync_cf}[args.command](args.tag)
