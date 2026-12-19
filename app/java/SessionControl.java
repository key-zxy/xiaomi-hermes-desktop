import java.util.concurrent.atomic.AtomicReference;

/** Process-local controls shared by the Android service and screen. */
public final class SessionControl {
    private static final AtomicReference<String> pending=new AtomicReference<String>();
    public static volatile boolean enabled=true, active=false, speaking=false;
    static KwsEngine engine;
    public static volatile java.net.Socket socket;
    public static void stop(){enabled=false;java.net.Socket s=socket;if(s!=null)try{s.close();}catch(java.io.IOException ignored){}}
    public static void start(){enabled=true;clear();}
    public static void request(String command) {
        if((active && ("interrupt".equals(command)||"end".equals(command))) || (!active && "wake".equals(command)))pending.updateAndGet(old->"end".equals(old)?old:command);
    }
    static String poll() {return pending.getAndSet(null);}
    static void clear() {pending.set(null);active=false;speaking=false;}
}
