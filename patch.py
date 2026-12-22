#!/usr/bin/env python3
"""Mi Drone 4K app patcher.

Rebuilds YOUR OWN copy of the original Mi Drone app (version code 367) with the
changes from this repository. Nothing of the original app is included here; you
need the original APK yourself.

    python patch.py path/to/original.apk

Requirements: Python 3.8+, Java 17+, apktool.jar 3.0.3, Android SDK build-tools.
See README.md.
"""
import argparse, glob, hashlib, json, os, secrets, shutil, subprocess, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
PATCHES = os.path.join(HERE, 'patches')


def die(msg):
    print('\nERROR: ' + msg)
    sys.exit(1)


def run(cmd, what, quiet=True):
    r = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace')
    if r.returncode != 0:
        print(r.stdout[-4000:])
        die(what + ' failed (exit code %d)' % r.returncode)
    if not quiet:
        print(r.stdout.strip())
    return r.stdout


def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for block in iter(lambda: f.read(1 << 20), b''):
            h.update(block)
    return h.hexdigest()


def line_hash(line):
    return hashlib.sha1(line).hexdigest()[:10]


def find_java(name):
    exe = name + ('.exe' if os.name == 'nt' else '')
    p = shutil.which(name)
    if p:
        return p
    home = os.environ.get('JAVA_HOME')
    if home and os.path.isfile(os.path.join(home, 'bin', exe)):
        return os.path.join(home, 'bin', exe)
    die(name + ' not found. Install Java 17 or newer and put it on the PATH (or set JAVA_HOME).')


def find_build_tools(arg):
    cands = []
    if arg:
        cands.append(arg)
    for root in (os.environ.get('ANDROID_HOME'), os.environ.get('ANDROID_SDK_ROOT'),
                 os.path.join(os.environ.get('LOCALAPPDATA', ''), 'Android', 'Sdk'),
                 os.path.expanduser('~/Android/Sdk'), os.path.expanduser('~/Library/Android/sdk')):
        if root:
            cands += sorted(glob.glob(os.path.join(root, 'build-tools', '*')), reverse=True)
    for d in cands:
        za = os.path.join(d, 'zipalign.exe' if os.name == 'nt' else 'zipalign')
        if os.path.isfile(za) and os.path.isfile(os.path.join(d, 'lib', 'apksigner.jar')):
            return d, za
    die('Android SDK build-tools not found (need zipalign and lib/apksigner.jar). '
        'Install them with Android Studio or the command-line tools and pass --build-tools <dir>.')


def find_apktool(arg):
    for p in (arg, os.path.join(HERE, 'apktool.jar'), os.path.join(os.getcwd(), 'apktool.jar')):
        if p and os.path.isfile(p):
            return p
    die('apktool.jar not found. Download apktool 3.0.3 from https://apktool.org, '
        'save it as apktool.jar next to patch.py or pass --apktool <file>.')


def apply_ops(lines, ops, rel):
    hashes = [line_hash(x) for x in lines]
    out, cur = [], 0
    for op in ops:
        find = op['find']
        k = max(0, cur - op['pre'])
        while True:
            if k + len(find) > len(hashes):
                die('cannot apply a change to %s: the decoded file does not look as expected.' % rel)
            if hashes[k:k + len(find)] == find:
                break
            k += 1
        start = k + op['pre']
        out += lines[cur:start]
        out += [x.encode('utf-8') for x in op['add']]
        cur = start + op['del']
    return out + lines[cur:]


