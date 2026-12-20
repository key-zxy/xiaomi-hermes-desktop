package local.xiaohe.relay;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;
import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A single lane owns all AudioRecords. HardwareProfile runs its original local wake listener.
 * The general Android edition binds a visible-Activity microphone service for an explicit
 * tap or an opted-in, on-device wake word. No device mic starts from boot, intents or a sticky restart.
 */
public final class VoiceService extends Service {
    static final ExecutorService lane = Executors.newSingleThreadExecutor();
    private static final DeviceVoiceGate<DeviceBinding> device = new DeviceVoiceGate<>();
    // Main thread only: don't retry a bad model/sensor every time the foreground changes.
    // Re-save different rules or turn wake off/on in Settings to clear a failed opt-in.
    private static ForegroundWakeOptions failedWake;
    private volatile boolean live;
    private boolean queued;
    private PowerManager.WakeLock wl;
    private static final String CHANNEL = "voice";
    private static final int NOTIFICATION = 3;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("relay", MODE_PRIVATE); }
    static boolean permitted(Context c) { return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }
    private static File config(Context c) { return new File(c.getFilesDir(), "service-config.json"); }
    static boolean runnable(Context c) { return !prefs(c).getBoolean("mute", false) && permitted(c) && config(c).isFile(); }
    private static boolean visible(Activity a) {
        return FaceBus.target == a && !a.isFinishing() && !a.isDestroyed();
    }

    private static boolean frontmost(Activity a) {
        if (!(a instanceof FaceActivity) || !visible(a) || !((FaceActivity)a).deviceVoiceFrontmost()) return false;
        PowerManager power = a.getSystemService(PowerManager.class);
        android.app.KeyguardManager lock = a.getSystemService(android.app.KeyguardManager.class);
        return power != null && power.isInteractive() && (lock == null || !lock.isDeviceLocked());
    }
    private static boolean hasMic(Context c) {
        return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MICROPHONE);
    }
    private static ForegroundWakeOptions wanted(Context c) {
        SharedPreferences pref = prefs(c);
        return pref.getBoolean("device_wake_enabled", false)
            ? new ForegroundWakeOptions(pref.getString("device_wake_phrase", WakeSettings.DEFAULT_PHRASE),
                                        pref.getString("device_wake_pinyin", ""))
            : null;
    }

    /** Reconcile device consent/visibility. Without opt-in this never opens the device mic. */
    static void sync(Context c) {
        if (!DeviceProfile.isSpeakerMode(c)) {
            DeviceBinding b = device.current();
            if (b != null && !runnable(c)) { finishDevice(b); b = null; }
            if (!(c instanceof FaceActivity)) return;
            Activity a = (Activity)c;
            ForegroundWakeOptions requested = wanted(c);
            if (failedWake != null && !failedWake.equals(requested)) failedWake = null;
            boolean front = frontmost(a), valid = runnable(c), mic = hasMic(c);
            boolean supported = requested != null && front && valid && mic && WakeSettings.isSupported(c);
            ForegroundWakeOptions choice = ForegroundWakeOptions.allows(requested != null, front, valid, mic, supported)
                && !requested.equals(failedWake) ? requested : null;
            if (b != null && (b.owner != a || !front || (b.wake != null && !b.wake.equals(choice)))) {
                finishDevice(b);
                b = null;
            }
            if (b == null && choice != null) bindDevice(a, choice);
            return;
        }
        Intent i = new Intent(c, VoiceService.class);
        if (runnable(c)) c.startForegroundService(i);
        else c.stopService(i);
    }

    /** A visible tap works even without keyword assets or an opted-in idle recognizer. */
    static boolean tap(Activity owner) {
        if (DeviceProfile.isSpeakerMode(owner)) {
            if (!visible(owner) || !runnable(owner)) return false;
            control("wake");
            return true;
        }
        if (!frontmost(owner) || !runnable(owner) || !hasMic(owner)) return false;
        DeviceBinding b = device.current();
        if (b != null && b.owner == owner) {
            if (b.wake != null && b.touch.request()) control("wake");
            // Repeated taps during a pending binding do not create parallel recorders.
            return true;
        }
        return bindDevice(owner, null);
    }

    private static boolean bindDevice(Activity owner, ForegroundWakeOptions wake) {
        DeviceBinding b = new DeviceBinding(owner, wake);
        if (!device.acquire(b, frontmost(owner), config(owner).isFile(), permitted(owner),
                           prefs(owner).getBoolean("mute", false), hasMic(owner))) return false;
        try {
            // Main-thread binding from the visible Activity, not a background FGS start.
            b.bound = owner.bindService(new Intent(owner, VoiceService.class), b, Context.BIND_AUTO_CREATE);
            if (b.bound) return true;
            b.finished(new IllegalStateException("Audio service could not bind"));
        } catch (RuntimeException e) {
            b.finished(e);
        }
        return false;
    }

    /** Leave, lock or open another app. Invalidate even an unfinished model load/binder callback. */
    static void onUiHidden(Activity owner) {
        if (DeviceProfile.isSpeakerMode(owner)) return;
        DeviceBinding b = device.current();
        if (b != null && b.owner == owner) finishDevice(b);
    }
    private static void finishDevice(DeviceBinding b) {
        if (!b.close()) return;
        FaceBus.voiceFinished();
        FaceBus.local("standby");
    }

    /** Consume exactly one face tap if there is a live or pending turn to stop. */
    static boolean stopOnFaceTap(Activity owner) {
        try {
            if (Boolean.TRUE.equals(Class.forName("SessionControl").getMethod("stopFromScreenTap").invoke(null))) return true;
        } catch (ReflectiveOperationException e) { log("tap_end", e); }
        // The worker can finish a moment before the queued idle frame reaches the UI.
        if (FaceBus.activeVoice != 0) return true;
        if (!DeviceProfile.isSpeakerMode(owner)) {
            DeviceBinding b = device.current();
            if (b != null && b.owner == owner) {
                if (b.wake != null) return b.touch.takeUnsubmitted();
                finishDevice(b);
                sync(owner); // restore the opt-in idle listener after cancelling a pending tap binding
                return true;
            }
        }
        return false;
    }

    static void control(String cmd) {
        try { Class.forName("SessionControl").getMethod("request", String.class).invoke(null, cmd); }
        catch (ReflectiveOperationException e) { log("control", e); }
    }
    static void stopWorker() {
        try { Class.forName("SessionControl").getMethod("stop").invoke(null); }
        catch (ReflectiveOperationException e) { log("stop", e); }
    }
    private static Throwable cause(Throwable e) {
        return e instanceof InvocationTargetException && e.getCause() != null ? e.getCause() : e;
    }
    private static void log(String stage, Throwable e) {
        Log.i("XiaoheTurn", stage + "_failure=" + cause(e).getClass().getSimpleName());
    }
    private static void feedback(Activity owner, String message) {
        if (visible(owner)) Toast.makeText(owner, message, Toast.LENGTH_SHORT).show();
    }

    private final class VoiceBinder extends Binder {
        VoiceService service() { return VoiceService.this; }
    }

    /** Binding/FGS transitions run on main; only the audio lane enters WakeEndpoint. */
    private static final class DeviceBinding implements ServiceConnection {
        final Activity owner;
        final ForegroundWakeOptions wake; // null = explicit one-turn mode
        final ForegroundWakeTap touch = new ForegroundWakeTap();
        boolean bound;
        VoiceService service;
        DeviceBinding(Activity owner, ForegroundWakeOptions wake) { this.owner = owner; this.wake = wake; }
        @Override public void onServiceConnected(ComponentName n, IBinder binder) {
            if (!device.owns(this) || !frontmost(owner) || !runnable(owner)) {
                close(); return;
            }
            if (!(binder instanceof VoiceBinder)) {
                finished(new IllegalStateException("Missing voice binder")); return;
            }
            service = ((VoiceBinder)binder).service();
            try {
                service.promote(false, wake != null);
                service.startDeviceSession(this);
            } catch (RuntimeException e) {
                finished(e);
            }
        }
        @Override public void onServiceDisconnected(ComponentName n) { finished(new IllegalStateException("Audio service disconnected")); }
        @Override public void onBindingDied(ComponentName n) { onServiceDisconnected(n); }
        @Override public void onNullBinding(ComponentName n) { onServiceDisconnected(n); }

        // An explicit gesture while preparing may fall back only if it wasn't delivered to
        // the keyword loop. Never silently repeat a question after capture/network may start.
        void finished(Throwable error) {
            if (!device.owns(this)) return;
            boolean front = frontmost(owner);
            boolean unsubmittedTap = wake != null && touch.takeUnsubmitted();
            if (error != null) {
                log(wake == null ? "device_turn" : "device_keyword", error);
                if (wake != null && front) failedWake = wake;
            }
            close();
            if (!front) return;
            if (error == null) {
                // A permission grant may start the explicit turn before the first wake sync.
                // Resume opted-in idle listening after that turn, not after a failed engine.
                if (wake == null) sync(owner);
                return;
            }
            if (wake != null) {
                if (unsubmittedTap && tap(owner)) return;
                feedback(owner, "语音唤醒暂不可用，仍可轻触对话。可在设置中重新开启唤醒。");
            } else {
                Throwable reason = cause(error);
                if (reason instanceof SecurityException) FaceBus.local("permission");
                else if (reason instanceof IllegalStateException || reason instanceof UnsupportedOperationException)
                    FaceBus.publish("offline", "此设备的音频通道不可用，请检查麦克风后重试");
                else FaceBus.publish("offline", "本次语音未完成，请检查 Hermes 连接后重试");
            }
        }
        boolean close() {
            if (!device.release(this)) return false;
            touch.cancel();
            if (service != null) {
                stopWorker(); // closes active network IO; the lane releases the AudioRecord
                service.stopForeground(STOP_FOREGROUND_REMOVE);
                service = null;
            }
            if (bound) {
                bound = false;
                try { owner.unbindService(this); }
                catch (IllegalArgumentException ignored) { /* already gone with the Activity */ }
            }
            return true;
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        if (DeviceProfile.isSpeakerMode(this)) promote(true, true);
    }

    private void promote(boolean speaker, boolean wake) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "小赫 · 语音", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, FaceActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(wake ? "小赫桌面 · 本地唤醒" : "小赫桌面 · 语音对话")
                .setContentText(speaker ? "现在可以说「小赫小赫」" : "仅在小赫首页可用，离开即停止")
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open);
        if (!speaker && Build.VERSION.SDK_INT >= 31)
            n.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        if (!speaker && Build.VERSION.SDK_INT >= 30)
            startForeground(NOTIFICATION, n.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(NOTIFICATION, n.build());
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        // Device sessions are bound from the visible Activity. An intent/restart can never create one.
        if (!DeviceProfile.isSpeakerMode(this) || !runnable(this)) { stopSelf(id); return START_NOT_STICKY; }
        if (!queued) {
            queued = true; live = true;
            wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "xiaohe:localwake");
            wl.acquire();
            lane.execute(this::work);
        }
        return START_STICKY;
    }

    private void initializeAudio() throws ReflectiveOperationException {
        Class.forName("PcmPlayer").getMethod("initialize", Context.class).invoke(null, this);
        Class.forName("SessionControl").getMethod("start").invoke(null);
    }

    private void startDeviceSession(DeviceBinding ticket) {
        lane.execute(() -> {
            Throwable error = null;
            try {
                if (!device.owns(ticket) || !runnable(this)) return;
                String model = ticket.wake == null ? null
                    : WakeSettings.prepare(this, ticket.wake.phrase, ticket.wake.pinyin);
                if (!device.owns(ticket) || !runnable(this)) return;
                initializeAudio(); // clears the process-local command slot before handing it any queued tap
                if (!device.owns(ticket) || !runnable(this)) { stopWorker(); return; }
                String configuration = config(this).getAbsolutePath();
                Class<?> endpoint = Class.forName("WakeEndpoint");
                if (ticket.wake == null) {
                    endpoint.getMethod("runTap", String.class).invoke(null, configuration);
                } else {
                    if (ticket.touch.arm() && device.owns(ticket)) control("wake");
                    if (device.owns(ticket)) endpoint.getMethod("runKeyword", String.class, String.class)
                            .invoke(null, model, configuration);
                }
            } catch (Exception | LinkageError e) {
                error = e;
            } finally {
                Throwable outcome = error;
                FaceBus.ui.post(() -> ticket.finished(outcome));
            }
        });
    }

    /** Dedicated-speaker path: uses only the original rules, service lifetime, and capture loop. */
    void work() {
        while (live && runnable(this)) {
            try {
                File model = extractModel();
                if (!live || !runnable(this)) return;
                initializeAudio();
                if (!live || !runnable(this)) { stopWorker(); return; }
                FaceBus.local("standby");
                Class.forName("WakeEndpoint").getMethod("runForever", String.class, String.class)
                        .invoke(null, model.getAbsolutePath(), config(this).getAbsolutePath());
            } catch (Exception | LinkageError e) {
                if (live) { log("engine", e); FaceBus.local("error"); }
            }
            if (live) SystemClock.sleep(1400);
        }
    }
    private File extractModel() throws IOException {
        File model = new File(getFilesDir(), "model-01");
        if (!model.isDirectory() && !model.mkdirs()) throw new IOException("model directory");
        String[] entries = getAssets().list("model");
        if (entries == null || entries.length < 5) throw new IOException("wake assets");
        for (String name : entries) {
            File f = new File(model, name);
            if (f.isFile() && f.length() > 0 && (!"wake.txt".equals(name) || wakeRuleMatches(f))) continue;
            File tmp = new File(model, name + ".part");
            try (InputStream in = getAssets().open("model/" + name); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] b = new byte[32768]; int n;
                while ((n = in.read(b)) >= 0) out.write(b, 0, n);
                out.getFD().sync();
            }
            if (!tmp.renameTo(f)) throw new IOException("asset extraction");
        }
        return model;
    }
    boolean wakeRuleMatches(File installed) throws IOException {
        try (InputStream a = getAssets().open("model/wake.txt"); InputStream b = new FileInputStream(installed)) {
            int x; while ((x = a.read()) != -1) if (x != b.read()) return false;
            return b.read() == -1;
        }
    }
    @Override public IBinder onBind(Intent intent) { return DeviceProfile.isSpeakerMode(this) ? null : new VoiceBinder(); }
    @Override public void onDestroy() {
        if (DeviceProfile.isSpeakerMode(this)) {
            live = false; stopWorker();
            if (wl != null && wl.isHeld()) wl.release();
        } else {
            DeviceBinding b = device.current();
            if (b != null && b.service == this) b.close();
        }
        super.onDestroy();
    }
}

