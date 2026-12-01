import pathlib, subprocess, sys, tarfile, tempfile, shutil
out=pathlib.Path(sys.argv[1]); out.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory() as temp:
    npm=shutil.which('npm.cmd') or shutil.which('npm')
    if not npm: raise SystemExit('Install Node.js (npm) first.')
    subprocess.run([npm,'pack','lamejs@1.2.1','--pack-destination',temp],check=True)
    with tarfile.open(next(pathlib.Path(temp).glob('*.tgz'))) as f:
        (out/'lame.min.js').write_bytes(f.extractfile('package/lame.min.js').read())
        for member in f.getmembers():
            if member.isfile() and pathlib.PurePosixPath(member.name).name.lower().startswith(('license','copying')):
                (out/('lamejs-'+pathlib.PurePosixPath(member.name).name)).write_bytes(f.extractfile(member).read())
