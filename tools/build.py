#!/usr/bin/env python3
"""Offline first. Build for Android with Android SDK 34; the classic build uses a pinned upstream archive. Never imports APK bytecode or manifest."""
from pathlib import Path
import os,shutil,subprocess,tempfile,zipfile,hashlib,argparse,platform
from phone_kws_assets import PhoneAssets
SRC=Path(__file__).resolve().parents[1]; PIN='684ff5f2fad914558f2930260cb333ba0a47ea9f3ae94c09963cb7648fc37996'
MODEL=['tokens.txt','encoder-epoch-12-avg-2-chunk-16-left-64.onnx','decoder-epoch-12-avg-2-chunk-16-left-64.onnx','joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx']
LIB=['libsherpa-onnx-c-api.so','libc++_shared.so','libonnxruntime.so','liblx04-kws.so']
def main():
 a=argparse.ArgumentParser();a.add_argument('--variant',choices=['lx04','android'],default='lx04');a.add_argument('--upstream',type=Path,help='Pinned LX04 0.1.0 archive; with --variant android, embed only its board-specific offline keyword runtime and model');a.add_argument('--phone-kws',type=Path,help='Optional pinned ARMv7 and ARM64 keyword runtime + model cache (Android variant only)');a.add_argument('--sdk',default=os.getenv('ANDROID_SDK_ROOT') or os.getenv('ANDROID_HOME'),type=Path);a.add_argument('--out',type=Path,default=None);a.add_argument('--keystore',required=True,type=Path);a.add_argument('--alias',default='xiaohe-preview');a.add_argument('--pass-env',default='XHR_KS_PASS');opt=a.parse_args()
 if not opt.sdk:a.error('Provide SDK via --sdk or ANDROID_SDK_ROOT')
 if not os.environ.get(opt.pass_env):a.error('Set the name in --pass-env before signing')
 classic=opt.variant=='lx04'
 if classic and opt.phone_kws:a.error('--phone-kws only applies to --variant android')
 phone=PhoneAssets(opt.phone_kws) if opt.phone_kws else None
 if classic and not opt.upstream:a.error('The LX04 variant requires the exact pinned upstream APK')
 if not classic and opt.upstream and not phone:a.error('For a universal build with the dedicated LX04 listener, also provide --phone-kws')
 if opt.upstream and hashlib.sha256(opt.upstream.read_bytes()).hexdigest()!=PIN:raise ValueError('Untrusted LX04 input; exact pinned APK required')
 if not opt.out:opt.out=SRC/'artifacts'/('xiaohe-hermes-desktop-lx04.apk' if classic else 'xiaohe-hermes-desktop-android.apk')
 if not opt.keystore.is_file():raise FileNotFoundError('Specify your own keystore, do not put it in this repository')
 tools=opt.sdk/'build-tools/34.0.0';j=opt.sdk/'platforms/android-34/android.jar';windows=platform.system()=='Windows'
 def exe(name):return str(tools/(name+('.bat' if name in ['d8','apksigner'] else '.exe') if windows else name))
 def run(args):subprocess.run(list(map(str,args)),check=True)
 with tempfile.TemporaryDirectory(prefix='xiaohe-build-') as tmp:
  d=Path(tmp);classes=d/'classes';dex=d/'dex';classes.mkdir();dex.mkdir()
  javac=shutil.which('javac');cmd=[javac] if javac else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
  java=sorted((SRC/'app/java').rglob('*.java'))
  dependencies=phone.dex_inputs(d) if phone else []
  if phone:java+=sorted((SRC/'app/phone-kws/java').rglob('*.java'))
  classpath=os.pathsep.join(map(str,(j,*dependencies)))
  run(cmd+['-parameters','-source','8','-target','8','-encoding','UTF-8','-cp',classpath,'-d',classes,*java])
  # d8.bat starts through cmd.exe, whose argument limit is much lower than javac's.
  compiled_classes=d/'compiled.jar'
  with zipfile.ZipFile(compiled_classes,'w',zipfile.ZIP_DEFLATED) as archive:
   for f in sorted(classes.rglob('*.class')):archive.write(f,f.relative_to(classes).as_posix())
  run([exe('d8'),'--min-api','27','--lib',j,'--output',dex,compiled_classes,*dependencies])
  u=d/'unsigned.apk'
  manifest=SRC/'app'/('AndroidManifest.xml' if classic else 'AndroidManifest.android.xml')
  resources=[]
  if not classic:
   compiled=d/'resources.zip'
   run([exe('aapt2'),'compile','--dir',SRC/'app/res','-o',compiled])
   resources=['-R',compiled]
  run([exe('aapt2'),'link','-o',u,'-I',j,'--manifest',manifest,*resources])
  with zipfile.ZipFile(u,'a',zipfile.ZIP_DEFLATED) as out:
   for f in sorted(dex.glob('classes*.dex')):out.write(f,f.name)
   if opt.upstream:
    with zipfile.ZipFile(opt.upstream) as up:
     # Only the explicit runtime+model allowlist. Never import APK bytecode/manifest/config.
     model_dir='assets/model/' if classic else 'assets/lx04-default-kws/'
     for name in MODEL:out.writestr(model_dir+name,up.read('assets/model/'+name))
     for name in LIB:
      member='lib/armeabi-v7a/'+name
      out.writestr(member,up.read(member))
     wake=(SRC/'app/assets/kws/wake.txt').read_text(encoding='utf-8').strip()
     tok={l.split()[0] for l in up.read('assets/model/tokens.txt').decode().splitlines() if l.strip()}
     if not all(t in tok for t in wake.split() if t[0] not in '#@:'):raise ValueError('Wake phoneme not in model vocabulary')
     out.writestr(model_dir+'wake.txt',wake+'\n')
   if phone:phone.package(out)
   for f in sorted((SRC/'app/assets/licenses').rglob('*')):
    if f.is_file():out.write(f,'assets/'+f.relative_to(SRC/'app/assets').as_posix())
  aligned=d/'aligned.apk';run([exe('zipalign'),'-f','4',u,aligned]);opt.out.parent.mkdir(parents=True,exist_ok=True)
  run([exe('apksigner'),'sign','--ks',opt.keystore,'--ks-key-alias',opt.alias,'--ks-pass','env:'+opt.pass_env,'--out',opt.out,aligned]);run([exe('apksigner'),'verify','--verbose','--print-certs',opt.out]);run([exe('zipalign'),'-c','4',opt.out])
  print('SHA256',hashlib.sha256(opt.out.read_bytes()).hexdigest(),opt.out.name)
if __name__=='__main__':main()
