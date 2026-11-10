import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import zipfile
import release


def jar(ver='1.5.1', classes=True):
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, 'w') as z:
        z.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="mekccupgrades"\nversion="{ver}"\n')
        if classes:
            z.writestr('com/example/Mod.class', b'fake test bytecode')
    return buffer.getvalue()


class ReleaseTests(unittest.TestCase):
    def test_extract_exact_bilingual_section(self):
        text = '# Changelog\n## 1.5.1 — Unreleased\n### English\n1. Fixed: A\n### 中文\n1. 修复：A\n## 1.5.0\nold'
        body = release.notes(text, 'v1.5.1')
        self.assertIn('修复：A', body)
        self.assertNotIn('old', body)
        self.assertNotIn('Unreleased', body)

    def test_missing_duplicate_or_empty_notes_rejected(self):
        for text in ['', '## 1.5.1\nempty', '## 1.5.1\na\n## 1.5.1\nb']:
            with self.assertRaises(ValueError):
                release.notes(text, 'v1.5.1')

    def test_tag_injection_rejected(self):
        for tag in ['main', '../../file', 'v1.5.1\nX=bad', 'v1.5.1;echo']:
            with self.assertRaises(ValueError):
                release.version(tag)
        self.assertEqual(release.version('v1.5.1-beta.1'), '1.5.1-beta.1')

    def test_valid_jar_and_wrong_version(self):
        self.assertEqual(len(release.validate_jar(jar(), '1.5.1')), 64)
        with self.assertRaises(ValueError):
            release.validate_jar(jar('1.5.0'), '1.5.1')

    def test_source_and_empty_jars_rejected(self):
        for data in [b'', jar(classes=False)]:
            with self.assertRaises(ValueError):
                release.validate_jar(data, '1.5.1')

    def test_missing_jar_never_calls_curseforge(self):
        with patch.object(release, 'get_release', return_value={'draft': False, 'body': 'notes', 'assets': []}), patch.object(release, 'cf_post') as post:
            with self.assertRaises(ValueError):
                release.sync_cf('v1.5.1')
            post.assert_not_called()

    def test_draft_and_empty_text_blocked(self):
        for draft, body in [(True, 'notes'), (False, '')]:
            with patch.object(release, 'get_release', return_value={'draft': draft, 'body': body}), patch.object(release, 'cf_post') as post:
                with self.assertRaises(ValueError):
                    release.sync_cf('v1.5.1')
                post.assert_not_called()

    def test_existing_receipt_updates_text_without_upload(self):
        data = jar()
        receipt = json.dumps({'project': release.PROJECT, 'tag': 'v1.5.1', 'sha256': release.validate_jar(data, '1.5.1'), 'file_id': 123}).encode()
        assets = [{'name': 'mekccupgrades-1.5.1.jar'}, {'name': release.RECEIPT}]
        obj = {'draft': False, 'body': 'updated bilingual text', 'name': '1.5.1', 'prerelease': False, 'assets': assets}
        with tempfile.TemporaryDirectory() as tmp, patch.object(release, 'get_release', return_value=obj), patch.object(release, 'asset_bytes', side_effect=[data, receipt]), patch.object(release, 'cf_post', return_value={'id': 123}) as post, patch.object(release, 'Path', side_effect=lambda p: Path(tmp) / p):
            release.sync_cf('v1.5.1')
            self.assertEqual(post.call_args.args[0], 'update-file')
            self.assertEqual(post.call_args.args[1]['changelog'], obj['body'])
            self.assertEqual(len(post.call_args.args), 2)

    def test_pending_upload_blocks_duplicate(self):
        obj = {'draft': False, 'body': 'notes', 'name': 'x', 'prerelease': False, 'assets': [{'name': 'mekccupgrades-1.5.1.jar'}, {'name': release.PENDING}]}
        with tempfile.TemporaryDirectory() as tmp, patch.object(release, 'get_release', return_value=obj), patch.object(release, 'asset_bytes', return_value=jar()), patch.object(release, 'cf_post') as post, patch.object(release, 'Path', side_effect=lambda p: Path(tmp) / p):
            with self.assertRaises(ValueError):
                release.sync_cf('v1.5.1')
            post.assert_not_called()

    def test_github_rerun_reuses_original_binary(self):
        data = jar()
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            built = root / 'mekccupgrades-1.5.1.jar'
            built.write_bytes(data + b'new zip timestamp equivalent')
            body = root / 'notes.md'
            body.write_text('notes')
            current = {'tag_name': 'v1.5.1', 'draft': False, 'assets': [{'name': built.name}, {'name': 'release-build.json'}]}
            provenance = json.dumps({'commit': 'abc', 'sha256': release.validate_jar(data, '1.5.1')}).encode()
            with patch.object(release, 'prepare', return_value=(built, body)), patch.object(release, 'gh', side_effect=[json.dumps([[current]]), '']) as gh, patch.object(release.subprocess, 'check_output', return_value='abc\n'), patch.object(release, 'asset_bytes', side_effect=[data, provenance]), patch.object(release, 'repository', return_value='owner/repo'), patch.object(release, 'upload_asset') as upload:
                release.github_release('v1.5.1')
                upload.assert_not_called()
                self.assertIn('edit', gh.call_args.args)

    def test_first_upload_has_binary_and_text(self):
        data = jar()
        obj = {'draft': False, 'body': 'English\n中文', 'name': 'x', 'prerelease': False, 'assets': [{'name': 'mekccupgrades-1.5.1.jar'}]}
        with tempfile.TemporaryDirectory() as tmp, patch.object(release, 'get_release', return_value=obj), patch.object(release, 'asset_bytes', return_value=data), patch.object(release, 'cf_post', return_value={'id': 999}) as post, patch.object(release, 'upload_asset') as upload, patch.object(release, 'gh'), patch.object(release, 'repository', return_value='owner/repo'), patch.object(release, 'Path', side_effect=lambda p: Path(tmp) / p):
            release.sync_cf('v1.5.1')
            self.assertEqual(post.call_args.args, ('upload-file', post.call_args.args[1], ('mekccupgrades-1.5.1.jar', data)))
            self.assertEqual(post.call_args.args[1]['changelog'], obj['body'])
            self.assertEqual(upload.call_count, 2)


if __name__ == '__main__':
    unittest.main()
