#!/usr/bin/env python3
"""Deterministic generic Android build. Hardware differences are profile data, not build variants."""
from pathlib import Path
import os, shutil, subprocess, tempfile, zipfile, hashlib, argparse, platform
from wake_assets import WakeAssets
SRC=Path(__file__).resolve().parents[1]

def main():
 p=argparse.ArgumentParser(description=__doc__)
 p.add_argument('--sdk',default=os.getenv('ANDROID_SDK_ROOT') or os.getenv('ANDROID_HOME'),type=Path)
 p.add_argument('--profile',default='android')
 p.add_argument('--wake-assets',type=Path)
 p.add_argument('--out',type=Path,default=None)
 p.add_argument('--keystore',required=True,type=Path);p.add_argument('--alias',default='xiaohe-preview');p.add_argument('--pass-env',default='XHR_KS_PASS')
 opt=p.parse_args()
 if not opt.sdk:p.error('Provide SDK via --sdk or ANDROID_SDK_ROOT')
 if not os.environ.get(opt.pass_env):p.error('Set the name in --pass-env before signing')
 if not opt.profile or not opt.profile.replace('-','').isalnum():p.error('profile must be a lowercase identifier')
 wake=WakeAssets(opt.wake_assets) if opt.wake_assets else None
 if not opt.out:opt.out=SRC/'artifacts'/f'xiaohe-hermes-desktop-{opt.profile}.apk'
 if not opt.keystore.is_file():raise FileNotFoundError('Specify your own keystore')
 tools=opt.sdk/'build-tools/34.0.0';j=opt.sdk/'platforms/android-34/android.jar';windows=platform.system()=='Windows'
 def exe(name):return str(tools/(name+('.bat' if name in ['d8','apksigner'] else '.exe') if windows else name))
 def run(args):subprocess.run(list(map(str,args)),check=True)
 with tempfile.TemporaryDirectory(prefix='xiaohe-build-') as tmp:
  d=Path(tmp); classes=d/'classes'; dex=d/'dex'; classes.mkdir();dex.mkdir()
  javac=shutil.which('javac');cmd=[javac] if javac else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
  java=sorted((SRC/'app/java').rglob('*.java'))
  deps=wake.dex_inputs(d) if wake else []
  if wake: java += sorted((SRC/'app/wake-model/java').rglob('*.java'))
  cp=os.pathsep.join(map(str,(j,*deps)));run(cmd+['-parameters','-source','8','-target','8','-encoding','UTF-8','-cp',cp,'-d',classes,*java])
  jar=d/'compiled.jar'
  with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED) as z:
   for f in sorted(classes.rglob('*.class')):z.write(f,f.relative_to(classes).as_posix())
  run([exe('d8'),'--min-api','27','--lib',j,'--output',dex,jar,*deps])
  unsigned=d/'unsigned.apk';compiled=d/'resources.zip';manifest=SRC/'app/AndroidManifest.android.xml'
  run([exe('aapt2'),'compile','--dir',SRC/'app/res','-o',compiled]);run([exe('aapt2'),'link','-o',unsigned,'-I',j,'--manifest',manifest,'-R',compiled])
  with zipfile.ZipFile(unsigned,'a',zipfile.ZIP_DEFLATED) as out:
   for f in sorted(dex.glob('classes*.dex')):out.write(f,f.name)
   if wake:wake.package(out)
   for f in sorted((SRC/'app/assets/licenses').rglob('*')):
    if f.is_file():out.write(f,'assets/'+f.relative_to(SRC/'app/assets').as_posix())
  aligned=d/'aligned.apk';run([exe('zipalign'),'-f','4',unsigned,aligned]);opt.out.parent.mkdir(parents=True,exist_ok=True)
  run([exe('apksigner'),'sign','--ks',opt.keystore,'--ks-key-alias',opt.alias,'--ks-pass','env:'+opt.pass_env,'--out',opt.out,aligned]);run([exe('apksigner'),'verify','--verbose','--print-certs',opt.out]);run([exe('zipalign'),'-c','4',opt.out])
  print('SHA256',hashlib.sha256(opt.out.read_bytes()).hexdigest(),opt.out.name)
if __name__=='__main__':main()
