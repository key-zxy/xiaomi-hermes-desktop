import java.io.File;
import java.lang.reflect.InvocationTargetException;

/** Generic device-local keyword recognition selected by the configured wake profile. */
public final class KwsEngine implements AutoCloseable {
 public interface Backend extends AutoCloseable { boolean feed(float[] samples); void reset(); boolean mentionsWake(String text); void close(); }
 private final Backend backend;
 public KwsEngine(String directory) {
  File modelDir=new File(directory);
  if(!new File(modelDir,"encoder.onnx").isFile()) throw new IllegalStateException("Configured wake model is unavailable");
  backend=open(modelDir);
 }
 private static Backend open(File modelDir) {
  try { return (Backend)Class.forName("AndroidKeywordBackend").getConstructor(File.class).newInstance(modelDir); }
  catch(InvocationTargetException failure){Throwable cause=failure.getCause();if(cause instanceof RuntimeException)throw (RuntimeException)cause;if(cause instanceof Error)throw (Error)cause;throw new IllegalStateException("Could not initialize configured keyword model",cause);}
  catch(ReflectiveOperationException unavailable){throw new IllegalStateException("Configured keyword runtime is unavailable",unavailable);}
 }
 public boolean feed(float[] samples){return backend.feed(samples);}
 public boolean mentionsWake(String text){return backend.mentionsWake(text);}
 public void reset(){backend.reset();}
 public void close(){backend.close();}
}
