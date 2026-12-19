"""Use official public WAV samples to exercise the shipped model and optional Android binding
with the same Sherpa JNI version on Win64. No phone, phone account, or microphone needed."""
import argparse, os, platform, shutil, subprocess, sys, tarfile, tempfile, zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
sys.dont_write_bytecode=True
sys.path.insert(0,str(ROOT/'tools'))
from phone_kws_assets import MODEL, MODEL_FILES, PhoneAssets, verify

WIN_NATIVE='sherpa-onnx-native-lib-win-x64-2.0.4.jar'
WIN_RELEASE_SHA='016f0c7b3412e7d0e701b96bf5cad6ceb01192759ef0e56ad03e872959a1e804'


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('cache',type=Path)
    p.add_argument('--jdk-bin',type=Path)
    args=p.parse_args()
    if platform.system()!='Windows' or platform.machine() not in ('AMD64','x86_64'):
        p.error('This offline native fixture requires a Windows x64 JDK')
    cache=args.cache.resolve()
    lib=cache/WIN_NATIVE
    verify(lib,8784831,WIN_RELEASE_SHA)
    assets=PhoneAssets(cache)
    def tool(name):
        return str(args.jdk_bin/(name+'.exe')) if args.jdk_bin else shutil.which(name) or name
    with tempfile.TemporaryDirectory(prefix='xiaohe-kws-native-') as tmp:
        d=Path(tmp)
        model=d/'model';windows=d/'dll';wav=d/'wav';classes=d/'classes'
        for f in (model,windows,wav,classes):f.mkdir()
        deps=assets.dex_inputs(d)
        with zipfile.ZipFile(lib) as jars:
            for f in ('onnxruntime.dll','sherpa-onnx-jni.dll'):
                (windows/f).write_bytes(jars.read('sherpa-onnx/native/win-x64/'+f))
        with tarfile.open(cache/MODEL,mode='r:bz2') as tar:
            root=MODEL.removesuffix('.tar.bz2')
            for dst,(src,size) in MODEL_FILES.items():
                with tar.extractfile(root+'/'+src) as f:(model/dst).write_bytes(f.read())
            for i in range(7):
                name=f'{i}.wav'
                with tar.extractfile(root+'/test_wavs/'+name) as f:(wav/name).write_bytes(f.read())
        stub=d/'AssetManager.java'
        stub.write_text('package android.content.res; public class AssetManager {}',encoding='utf-8')
        sources=[stub,ROOT/'tests/phone_kws/PhoneKeywordNativeTest.java',ROOT/'app/phone-kws/java/AndroidKeywordBackend.java',
            ROOT/'app/java/local/xiaohe/relay/PhoneWakeRule.java']
        sources.extend(ROOT/'app/java'/(f+'.java') for f in ['KwsEngine','VoiceTurnPolicy','LocalBarge'])
        subprocess.run([tool('javac'),'-encoding','UTF-8','-cp',os.pathsep.join(map(str,deps)),
                        '-d',str(classes),*map(str,sources)],check=True)
        env={**os.environ,'PATH':str(windows)+os.pathsep+os.environ.get('PATH','')}
        subprocess.run([tool('java'),'-Djava.library.path='+str(windows),'-cp',os.pathsep.join(map(str,[classes,*deps])),
                        'PhoneKeywordNativeTest',str(model),str(wav),str(windows/'onnxruntime.dll')],check=True,timeout=35,env=env,cwd=d)

if __name__=='__main__':main()
