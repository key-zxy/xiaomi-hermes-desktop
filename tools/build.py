#!/usr/bin/env python3
"""Offline first. Build with Android SDK 34 and a pinned upstream archive. Never imports APK bytecode or manifest."""
from pathlib import Path
import os,shutil,subprocess,tempfile,zipfile,hashlib,argparse,platform
SRC=Path(__file__).resolve().parents[1]; PIN='684ff5f2fad914558f2930260cb333ba0a47ea9f3ae94c09963cb7648fc37996'
MODEL=['tokens.txt','encoder-epoch-12-avg-2-chunk-16-left-64.onnx','decoder-epoch-12-avg-2-chunk-16-left-64.onnx','joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx']
LIB=['libsherpa-onnx-c-api.so','libc++_shared.so','libonnxruntime.so','liblx04-kws.so']
def main():
 a=argparse.ArgumentParser();a.add_argument('--upstream',type=Path,required=True);a.add_argument('--sdk',default=os.getenv('ANDROID_SDK_ROOT') or os.getenv('ANDROID_HOME'),type=Path);a.add_argument('--out',type=Path,default=SRC/'artifacts/xiaomi-hermes-desktop-0.1.15-preview.apk');a.add_argument('--keystore',required=True,type=Path);a.add_argument('--alias',default='xiaohe-preview');a.add_argument('--pass-env',default='XHR_KS_PASS');opt=a.parse_args()
 if not opt.sdk:a.error('Provide SDK via --sdk or ANDROID_SDK_ROOT')
 if not os.environ.get(opt.pass_env):a.error('Set the name in --pass-env before signing')
 if hashlib.sha256(opt.upstream.read_bytes()).hexdigest()!=PIN:raise ValueError('Untrusted APK hash; do not use')
 if not opt.keystore.is_file():raise FileNotFoundError('Specify your own keystore, do not put it in this repository')
 tools=opt.sdk/'build-tools/34.0.0';j=opt.sdk/'platforms/android-34/android.jar';windows=platform.system()=='Windows'
 def exe(name):return str(tools/(name+('.bat' if name in ['d8','apksigner'] else '.exe') if windows else name))
 def run(args):subprocess.run(list(map(str,args)),check=True)
 with tempfile.TemporaryDirectory(prefix='xiaohe-build-') as tmp:
  d=Path(tmp);classes=d/'classes';dex=d/'dex';classes.mkdir();dex.mkdir()
  javac=shutil.which('javac');cmd=[javac] if javac else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
  java=sorted((SRC/'app/java').rglob('*.java'));run(cmd+['-parameters','-source','8','-target','8','-encoding','UTF-8','-cp',j,'-d',classes,*java]);run([exe('d8'),'--min-api','27','--lib',j,'--output',dex,*sorted(classes.rglob('*.class'))])
  u=d/'unsigned.apk';run([exe('aapt2'),'link','-o',u,'-I',j,'--manifest',SRC/'app/AndroidManifest.xml'])
  with zipfile.ZipFile(u,'a',zipfile.ZIP_DEFLATED) as out,zipfile.ZipFile(opt.upstream) as up:
   out.write(dex/'classes.dex','classes.dex')
   # Explicit runtime + model allowlist. NO classes.dex, resources, hooks, configuration, old wake or signatures from upstream.
   for name in [*['assets/model/'+n for n in MODEL],*['lib/armeabi-v7a/'+n for n in LIB]]:out.writestr(name,up.read(name))
   wake=(SRC/'app/assets/kws/wake.txt').read_text(encoding='utf-8').strip();tok={l.split()[0] for l in up.read('assets/model/tokens.txt').decode().splitlines() if l.strip()}
   assert all(t in tok for t in wake.split() if t[0] not in '#@:'),'Wake phoneme not in model vocabulary'
   out.writestr('assets/model/wake.txt',wake+'\n')
   for name in ('licenses',):
    for f in sorted((SRC/'app/assets'/name).rglob('*')):
     if f.is_file():out.write(f,'assets/'+f.relative_to(SRC/'app/assets').as_posix())
  aligned=d/'aligned.apk';run([exe('zipalign'),'-f','4',u,aligned]);opt.out.parent.mkdir(parents=True,exist_ok=True)
  run([exe('apksigner'),'sign','--ks',opt.keystore,'--ks-key-alias',opt.alias,'--ks-pass','env:'+opt.pass_env,'--out',opt.out,aligned]);run([exe('apksigner'),'verify','--verbose','--print-certs',opt.out]);run([exe('zipalign'),'-c','4',opt.out])
  print('SHA256',hashlib.sha256(opt.out.read_bytes()).hexdigest(),opt.out.name)
if __name__=='__main__':main()
