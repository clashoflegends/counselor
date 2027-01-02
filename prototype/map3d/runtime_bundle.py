"""Describe/package the trusted executable add-on, separately from Counselor and user data."""
import hashlib
import io
from pathlib import Path
import zipfile

NAME='map3d-runtime.properties'
API='3'
ENGINE='jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83'


def chunks(value):
    with value.open('rb') if isinstance(value,Path) else io.BytesIO(value) as content:
        while block:=content.read(1024*1024):yield block


def descriptor(entries,platform):
    if platform not in ['windows-amd64','macosx-amd64','macosx-arm64'] or not 0<len(entries)<=2000:
        raise ValueError('Invalid runtime inventory')
    lines=['format=1','api='+API,'platform='+platform,'engine='+ENGINE,'files='+str(len(entries))]
    total=0
    for i,(name,(value,mode)) in enumerate(sorted(entries.items())):
        if not name.isascii() or any(c in name for c in '\r\n\\:=') or name.startswith('/') or '..' in name.split('/'):
            raise ValueError('Invalid runtime path')
        if isinstance(value,Path) and (value.is_symlink() or not value.is_file()):raise ValueError('Invalid runtime file')
        if mode not in [0o644,0o755]:raise ValueError('Invalid runtime mode')
        digest=hashlib.sha256();size=0
        for block in chunks(value):size+=len(block);digest.update(block)
        total+=size
        if size>512*1024*1024 or total>2*1024*1024*1024:raise ValueError('Runtime inventory exceeds bounds')
        prefix='file.'+str(i)+'.'
        lines.extend([prefix+'path='+name,prefix+'bytes='+str(size),prefix+'sha256='+digest.hexdigest(),prefix+'mode='+format(mode,'04o')])
    return ('\n'.join(lines)+'\n').encode('ascii')


def write_runtime(entries,manifest,output):
    output=Path(output);output.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=1) as archive:
        archive.writestr(NAME,manifest)
        for name,(value,mode) in sorted(entries.items()):
            item=zipfile.ZipInfo(name);item.create_system=3;item.external_attr=(0o100000|mode)<<16;item.compress_type=zipfile.ZIP_DEFLATED
            with archive.open(item,'w',force_zip64=True) as out:
                for block in chunks(value):out.write(block)
    return dict(files=len(entries),bytes=output.stat().st_size,sha256=hashlib.sha256(output.read_bytes()).hexdigest(),runtimeId=hashlib.sha256(manifest).hexdigest())
