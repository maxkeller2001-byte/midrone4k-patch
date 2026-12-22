#!/usr/bin/env python3
"""Developer tool: derives the patch data from two decoded trees.

    python make_patch.py <original_decoded> <patched_decoded> <original.apk> <repo_dir>

For every changed text file only the NEW lines are stored in clear text. The original
lines around a change are stored as short checksums, so the patch data does not
contain the original app's code or texts.
"""
import sys, os, json, hashlib, difflib, shutil

def h(line):
    return hashlib.sha1(line).hexdigest()[:10]

def tree(root):
    out = {}
    for base, dirs, files in os.walk(root):
        rel = os.path.relpath(base, root).replace('\\', '/')
        if rel.split('/')[0] in ('build', 'dist'):
            dirs[:] = []
            continue
        for f in files:
            out[f if rel == '.' else rel + '/' + f] = os.path.join(base, f)
    return out

def make_ops(a, b, ctx):
    ops = []
    sm = difflib.SequenceMatcher(None, a, b, autojunk=False)
    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag == 'equal':
            continue
        pre = a[max(0, i1 - ctx):i1]
        post = a[i2:i2 + ctx]
        ops.append({'pre': len(pre), 'del': i2 - i1,
                    'find': [h(x) for x in pre + a[i1:i2] + post],
                    'add': [x.decode('utf-8') for x in b[j1:j2]]})
    return ops

def apply_ops(a, ops):
    hs = [h(x) for x in a]
    out = []
    cur = 0
    for op in ops:
        f = op['find']
        k = max(0, cur - op['pre'])  # the leading context may overlap the previous change
        while True:
            if k + len(f) > len(hs):
                return None
            if hs[k:k + len(f)] == f:
                break
            k += 1
        s = k + op['pre']
        out += a[cur:s]
        out += [x.encode('utf-8') for x in op['add']]
        cur = s + op['del']
    return out + a[cur:]

def main():
    orig, new, apk, repo = sys.argv[1:5]
    A, B = tree(orig), tree(new)
    assert not set(A) - set(B), 'deleted files are not supported: %s' % sorted(set(A) - set(B))[:5]
    pdir = os.path.join(repo, 'patches')
    fdir = os.path.join(pdir, 'files')
    shutil.rmtree(fdir, ignore_errors=True)
    files, added = {}, []
    for rel in sorted(B):
        nb = open(B[rel], 'rb').read()
        if rel in A:
            ob = open(A[rel], 'rb').read()
            # line endings are ignored: the tool writes LF
            ob, nb = ob.replace(b'\r\n', b'\n'), nb.replace(b'\r\n', b'\n')
            if ob == nb:
                continue
            a, b = ob.split(b'\n'), nb.split(b'\n')
            ctx = 3
            while True:
                ops = make_ops(a, b, ctx)
                if apply_ops(a, ops) == b:
                    break
                ctx *= 2
                assert ctx < 100000, rel
            files[rel] = {'orig_sha256': hashlib.sha256(ob).hexdigest(),
                          'new_sha256': hashlib.sha256(nb).hexdigest(), 'ops': ops}
        else:
            dst = os.path.join(fdir, rel)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copyfile(B[rel], dst)
            added.append(rel)
    data = {'format': 1, 'apk_sha256': hashlib.sha256(open(apk, 'rb').read()).hexdigest(),
            'apk_name': os.path.basename(apk), 'apktool': '3.0.3', 'add': added, 'files': files}
    with open(os.path.join(pdir, 'changes.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
    print('changed files:', len(files), 'new files:', len(added),
          'changes:', sum(len(v['ops']) for v in files.values()))

if __name__ == '__main__':
    main()
