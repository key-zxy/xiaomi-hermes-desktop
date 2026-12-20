#!/usr/bin/env python3
"""Offline-pinned optional ARMv7/ARM64 mobile KWS dependencies. No prior APK is repackaged."""
import argparse, hashlib, pathlib, shutil, struct, tarfile, urllib.request, zipfile

RELEASE='https://github.com/k2-fsa/sherpa-onnx/releases/download/'
MAVEN='https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/'
KOTLIN_SOURCE='https://raw.githubusercontent.com/JetBrains/kotlin/v1.7.20/license/'
AAR='sherpa-onnx-static-link-onnxruntime-2.0.4.aar'
MODEL='sherpa-onnx-kws-zipformer-wenetspeech-3.3M-2024-01-01-mobile.tar.bz2'
KOTLIN='kotlin-stdlib-1.7.20.jar'
LOCKED={
 AAR: (RELEASE+'v2.0.4/'+AAR,42076452,'0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087'),
 MODEL: (RELEASE+'kws-models/'+MODEL,15292881,'b812a043aef628a6915f89cb9a94e55f8e87e89ff904b516f822d7e0a3e6de2b'),
 KOTLIN: (MAVEN+'kotlin-stdlib/1.7.20/'+KOTLIN,1537347,'7779ec96b9acbf92ca023858ac04543f9d2c3bdf1722425fff42f25ff3acfc9b'),
 'Kotlin-LICENSE.txt': (KOTLIN_SOURCE+'LICENSE.txt',11358,'cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30'),
 'Kotlin-NOTICE.txt': (KOTLIN_SOURCE+'NOTICE.txt',482,'cc17c8326121c16c7fa0a9f88891f4348d8ea1587f7a15a55f368f50fa524c12'),
}
MODEL_FILES={
 'encoder.onnx': ('encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx',3990821),
 'decoder.onnx': ('decoder-epoch-12-avg-2-chunk-16-left-64.onnx',675349),
 'joiner.onnx': ('joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx',65242),
 'tokens.txt': ('tokens.txt',1627),
}
LIB='libsherpa-onnx-jni.so'


def verify(path,size,digest):
    if not path.is_file() or path.stat().st_size!=size:
        raise ValueError(f'Missing or wrong size: {path.name}')
    h=hashlib.sha256()
    with path.open('rb') as f:
        for b in iter(lambda:f.read(1024*1024),b''):h.update(b)
    if h.hexdigest()!=digest:raise ValueError(f'Checksum failed: {path.name}')


def fetch(root):
    root.mkdir(parents=True,exist_ok=True)
    for filename,(url,size,sha256) in LOCKED.items():
        dest=root/filename
        if dest.exists():
            verify(dest,size,sha256);continue
        req=urllib.request.Request(url,headers={'User-Agent':'XiaoheBuild/1.0'})
        tmp=root/(filename+'.partial')
        try:
            with urllib.request.urlopen(req,timeout=90) as src,tmp.open('wb') as out:
                remaining=size
                while remaining>0:
                    chunk=src.read(min(1024*1024,remaining))
                    if not chunk:break
                    out.write(chunk);remaining-=len(chunk)
                if remaining or src.read(1):raise ValueError(f'Unexpected size: {filename}')
            verify(tmp,size,sha256)
            tmp.replace(dest)
        finally:
            if tmp.exists():tmp.unlink()


def assert_android_16k_arm64(b):
    # Official ARM64 JNI binary must be loadable on 4 KiB and 16 KiB page devices.
    if b[:6]!=b'\x7fELF\x02\x01':raise ValueError('Sherpa ARM64 ELF expected')
    _, machine, _, _, phoff, _, _, _, entsz, count, _, _, _=struct.unpack_from('<HHIQQQIHHHHHH',b,16)
    if machine!=183 or entsz!=56 or not count or phoff+count*entsz>len(b):
        raise ValueError('Unexpected ELF machine or program headers')
    segments=0
    for i in range(count):
        kind,_,off,va,_,_,_,align=struct.unpack_from('<IIQQQQQQ',b,phoff+i*entsz)
        if kind==1:
            segments+=1
            if align<16384 or (off-va)%16384:raise ValueError('Sherpa library is not 16 KiB compatible')
    if not segments:raise ValueError('Sherpa ELF has no LOAD segments')


class WakeAssets:
    def __init__(self,root):
        self.root=root
        for name,(_,size,h) in LOCKED.items():verify(root/name,size,h)

    def dex_inputs(self,temp):
        classes=temp/'sherpa-kws-classes.jar'
        with zipfile.ZipFile(self.root/AAR) as a,a.open('classes.jar') as upstream,classes.open('wb') as out:
            shutil.copyfileobj(upstream,out)
        return [classes,self.root/KOTLIN]

    def package(self,apk):
        with zipfile.ZipFile(self.root/AAR) as a:
            lib=a.read('jni/arm64-v8a/'+LIB)
            assert_android_16k_arm64(lib)
            # Compressed libraries are extracted by Android's package installer.
            apk.writestr('lib/arm64-v8a/'+LIB,lib,compress_type=zipfile.ZIP_DEFLATED)
            arm32=a.read('jni/armeabi-v7a/'+LIB)
            if arm32[:6]!=b'\x7fELF\x01\x01' or struct.unpack_from('<H',arm32,18)[0]!=40:raise ValueError('ARM32 ELF expected')
            apk.writestr('lib/armeabi-v7a/'+LIB,arm32,compress_type=zipfile.ZIP_DEFLATED)
        root=MODEL.removesuffix('.tar.bz2')
        with tarfile.open(self.root/MODEL,mode='r:bz2') as tar:
            for dst,(src,size) in MODEL_FILES.items():
                member=tar.getmember(root+'/'+src)
                if not member.isfile() or member.size!=size:raise ValueError('Unexpected wake-model file')
                with tar.extractfile(member) as f:apk.writestr('assets/wake-model/'+dst,f.read())
            with tar.extractfile(root+'/README.md') as f:apk.writestr('assets/licenses/wake-model-model-README.md',f.read())
        apk.writestr('assets/wake-model/arm64-v1','1')
        apk.writestr('assets/wake-model/arm32-v1','1')
        for f in ['Kotlin-LICENSE.txt','Kotlin-NOTICE.txt']:
            apk.write(self.root/f, 'assets/licenses/'+f)


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory',type=pathlib.Path);p.add_argument('--fetch',action='store_true')
    a=p.parse_args()
    if a.fetch:fetch(a.directory)
    WakeAssets(a.directory)
    print('Verified ARMv7/ARM64 Sherpa KWS dependencies from the public pinned sources')

if __name__=='__main__':main()
