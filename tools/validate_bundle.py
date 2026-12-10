#!/usr/bin/env python3
"""Validate a final project repository checkout without executing student code."""
import argparse, json, pathlib, re, sys
ROOT = pathlib.Path(__file__).resolve().parents[1]
def validate(root):
    problems=[]
    required=['manifest.json','baseline.md','design.md','diagrams','tests','implementation.patch','history.txt','comparison.md','limitations.md','evidence/baseline.txt','evidence/refactored.txt','evidence/upstream.txt']
    for name in required:
        p=root/name
        if not p.exists(): problems.append('Missing '+name)
        elif p.is_symlink(): problems.append('Symlink not allowed: '+name)
        elif p.is_file() and not p.stat().st_size: problems.append('Empty '+name)
    try:
        manifest=json.loads((root/'manifest.json').read_text())
        track=next(t for t in json.loads((ROOT/'sources/history.json').read_text()) if t['track']==manifest.get('track'))
        for key, expected in [('baseline_commit',track['before']),('upstream_commit',track['after'])]:
            if manifest.get(key)!=expected:problems.append('Incorrect '+key)
        for key in ['selected_symbols','tool_versions','reproduce_command','contract','license']:
            if not manifest.get(key):problems.append('Empty manifest field '+key)
        if not re.fullmatch(r'[0-9a-f]{40}',manifest.get('student_commit','')):problems.append('student_commit must be a full commit hash')
    except (OSError,ValueError,StopIteration,TypeError): problems.append('Missing/invalid manifest or unknown track')
    tests=root/'tests'
    if tests.is_dir() and not any(p.is_file() for p in tests.rglob('*')):problems.append('tests/ has no files')
    diagrams=root/'diagrams'
    if diagrams.is_dir() and len([f for f in diagrams.rglob('*') if f.is_file()])<4:problems.append('diagrams/ needs both UML documents, each as image and XML')
    for p in root.rglob('*'):
        if p.is_symlink():problems.append('Symlink not allowed: '+str(p.relative_to(root)))
    return sorted(set(problems))
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('repo',type=pathlib.Path);a=ap.parse_args()
    errors=validate(a.repo.resolve())
    print('\n'.join(errors) if errors else 'Packaging and pinned provenance checks passed; no student code executed.')
    sys.exit(bool(errors))