/** A snapshot of the explicit foreground wake policy, independent of Android APIs. */
final class ForegroundWakeOptions {
    final String phrase, pinyin;
    ForegroundWakeOptions(String phrase, String pinyin) {
        this.phrase = phrase == null ? "" : phrase.trim();
        this.pinyin = pinyin == null ? "" : pinyin.trim();
    }
    static boolean allows(boolean optedIn, boolean frontmost, boolean runnable, boolean microphone, boolean supported) {
        return optedIn && frontmost && runnable && microphone && supported;
    }
    @Override public boolean equals(Object other) {
        if (!(other instanceof ForegroundWakeOptions)) return false;
        ForegroundWakeOptions that = (ForegroundWakeOptions)other;
        return phrase.equals(that.phrase) && pinyin.equals(that.pinyin);
    }
    @Override public int hashCode() { return 31 * phrase.hashCode() + pinyin.hashCode(); }
}

/** Grant exactly one queued wake during model prep; do not repeat delivered taps after failures. */
final class ForegroundWakeTap {
    private boolean armed, queued, cancelled;
    synchronized boolean request() {
        if (cancelled) return false;
        if (armed) return true;
        queued = true;
        return false;
    }
    synchronized boolean arm() {
        if (cancelled || armed) return false;
        armed = true;
        boolean send = queued; queued = false;
        return send;
    }
    synchronized boolean takeUnsubmitted() {
        if (cancelled || armed) return false;
        boolean send = queued; queued = false;
        return send;
    }
    synchronized void cancel() { cancelled = true; queued = false; }
}
