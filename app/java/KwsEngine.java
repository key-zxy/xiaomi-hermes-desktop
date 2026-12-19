import java.io.File;
import java.lang.reflect.InvocationTargetException;

/** Device-local keyword recognition. No sockets or microphone files. */
public final class KwsEngine implements AutoCloseable {
    // Only the board-specific 32-bit LX04 model loads this library; other devices use Sherpa Java.
    private static final class ClassicLibrary {
        static { System.loadLibrary("lx04-kws"); }
        static void ensureLoaded() {}
    }
    public interface Backend extends AutoCloseable {
        boolean feed(float[] samples);
        void reset();
        boolean mentionsWake(String text);
        void close();
    }

    private final Backend phone;
    private long handle;
    private static native long create(String directory);
    private static native boolean accept(long handle,float[] samples);
    private static native void reset(long handle);
    private static native void destroy(long handle);

    public KwsEngine(String directory) {
        File modelDir = new File(directory);
        if (new File(modelDir, "encoder.onnx").isFile()) {
            android.util.Log.i("XiaoheTurn","keyword_backend=portable");
            phone=openPhone(modelDir);
        }
        else {
            phone=null;
            android.util.Log.i("XiaoheTurn","keyword_backend=lx04_dedicated");
            ClassicLibrary.ensureLoaded();
            handle=create(directory);
            if (handle==0) throw new IllegalStateException("Failed to initialize LX04 keyword model");
        }
    }

    private static Backend openPhone(File modelDir) {
        try {
            // This class is compiled only with the explicitly selected, pinned AAR.
            return (Backend)Class.forName("AndroidKeywordBackend").getConstructor(File.class).newInstance(modelDir);
        } catch (InvocationTargetException failure) {
            Throwable cause=failure.getCause();
            if (cause instanceof RuntimeException) throw (RuntimeException)cause;
            if (cause instanceof Error) throw (Error)cause;
            throw new IllegalStateException("Could not initialize Android keyword model",cause);
        } catch (ReflectiveOperationException unavailable) {
            throw new IllegalStateException("Optional Android keyword runtime is unavailable",unavailable);
        }
    }

    public boolean feed(float[] samples) {
        if (phone!=null) return phone.feed(samples);
        if (handle==0) throw new IllegalStateException("Closed KWS");
        return accept(handle,samples);
    }

    public boolean mentionsWake(String text) {
        return phone==null ? VoiceTurnPolicy.mentionsWake(text) : phone.mentionsWake(text);
    }

    public void reset() {
        if (phone!=null) phone.reset();
        else if (handle!=0) reset(handle);
    }

    public void close() {
        if (phone!=null) phone.close();
        else if (handle!=0) {destroy(handle);handle=0;}
    }
}