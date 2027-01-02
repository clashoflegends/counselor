"""Verify pinned downloaded libraries before compiling or executing the desktop engine."""
import json
from pathlib import Path
import sys
ROOT=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT.parent))
from pack_optional import inventory

if __name__=='__main__':
    if len(sys.argv)!=2:raise SystemExit('Expected the prepared Windows library directory')
    inventory(Path(sys.argv[1]),json.loads((ROOT/'WINDOWS_RUNTIME.json').read_text())['binaries'])
    print('Pinned Windows dependency inventory passed.')
