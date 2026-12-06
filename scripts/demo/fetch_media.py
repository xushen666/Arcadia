"""AI 辅助生成（S5.3）：按已核验的清单重建本地图片缓存。"""

import argparse
import hashlib
from pathlib import Path
from urllib.parse import urlparse

import requests

from import_catalog import BASE, read


MAX_BYTES = 10 * 1024 * 1024


def fetch(root, media, session):
    path = (root / media['localPath']).resolve()
    if not path.is_relative_to(root.resolve()):
        raise ValueError('素材路径越界')
    if path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == media['sha256']:
        return False
    if not path.is_relative_to((BASE / 'local').resolve()):
        raise ValueError(f'请从 Git 中恢复原型文件 {media["localPath"]}')
    source = media['sourceUrl']
    parsed = urlparse(source)
    if parsed.scheme != 'https' or not parsed.hostname or parsed.username or parsed.password:
        raise ValueError('从 Git 清单重建缓存需要有效的 HTTPS 来源')
    if path.exists():
        raise ValueError(f'{media["localPath"]} 与原 SHA-256 不一致，请人工核对')
    with session.get(source, stream=True, timeout=(5, 20), allow_redirects=False) as response:
        if response.status_code != 200:
            raise RuntimeError(f'下载 {media["gameKey"]}/{media["mediaType"]} 返回 HTTP {response.status_code}')
        data = bytearray()
        for chunk in response.iter_content(chunk_size=65536):
            data.extend(chunk)
            if len(data) > MAX_BYTES:
                raise ValueError('素材超过上传大小上限')
    if hashlib.sha256(data).hexdigest() != media['sha256']:
        raise ValueError(f'{media["localPath"]} 的上游字节变化，请重新核对素材来源和许可')
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open('xb') as output:
        output.write(data)
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo-root', type=Path, required=True)
    parser.add_argument('--manifest', type=Path, default=BASE / 'media-manifest.json')
    parser.add_argument('--candidates', action='store_true', help='恢复本地候选，许可状态保持原样')
    args = parser.parse_args()
    rows = [row for row in read(args.manifest)['media']
            if row.get('localPath') and row.get('sourceUrl') and row.get('sha256')
            and (args.candidates or row['rightsStatus']=='APPROVED')]
    with requests.Session() as session:
        count = sum(fetch(args.repo_root, row, session) for row in rows)
    print(f'检查本地缓存 {len(rows)} 张，下载 {count} 张。')


if __name__ == '__main__':
    main()
