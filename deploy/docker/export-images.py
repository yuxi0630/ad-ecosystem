"""Export the six unique images used by the current Docker deployment."""
import datetime
import gzip
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tarfile


def main():
    os.umask(0o077)
    root = Path('/opt/ad-ecosystem-docker')
    destination = Path('/var/backups/ad-ecosystem/image-export')
    destination.mkdir(mode=0o700)
    refs = sorted(set(subprocess.check_output(
        ['docker', 'compose', '-f', str(root / 'compose.yaml'), 'config', '--images'], text=True).splitlines()))
    images = json.loads(subprocess.check_output(['docker', 'image', 'inspect', *refs]))
    manifest = {
        'created_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
        'images': [{'tags': image['RepoTags'], 'id': image['Id'], 'os': image['Os'],
                    'architecture': image['Architecture'], 'size': image['Size']} for image in images],
        'includes_database_data': False,
    }
    archive = destination / 'ad-ecosystem-images.tar.gz'
    partial = archive.with_suffix('.gz.partial')
    print('Exporting', len(refs), 'unique images:', ', '.join(refs), flush=True)
    process = subprocess.Popen(['docker', 'image', 'save', *refs], stdout=subprocess.PIPE)
    try:
        with partial.open('wb') as output:
            with gzip.GzipFile(filename='', mode='wb', fileobj=output, compresslevel=1, mtime=0) as compressed:
                shutil.copyfileobj(process.stdout, compressed, length=1024 * 1024)
        process.stdout.close()
        if process.wait() != 0:
            raise RuntimeError('docker image save failed')
    except Exception:
        process.terminate()
        process.wait()
        partial.unlink(missing_ok=True)
        raise
    print('Validating gzip stream and image tags...', flush=True)
    subprocess.run(['gzip', '-t', str(partial)], check=True)
    with tarfile.open(partial, mode='r|gz') as saved:
        for member in saved:
            if member.name == 'manifest.json':
                content = json.load(saved.extractfile(member))
                actual = {tag for image in content for tag in image.get('RepoTags', [])}
                if actual != set(refs):
                    raise RuntimeError('Saved image tags differ from the deployment')
                break
        else:
            raise RuntimeError('Image archive does not contain manifest.json')
    partial.rename(archive)
    digest = hashlib.sha256()
    with archive.open('rb') as source:
        while block := source.read(1024 * 1024):
            digest.update(block)
    (destination / 'SHA256SUMS').write_text(f'{digest.hexdigest()}  {archive.name}\n')
    (destination / 'images.json').write_text(json.dumps(manifest, indent=2) + '\n')
    (destination / 'README.txt').write_text(
        'Ad ecosystem Docker image export\n\n'
        'Contains 6 images: four Java backends, one frontend Nginx image, and PostgreSQL 14.\n'
        'Verify: sha256sum -c SHA256SUMS\n'
        'Import: docker image load -i ad-ecosystem-images.tar.gz\n'
        'Importing images does not start containers.\n'
        'Existing database rows, credentials, certificates and state files are not included.\n'
        'Deploy using the Compose configuration with separately restored environment/state files and database backups.\n'
    )
    print('Archive:', archive, flush=True)
    print('Bytes:', archive.stat().st_size, flush=True)
    print('SHA256:', digest.hexdigest(), flush=True)


if __name__ == '__main__':
    main()
