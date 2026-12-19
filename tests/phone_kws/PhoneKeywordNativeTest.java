import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class PhoneKeywordNativeTest {
    private static int checks;
    private static final String PHRASE1="周望军",PHRASE2="朱丽楠";
    private static void check(boolean value,String msg){checks++;if(!value)throw new AssertionError(msg);}

    private static String rule(Path model,String phrase,String pinyin)throws IOException{
        try(Reader r=Files.newBufferedReader(model.resolve("tokens.txt"),StandardCharsets.UTF_8)){
            return local.xiaohe.relay.PhoneWakeRule.compile(phrase,pinyin,r);
        }
    }
    private static void bad(Path model,String phrase,String pinyin)throws IOException{
        try{rule(model,phrase,pinyin);throw new AssertionError("Invalid phrase accepted");}
        catch(IllegalArgumentException rejected){checks++;}
    }

    public static void main(String... args)throws Exception{
        // Avoid a stale system ONNX Runtime DLL winning Windows' dependency search.
        System.load(Paths.get(args[2]).toAbsolutePath().toString());
        Path model=Paths.get(args[0]),wavs=Paths.get(args[1]);
        String a=rule(model,PHRASE1,"zhou1 wang4 jun1");
        String b=rule(model,PHRASE2,"zhū lì nán");
        check(a.equals("zh ōu w àng j ūn @"+PHRASE1),"first phrase matches official token format");
        check(b.equals("zh ū l ì n án @"+PHRASE2),"second phrase matches official token format");
        check(rule(model,"小赫小赫","xiao3 he4 xiao3 he4").equals("x iǎo h è x iǎo h è @小赫小赫"),"legacy wake phrase maps to same tokens");
        String love=rule(model,"小爱同学","xiao3 ai4 tong2 xue2");
        check(love.equals("x iǎo ài t óng x ué @小爱同学"),"vowel-initial syllable is unsplit");
        check(love.equals(rule(model," 小爱同学 "," xiǎo  ài tóng xué ")), "typed and ICU-style pinyin have exact same rule");
        check(rule(model,"你好问问","ni3 hao3 wen4 wen4").equals("n ǐ h ǎo w èn w èn @你好问问"),"official written y/w ppinyin convention");
        bad(model,"你好","ni3 hao3");bad(model,"周望军@别的","zhou1 wang4 jun1");
        bad(model,"周望军","zhou1 wang4 jun7");bad(model,"周望军","zhou1 wang4");
        bad(model,"周望军","zhōu1 wang4 jun1");bad(model,"周望军","zhou1 wang4 jun1\n:3");
        bad(model,"周望军","zhou1 wang4 qqq4");bad(model,"a周望军","a zhou1 wang4 jun1");
        bad(model,"周望军","zhou1 wang4 @xia1");

        TestResult ra=detect(model,wavs,a);
        TestResult rb=detect(model,wavs,b);
        check(!ra.hits.isEmpty(),"first user-selected phrase must be found in public recorded samples");
        check(!rb.hits.isEmpty(),"updated user-selected phrase must be found in public recorded samples");
        check(!ra.hits.equals(rb.hits),"changing the rule changes actual trigger results");
        check(ra.silence==0 && rb.silence==0,"silence never woke either model");
        System.out.println("PASS "+checks+" keyword checks with real Sherpa Android AAR classes and official Win64 JNI");
        System.out.println("Recorded test hits before/after changing the wake rule: "+ra.hits+" -> "+rb.hits);
    }

    private static final class TestResult {
        final Set<Integer> hits=new TreeSet<>();int silence;
    }
    private static TestResult detect(Path model,Path wavs,String keyword)throws Exception{
        Files.write(model.resolve("wake.txt"),(keyword+"\n").getBytes(StandardCharsets.UTF_8));
        TestResult result=new TestResult();
        try(KwsEngine backend=new KwsEngine(model.toString())){
            check(backend.mentionsWake("这一句是："+keyword.substring(keyword.lastIndexOf('@')+1)),"reply self-echo uses current phrase");
            check(!backend.mentionsWake("你好，今天天气怎么样？"),"unrelated reply not matched as own wake phrase");
            for(int i=0;i<160;i++)if(backend.feed(new float[320]))result.silence++;
            for(int id=0;id<7;id++){
                backend.reset();
                Path file=wavs.resolve(id+".wav");
                try(javax.sound.sampled.AudioInputStream in=javax.sound.sampled.AudioSystem.getAudioInputStream(file.toFile())){
                    javax.sound.sampled.AudioFormat fmt=in.getFormat();
                    check(fmt.getSampleRate()==16000&&fmt.getChannels()==1&&fmt.getSampleSizeInBits()==16&&!fmt.isBigEndian(),"16k mono WAV format");
                    byte[] bytes=new byte[640];float[] pcm=new float[320];boolean hit=false;
                    for(int count;(count=in.read(bytes))>0;){
                        Arrays.fill(pcm,0);
                        for(int j=0;j<count/2;j++){
                            pcm[j]=(short)((bytes[j*2]&255)|((bytes[j*2+1]&255)<<8));
                            pcm[j]/=32768f;
                        }
                        if(backend.feed(pcm)){hit=true;break;}
                    }
                    for(int n=0;!hit&&n<32;n++)hit=backend.feed(new float[320]);
                    if(hit)result.hits.add(id);
                }
            }
        }
        return result;
    }
}
