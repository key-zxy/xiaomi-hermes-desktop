import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

/** Sherpa-ONNX Android API. Only included in the optional phone wake variant. */
public final class AndroidKeywordBackend implements KwsEngine.Backend {
    private final KeywordSpotter spotter;
    private final String phrase;
    private OnlineStream stream;
    public AndroidKeywordBackend(File path) throws IOException {
        File keywords=new File(path,"wake.txt");
        if(!keywords.isFile()||keywords.length()>512)throw new IOException("Invalid wake phrase file");
        try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(keywords), StandardCharsets.UTF_8))){
            String text=r.readLine();
            int label=text==null?-1:text.lastIndexOf(" @");
            if(label<0||label+2>=text.length()||r.readLine()!=null)throw new IOException("Invalid wake phrase rule");
            phrase=text.substring(label+2);
        }
        OnlineModelConfig model=new OnlineModelConfig();
        OnlineTransducerModelConfig transducer=new OnlineTransducerModelConfig();
        transducer.setEncoder(file(path,"encoder.onnx"));
        transducer.setDecoder(file(path,"decoder.onnx"));
        transducer.setJoiner(file(path,"joiner.onnx"));
        model.setTransducer(transducer);
        model.setTokens(file(path,"tokens.txt"));
        model.setModelType("zipformer2");
        model.setProvider("cpu");
        model.setNumThreads(1);
        KeywordSpotterConfig config=new KeywordSpotterConfig();
        config.setModelConfig(model);
        config.setKeywordsFile(keywords.getAbsolutePath());
        config.setKeywordsThreshold(.20f);
        spotter=new KeywordSpotter(null,config);
        try {stream=spotter.createStream("");}
        catch(RuntimeException|LinkageError failure){spotter.release();throw failure;}
    }

    private static String file(File dir,String name) throws IOException {
        File f=new File(dir,name);
        if(!f.isFile()||f.length()==0)throw new IOException("Incomplete wake model");
        return f.getAbsolutePath();
    }

    @Override public boolean feed(float[] samples) {
        if(stream==null)throw new IllegalStateException("Closed KWS");
        stream.acceptWaveform(samples,16000);
        while(spotter.isReady(stream)){
            spotter.decode(stream);
            if(phrase.equals(spotter.getResult(stream).getKeyword())){
                spotter.reset(stream);
                return true;
            }
        }
        return false;
    }

    @Override public boolean mentionsWake(String text) {
        return text!=null && Normalizer.normalize(text,Normalizer.Form.NFKC)
                .replaceAll("[\\p{P}\\p{Z}\\s]","").contains(phrase);
    }

    @Override public void reset() { if(stream!=null)spotter.reset(stream); }
    @Override public void close() {
        if(stream!=null){try{stream.release();}finally{stream=null;spotter.release();}}
    }
}
