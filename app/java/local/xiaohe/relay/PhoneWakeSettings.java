package local.xiaohe.relay;

import android.content.Context;
import android.os.Build;
import android.os.Process;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Private on-device model and phrase configuration for the optional Android KWS build. */
public final class PhoneWakeSettings {
    public static final String DEFAULT_PHRASE="小赫小赫";
    private static final String ASSETS="phone-kws/";
    private static final String MODEL="model-phone-zh-wenetspeech-v1";
    private static final String[] MODEL_FILES={"encoder.onnx","decoder.onnx","joiner.onnx","tokens.txt"};
    private static final int[] MODEL_LENGTHS={3990821,675349,65242,1627};
    private PhoneWakeSettings() {}

    /** Build and ABI support. The worker independently verifies native init and microphone access. */
    public static boolean isSupported(Context c) {
        if (c==null || DeviceProfile.isLx04(c)) return false;
        boolean arm64=Process.is64Bit();
        if (!Arrays.asList(Build.SUPPORTED_ABIS).contains(arm64 ? "arm64-v8a" : "armeabi-v7a")) return false;
        try (InputStream in=c.getAssets().open(ASSETS+(arm64 ? "arm64-v1" : "arm32-v1"))) { return in.read()=='1'; }
        catch(IOException unavailable){ return false; }
    }

    public static String validate(Context c,String phrase,String pinyin) throws IOException {
        if(!isSupported(c)) throw new IOException("没有可用的本地热词模型");
        String clean=PhoneWakeRule.normalizePhrase(phrase);
        if(pinyin==null||pinyin.trim().isEmpty()) {
            if(DEFAULT_PHRASE.equals(clean))pinyin="xiao3 he4 xiao3 he4";
            else {
                if(Build.VERSION.SDK_INT<29)
                    throw new IllegalArgumentException("Android 8/9 请填写逐字带声调的拼音");
                try {pinyin=Pinyin.hanLatin(clean);}
                catch(RuntimeException unavailable){
                    throw new IllegalArgumentException("无法自动识别读音，请填写逐字带声调的拼音",unavailable);
                }
            }
        }
        try(InputStream in=c.getAssets().open(ASSETS+"tokens.txt");
            Reader r=new InputStreamReader(in,StandardCharsets.UTF_8)){
            return PhoneWakeRule.compile(clean,pinyin,r);
        }
    }

    /** All writes stay in the app's files dir. Models are immutable per release; only wake.txt changes. */
    public static synchronized String prepare(Context c,String phrase,String pinyin) throws IOException {
        String rule=validate(c,phrase,pinyin);
        // The default LX04 path's keyword rule, float encoder, and C decoder settings are
        // one known-good unit. A custom phrase must still use the configurable engine.
        if(DeviceProfile.lx04Hardware() && !Process.is64Bit() && DEFAULT_PHRASE.equals(phrase)){
            String dedicated=prepareLx04Default(c,rule);
            if(dedicated!=null)return dedicated;
        }
        File directory=new File(c.getFilesDir(),MODEL);
        if(!directory.isDirectory()&&!directory.mkdir())throw new IOException("Cannot create private wake model directory");
        for(int i=0;i<MODEL_FILES.length;i++){
            File f=new File(directory,MODEL_FILES[i]);int size=MODEL_LENGTHS[i];
            if(f.isFile()&&f.length()==size)continue;
            try(InputStream in=c.getAssets().open(ASSETS+MODEL_FILES[i])){atomicCopy(f,in,size);}
        }
        byte[] line=(rule+"\n").getBytes(StandardCharsets.UTF_8);
        try(InputStream in=new ByteArrayInputStream(line)){atomicCopy(new File(directory,"wake.txt"),in,line.length);}
        return directory.getAbsolutePath();
    }

    private static final String LX04_DIR="lx04-default-kws/";
    private static final String[] LX04_FILES={"tokens.txt","encoder-epoch-12-avg-2-chunk-16-left-64.onnx",
        "decoder-epoch-12-avg-2-chunk-16-left-64.onnx","joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"};
    private static final int[] LX04_LENGTHS={1627,11515119,675349,65242};
    private static String prepareLx04Default(Context c,String compiled) throws IOException {
        String stock;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open(LX04_DIR+"wake.txt"),StandardCharsets.UTF_8))){
            stock=r.readLine();
            if(stock==null||stock.length()>512||r.readLine()!=null)throw new IOException("Invalid LX04 keyword resource");
        }catch(FileNotFoundException optional){return null;} // A lite build can omit this dedicated backend.
        if(!SpeakerMicProfile.matchesBoardRule(stock,compiled))return null;
        File directory=new File(c.getFilesDir(),"kws-lx04-684ff5f2-v1");
        if(!directory.isDirectory()&&!directory.mkdir())throw new IOException("Cannot create dedicated wake model directory");
        for(int i=0;i<LX04_FILES.length;i++){
            File f=new File(directory,LX04_FILES[i]);int size=LX04_LENGTHS[i];
            if(f.isFile()&&f.length()==size)continue;
            try(InputStream in=c.getAssets().open(LX04_DIR+LX04_FILES[i])){atomicCopy(f,in,size);}
        }
        byte[] line=(stock+"\n").getBytes(StandardCharsets.UTF_8);
        try(InputStream in=new ByteArrayInputStream(line)){atomicCopy(new File(directory,"wake.txt"),in,line.length);}
        return directory.getAbsolutePath();
    }

    private static void atomicCopy(File f,InputStream in,int size) throws IOException {
        File part=File.createTempFile("wake-", ".partial",f.getParentFile());
        try {
            try(FileOutputStream out=new FileOutputStream(part)) {
                byte[] b=new byte[32*1024];
                int total=0;for(int n;(n=in.read(b))!=-1;){
                    total+=n;if(total>size)throw new IOException("Unexpected wake asset length");
                    out.write(b,0,n);
                }
                if(total!=size)throw new IOException("Truncated wake asset");
                out.getFD().sync();
            }
            if(!part.renameTo(f))throw new IOException("Could not update file in private wake directory");
        } finally { if(part.exists())part.delete(); }
    }

    // Kept in a separate class so old Android versions do not load an API 29 type at all.
    private static class Pinyin {
        static String hanLatin(String phrase){ return android.icu.text.Transliterator.getInstance("Han-Latin").transliterate(phrase); }
    }
}