def main():
    ap = argparse.ArgumentParser(description='Patch your own Mi Drone 4K app (version code 367).')
    ap.add_argument('apk', help='the original APK')
    ap.add_argument('-o', '--out', default='MiDrone-4K-patched.apk', help='output file')
    ap.add_argument('--apktool', help='path to apktool.jar (3.0.3)')
    ap.add_argument('--build-tools', help='Android SDK build-tools directory')
    ap.add_argument('--work', default='work', help='working directory (is deleted and recreated)')
    ap.add_argument('--keystore', help='existing keystore to sign with (default: create midrone-patch.jks)')
    ap.add_argument('--ks-pass-file', help='file containing the keystore password')
    ap.add_argument('--ks-alias', default='midrone', help='key alias')
    ap.add_argument('--keep-work', action='store_true', help='keep the working directory')
    a = ap.parse_args()

    data = json.load(open(os.path.join(PATCHES, 'changes.json'), encoding='utf-8'))
    java, keytool = find_java('java'), find_java('keytool')
    apktool = find_apktool(a.apktool)
    bt, zipalign = find_build_tools(a.build_tools)

    print('[1/6] Checking the APK')
    if not os.path.isfile(a.apk):
        die('file not found: ' + a.apk)
    got = sha256(a.apk)
    if got != data['apk_sha256']:
        die('this is not the expected APK.\n  expected SHA-256 %s\n  found    SHA-256 %s\n'
            'The patch only fits the Mi Drone app V 3.1.67.1 (version code 367, 87266197 bytes).' % (data['apk_sha256'], got))
    ver = run([java, '-jar', apktool, '--version'], 'apktool').strip().splitlines()[-1].strip()
    if ver != data['apktool']:
        print('  WARNING: apktool %s found, the patch was made with %s. If a step fails, use that version.'
              % (ver, data['apktool']))

    print('[2/6] Unpacking (takes a minute)')
    work = os.path.abspath(a.work)
    shutil.rmtree(work, ignore_errors=True)
    os.makedirs(work)
    src = os.path.join(work, data['apk_name'])
    shutil.copyfile(a.apk, src)
    dec = os.path.join(work, 'dec')
    run([java, '-jar', apktool, 'd', '-f', '-o', dec, src], 'unpacking')

    print('[3/6] Applying %d changes in %d files, adding %d files'
          % (sum(len(v['ops']) for v in data['files'].values()), len(data['files']), len(data['add'])))
    for rel, info in data['files'].items():
        p = os.path.join(dec, *rel.split('/'))
        if not os.path.isfile(p):
            die('expected file is missing after unpacking: ' + rel)
        raw = open(p, 'rb').read().replace(b'\r\n', b'\n')
        if hashlib.sha256(raw).hexdigest() != info['orig_sha256']:
            print('  note: %s differs from the expected original, trying anyway' % rel)
        new = b'\n'.join(apply_ops(raw.split(b'\n'), info['ops'], rel))
        if hashlib.sha256(new).hexdigest() != info['new_sha256']:
            die('result check failed for ' + rel)
        with open(p, 'wb') as f:
            f.write(new)
    for rel in data['add']:
        dst = os.path.join(dec, *rel.split('/'))
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(PATCHES, 'files', *rel.split('/')), dst)

    print('[4/6] Rebuilding (takes a few minutes)')
    unsigned = os.path.join(work, 'unsigned.apk')
    run([java, '-jar', apktool, 'b', '-o', unsigned, dec], 'rebuilding')
    with zipfile.ZipFile(unsigned) as z:
        n = 2
        while 'classes%d.dex' % n in z.namelist():
            n += 1
    with zipfile.ZipFile(unsigned, 'a', zipfile.ZIP_DEFLATED) as z:
        z.write(os.path.join(PATCHES, 'classes3.dex'), 'classes%d.dex' % n)
    aligned = os.path.join(work, 'aligned.apk')
    run([zipalign, '-p', '-f', '4', unsigned, aligned], 'zipalign')

    print('[5/6] Signing')
    ks, pwfile = a.keystore, a.ks_pass_file
    if not ks:
        ks = os.path.abspath('midrone-patch.jks')
        pwfile = os.path.abspath('midrone-patch.pass')
        if not os.path.isfile(ks):
            with open(pwfile, 'w') as f:
                f.write(secrets.token_urlsafe(18))
            run([keytool, '-genkeypair', '-keystore', ks, '-storepass:file', pwfile, '-keypass:file', pwfile,
                 '-alias', a.ks_alias, '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000',
                 '-dname', 'CN=MiDrone patched'], 'creating the signing key')
            print('  created signing key %s (password in %s) - keep both for later updates' % (ks, pwfile))
    if not pwfile or not os.path.isfile(pwfile):
        die('keystore password file missing (use --ks-pass-file).')
    signer = os.path.join(bt, 'lib', 'apksigner.jar')
    out = os.path.abspath(a.out)
    run([java, '-jar', signer, 'sign', '--ks', ks, '--ks-pass', 'file:' + pwfile, '--ks-key-alias', a.ks_alias,
         '--out', out, aligned], 'signing')
    run([java, '-jar', signer, 'verify', out], 'verifying the signature')

    print('[6/6] Done')
    if not a.keep_work:
        shutil.rmtree(work, ignore_errors=True)
    print('\n  ' + out)
    print('\nInstall it with:  adb install -r "%s"' % out)
    print('If the original app (or a build signed with another key) is installed, uninstall it first.')


if __name__ == '__main__':
    main()
