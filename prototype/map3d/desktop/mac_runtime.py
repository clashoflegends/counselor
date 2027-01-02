"""Pinned Mac native audit/preparation. Never loads native code or changes quarantine/signatures."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import shutil
import tarfile
import tempfile
import zipfile

ROOT=Path(__file__).resolve().parent
BUILD='jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83'


def prepared_mode(item):
    # Upstream currently marks most entries0777. Retain its executable bits,
    # but never make the prepared engine writable by other users/groups.
    return item['mode']&~0o022


def relative(name):
    if not name or '\\' in name or ':' in name or '\x00' in name:
        raise ValueError('Unsafe native path')
    path=PurePosixPath(name)
    if path.is_absolute() or '..' in path.parts or path.as_posix()!=name.rstrip('/'):
        raise ValueError('Unsafe native path')
    return path.as_posix()


def members(archive):
    values=archive.getmembers();seen={};total=0
    if len(values)>5000:raise ValueError('Too many native entries')
    for item in values:
        name=relative(item.name)
        # These pinned upstream bundles contain only directories and regular files.
        # Reject all links/special files rather than following an unpinned link graph.
        if name in seen or not (item.isfile() or item.isdir()) or item.mode&0o7000:
            raise ValueError('Unsupported, duplicate or privileged native entry')
        total+=item.size
        if item.size>1_000_000_000 or total>2_000_000_000:raise ValueError('Native archive too large')
        seen[name]=item
    for name in seen:
        for parent in PurePosixPath(name).parents:
            if str(parent)=='.':continue
            if str(parent) not in seen or not seen[str(parent)].isdir():raise ValueError('Invalid native parent')
    return seen


def archive_inventory(jar,platform):
    with zipfile.ZipFile(jar) as source:
        names=[n for n in source.namelist() if n.endswith('.tar.gz')]
        if len(names)!=1:raise ValueError('Expected exactly one native payload')
        with source.open(names[0]) as data,tarfile.open(fileobj=data,mode='r:gz') as archive:
            items=members(archive);result=[];metadata=None
            # Preserve archive order while reading compressed data; random seeks re-inflate it.
            for name,item in items.items():
                value={'file':name,'type':'directory' if item.isdir() else 'file','mode':item.mode&0o777}
                if item.isfile():
                    content=archive.extractfile(item)
                    digest=hashlib.sha256();size=0
                    while block:=content.read(1024*1024):
                        digest.update(block);size+=len(block)
                        if name=='build_meta.json':
                            if size>65536:raise ValueError('Native metadata too large')
                            metadata=json.loads(block)
                    value.update(bytes=size,sha256=digest.hexdigest())
                result.append(value)
            if not metadata or metadata['platform']!=platform or metadata['release_tag']!=BUILD:raise ValueError('Wrong native architecture/build')
            return sorted(result,key=lambda item:item['file'])


def pins(platform):
    if platform not in {'macosx-amd64','macosx-arm64'}:raise ValueError('Unsupported Mac architecture')
    return json.loads((ROOT/'MACOS_RUNTIME.json').read_text())['platforms'][platform]


def verify_libraries(directory,platform):
    values=json.loads((ROOT/'WINDOWS_RUNTIME.json').read_text())['binaries']
    expected={v['file']:v for v in values if not v['file'].startswith('jcef-natives-')}
    native=pins(platform)['artifact'];expected[native['file']]=native
    actual={p.name:p for p in Path(directory).iterdir()}
    if set(actual)!=set(expected):raise ValueError('Unexpected or missing dependency JARs')
    for name,p in actual.items():
        v=expected[name]
        if p.is_symlink() or not p.is_file() or p.stat().st_size!=v['bytes'] or hashlib.sha256(p.read_bytes()).hexdigest()!=v['sha256']:
            raise ValueError('Dependency differs from pinned inventory')


def verify_tree(root,entries,check_modes=True):
    expected={e['file']:e for e in entries};root=Path(root)
    actual={p.relative_to(root).as_posix():p for p in root.rglob('*')}
    if set(actual)!=set(expected):raise ValueError('Unexpected or missing native files')
    for name,item in expected.items():
        path=actual[name]
        if path.is_symlink() or not path.resolve().is_relative_to(root.resolve()):raise ValueError('Native link not in pinned archive')
        if item['type']=='directory':
            if not path.is_dir():raise ValueError('Native directory changed')
        elif not path.is_file() or path.stat().st_size!=item['bytes'] or hashlib.sha256(path.read_bytes()).hexdigest()!=item['sha256']:
            raise ValueError('Native file differs from pinned inventory')
        if check_modes and path.stat().st_mode&0o777!=prepared_mode(item):raise ValueError('Native permissions changed')


def prepare(jar,destination,platform):
    expected=pins(platform);jar=Path(jar);destination=Path(destination)
    if jar.name!=expected['artifact']['file'] or jar.stat().st_size!=expected['artifact']['bytes'] or hashlib.sha256(jar.read_bytes()).hexdigest()!=expected['artifact']['sha256']:
        raise ValueError('Native artifact differs from pinned build')
    if archive_inventory(jar,platform)!=expected['entries']:raise ValueError('Archive differs from pinned inventory')
    if destination.exists():verify_tree(destination,expected['entries']);return
    destination.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='.prepare-',dir=destination.parent) as temporary:
        stage=Path(temporary)/'runtime';stage.mkdir()
        with zipfile.ZipFile(jar) as source:
            name=next(n for n in source.namelist() if n.endswith('.tar.gz'))
            with source.open(name) as data,tarfile.open(fileobj=data,mode='r:gz') as archive:
                items=members(archive)
                for name,item in items.items():
                    target=stage/name
                    if item.isdir():target.mkdir(parents=True,exist_ok=True)
                    else:
                        target.parent.mkdir(parents=True,exist_ok=True)
                        with target.open('xb') as output:shutil.copyfileobj(archive.extractfile(item),output)
                        target.chmod(prepared_mode({'mode':item.mode&0o777}))
                for name,item in sorted(items.items(),key=lambda pair:len(PurePosixPath(pair[0]).parts),reverse=True):
                    if item.isdir():(stage/name).chmod(prepared_mode({'mode':item.mode&0o777}))
        verify_tree(stage,expected['entries']);stage.rename(destination)


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jar',type=Path);parser.add_argument('--destination',type=Path)
    parser.add_argument('--check-libs',type=Path)
    parser.add_argument('--platform',choices=['macosx-amd64','macosx-arm64'],required=True)
    args=parser.parse_args()
    if args.check_libs:verify_libraries(args.check_libs,args.platform);print('Pinned Mac dependency inventory passed.')
    else:
        if not args.jar or not args.destination:parser.error('--jar and --destination are required for preparation')
        prepare(args.jar,args.destination,args.platform);print('Pinned Mac native runtime prepared; signatures/quarantine unchanged.')
