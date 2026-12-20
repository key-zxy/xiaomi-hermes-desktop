import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.AudioManager;
import local.xiaohe.relay.DeviceProfile;
import local.xiaohe.relay.VoicePhase;
import local.xiaohe.relay.WakePrompt;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.net.InetSocketAddress;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.UUID;
import org.json.JSONObject;

/** Finite manual endpoint over a token-authenticated private LAN connection. */
public final class AudioEndpoint {
    private static void closeSocket(Socket socket) {
        try { socket.close(); } catch (java.io.IOException ignored) {}
        finally {if(SessionControl.socket==socket)SessionControl.socket=null;}
    }
    static JSONObject config(String path) throws Exception {
        File file = new File(path);
        if (file.length() > 4096) throw new IllegalArgumentException("Config too large");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[1024]; int count;
            while ((count = in.read(b)) != -1) buffer.write(b, 0, count);
        }
        return new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
    }
    static void session(String configFile, final AudioRecord capture,final byte[] onset) throws Exception {
        session(config(configFile),CaptureInput.wrapStarted(capture),onset,false);
    }
    static void session(JSONObject cfg, final CaptureInput capture,final byte[] onset,boolean spokenWake) throws Exception {
        int seconds = cfg.getInt("seconds");
        String host = cfg.getString("host");
        if (!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) throw new IllegalArgumentException("IPv4 address required");
        InetAddress address = InetAddress.getByName(host);
        if ((seconds != 0 && (seconds < 10 || seconds > 120)) || !(address.isSiteLocalAddress() || address.isLoopbackAddress()))
            throw new IllegalArgumentException("Finite private-network session required");
        PcmPlayer.context();
        final long connectedAt=SystemClock.elapsedRealtime();
        final Socket socket = new Socket(); SessionControl.socket=socket;
        final DataInputStream in;
        final DataOutputStream out;
        try {
        if(!SessionControl.enabled){closeSocket(socket);return;}
        socket.setTcpNoDelay(true);
        socket.connect(new InetSocketAddress(cfg.getString("host"), cfg.getInt("port")), 5000);
        socket.setSoTimeout(15000);
        in = new DataInputStream(socket.getInputStream());
        out = new DataOutputStream(socket.getOutputStream());
        JSONObject hello = new JSONObject(); hello.put("version",2); hello.put("rate",16000);
        hello.put("channels",2); hello.put("captions",true); hello.put("token",cfg.getString("token"));
        String deviceId = cfg.optString("device_id", "").trim();
        if (deviceId.isEmpty()) {
            String androidId = android.provider.Settings.Secure.getString(
                    PcmPlayer.appContext.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
            deviceId = (androidId == null || androidId.trim().isEmpty())
                    ? "android-" + android.os.Build.MODEL : "android-" + androidId.trim();
        }
        hello.put("device_id", deviceId);
        hello.put("wake_id", UUID.randomUUID().toString());
        hello.put("wake_confidence", cfg.optDouble("wake_confidence", spokenWake ? 1.0 : 0.8));
        hello.put("profile", cfg.optString("profile", "android"));
        hello.put("capabilities", new org.json.JSONArray().put("voice").put("desktop"));
        Wire.send(out, 0, hello.toString().getBytes(StandardCharsets.UTF_8));
        if (in.readUnsignedByte() != 3) throw new IllegalStateException("Relay did not become ready");
        JSONObject ready = new JSONObject(new String(Wire.body(in), StandardCharsets.UTF_8));
        if ("OTHER_DEVICE_RESPONDED".equals(ready.optString("status"))) {
            UiBridge.update(ready);
            closeSocket(socket);
            return;
        }
        if (!"ready".equals(ready.optString("type"))
                || !"xiaohe-device-v2".equals(ready.optString("protocol")))
            throw new IllegalStateException("Relay protocol negotiation failed");
        android.util.Log.i("XiaoheTurn","relay_ready elapsed_ms="+(SystemClock.elapsedRealtime()-connectedAt));
        } catch(Exception e) {closeSocket(socket);throw e;}
        if(!SessionControl.enabled){closeSocket(socket);return;}
        socket.setSoTimeout(seconds==0?45000:(seconds + 20) * 1000);
        final AudioTrack playback;
        try {
            int playMin = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (playMin <= 0) throw new IllegalStateException("Playback format unavailable");
            playback = new AudioTrack(AudioManager.STREAM_MUSIC,24000,
                    AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(playMin,9600),AudioTrack.MODE_STREAM);
        } catch (RuntimeException unavailable) { closeSocket(socket);throw unavailable; }
        final AtomicBoolean running = new AtomicBoolean(true);
        final java.util.concurrent.atomic.AtomicReference<Class<?>> transportFailure=new java.util.concurrent.atomic.AtomicReference<>();
        final AtomicBoolean discard = new AtomicBoolean(false);
        final AtomicBoolean processing=new AtomicBoolean(false),audible=new AtomicBoolean(false),speaksWakeWord=new AtomicBoolean(false);
        final AtomicLong acousticTail=new AtomicLong();
        final boolean interruptEnabled=cfg.optBoolean("voice_interrupt",true);
        android.util.Log.i("XiaoheTurn","interrupt_mode="+(interruptEnabled?"wake_word":"off"));
        final AtomicLong framesWritten = new AtomicLong();
        final Object outputLock=new Object();
        // Read the rendered playback head even while the next network packet
        // is late. While paused/underrun, the head itself stops advancing.
        final class CaptionClock {
            long base, last=-1;
            boolean active, sealed;
            void begin(){base=framesWritten.get();last=-1;active=true;sealed=false;}
            void markEnd(){if(active){sealed=true;sample(true);}}
            void stop(){active=false;}
            void sample(boolean force){
                if(!active||discard.get())return;
                long queued=Math.max(0,framesWritten.get()-base);
                long rendered=Math.max(0,Math.min(queued,(playback.getPlaybackHeadPosition() & 0xffffffffL)-base));
                if(force||rendered>0&&(last<0||rendered-last>=840)){
                    last=rendered;local.xiaohe.relay.FaceBus.replyProgress(rendered,queued,sealed);
                }
            }
        }
        final CaptionClock captions=new CaptionClock();
        SessionControl.active=true;
        Thread receiver = new Thread(new Runnable() {
            public void run() {
                int replyUnderrunStart=-1;
                try {
                    while (running.get()) {
                        int kind = in.readUnsignedByte(); byte[] bytes = Wire.body(in);
                        if (kind == 2) {
                            if(discard.get())continue;
                            if(!audible.getAndSet(true)){
                                replyUnderrunStart=playback.getUnderrunCount();
                                synchronized(outputLock){if(!discard.get())captions.begin();}
                            }
                            SessionControl.speaking=true;
                            if (bytes.length % 2 != 0) throw new IllegalStateException("Misaligned output");
                            short[] pcm = new short[bytes.length / 2];
                            for (int i=0;i<pcm.length;i++) {
                                short value = (short)((bytes[2*i]&255) | ((bytes[2*i+1]&255)<<8));
                                pcm[i] = (short)(value * 0.5);
                            }
                            int offset = 0;
                            while (offset < pcm.length && running.get()) {
                                int n;
                                synchronized(outputLock) {
                                    if(discard.get())break;
                                    n=playback.write(pcm,offset,Math.min(480,pcm.length-offset),AudioTrack.WRITE_NON_BLOCKING);
                                    if(n<0)throw new IllegalStateException("Playback write failed");
                                    if(n>0){
                                        local.xiaohe.relay.FaceBus.level(pcm,offset,n,1,7f);
                                        offset+=n;framesWritten.addAndGet(n);
                                    }
                                }
                                // Keep the audio lock short; UI updates do not hold it.
                                if(n==0)SystemClock.sleep(5);
                            }
                        } else if (kind == 5) {
                            if(discard.get())continue;
                            int seq = new JSONObject(new String(bytes,StandardCharsets.UTF_8)).getInt("sequence");
                            synchronized(outputLock){captions.markEnd();}
                            long deadline = SystemClock.elapsedRealtime() + 3000;
                            while (running.get() && !discard.get() && (playback.getPlaybackHeadPosition() & 0xffffffffL) < framesWritten.get()
                                    && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(10);
                            if(discard.get())continue;
                            if ((playback.getPlaybackHeadPosition() & 0xffffffffL) < framesWritten.get())
                                throw new IllegalStateException("Playback did not drain");
                            if(replyUnderrunStart>=0){
                                android.util.Log.i("XiaoheTurn","reply_audio_drained underruns="+Math.max(0,playback.getUnderrunCount()-replyUnderrunStart));
                                replyUnderrunStart=-1;
                            }
                            synchronized(outputLock) {
                                if(discard.get())continue;
                                captions.sample(true);captions.stop();
                                local.xiaohe.relay.FaceBus.replyDrained();
                            }
                            if(audible.getAndSet(false))acousticTail.set(SystemClock.elapsedRealtime()+95);
                            Wire.send(out,6,("{\"sequence\":"+seq+"}").getBytes(StandardCharsets.UTF_8));
                            SessionControl.speaking=false;
                        } else if(kind==8) {
                            replyUnderrunStart=-1;
                            synchronized(outputLock){captions.stop();local.xiaohe.relay.FaceBus.resetCaption();playback.pause();playback.flush();framesWritten.set(0);playback.setVolume(1f);playback.play();processing.set(false);audible.set(false);discard.set(false);}SessionControl.speaking=false;
                        } else if (kind == 9) {
                            running.set(false);
                        } else if (kind == 4) {
                            UiBridge.state("error",false,false);
                            throw new IllegalStateException("Relay reported a session error");
                        } else if (kind == 3) {
                            JSONObject update=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
                            if("caption".equals(update.optString("type"))&&!discard.get()){
                                local.xiaohe.relay.FaceBus.transcription(update);
                            }else if("ui".equals(update.optString("type"))&&!discard.get()) {
                                String state=update.optString("state");
                                if("speaking".equals(state)){
                                    JSONObject cur=update.optJSONObject("current");
                                    KwsEngine keyword=SessionControl.engine;
                                    speaksWakeWord.set(cur!=null && keyword!=null && keyword.mentionsWake(cur.optString("assistant")));
                                }else if("listening".equals(state))speaksWakeWord.set(false);
                                processing.set(VoicePhase.processing(state)||"timeout".equals(state));SessionControl.speaking="speaking".equals(state);
                                UiBridge.update(update);
                            }
                        } else if (kind != 3) {
                            throw new IllegalStateException("Unknown relay frame");
                        }
                    }
                } catch (Exception e) {
                    if(running.get() && SessionControl.enabled) { transportFailure.set(e.getClass()); }
                    running.set(false);
                }
            }
        });
        receiver.setDaemon(true);
        Thread watchdog = new Thread(new Runnable() {
            public void run() {
                SystemClock.sleep((seconds + 20) * 1000L);
                running.set(false);
                try { socket.close(); } catch (Exception ignored) { }
            }
        }); watchdog.setDaemon(true); if(seconds>0)watchdog.start();
        WakePrompt.Cue cue=null;
        try {
            if (!capture.recording()
                    || playback.getState() != AudioTrack.STATE_INITIALIZED)
                throw new IllegalStateException("Audio initialization failed");
            playback.play(); receiver.start();
            long deadline = seconds==0?Long.MAX_VALUE:SystemClock.elapsedRealtime() + seconds * 1000L;
            short[] pcm = new short[640];
            double previousInput=0,previousOutput=0,alpha=Math.exp(-2*Math.PI*60/16000);
            final double keywordGain=DeviceProfile.speakerMicrodevice(PcmPlayer.appContext)?12:1.5;
            long lastInterrupt=-5000,lastMicDraw=-1000;boolean lastBusy=false;
            final local.xiaohe.relay.MicrophoneMeter micMeter=new local.xiaohe.relay.MicrophoneMeter();
            VoiceTurnPolicy.Prefix pendingAudio=new VoiceTurnPolicy.Prefix(1200);
            boolean cuePending=(spokenWake||!local.xiaohe.relay.DeviceProfile.isSpeakerMode(PcmPlayer.appContext))
                    &&WakePrompt.mayPlayAtWake(PcmPlayer.appContext);
            VoiceTurnPolicy.WakeWindow lead=cuePending?new VoiceTurnPolicy.WakeWindow(8):null;
            long leadUntil=SystemClock.elapsedRealtime()+LocalBarge.LEAD_MS;
            boolean firstInput=false;
            if(onset!=null&&onset.length>0){
                Wire.sendInput(out,onset);firstInput=true;
                android.util.Log.i("XiaoheTurn","first_input elapsed_ms="+(SystemClock.elapsedRealtime()-connectedAt));
            }
            while (running.get() && SessionControl.enabled && SystemClock.elapsedRealtime() < deadline) {
                long now=SystemClock.elapsedRealtime();String command=SessionControl.poll();
                if(discard.get()&&"interrupt".equals(command))command=null;
                if(command!=null) {
                    boolean wasAudible=audible.getAndSet(false);
                    synchronized(outputLock) {
                        discard.set(true);captions.stop();local.xiaohe.relay.FaceBus.resetCaption();playback.pause();playback.flush();framesWritten.set(0);playback.setVolume(1f);playback.play();
                    }
                    if(wasAudible)acousticTail.set(now+140);
                    SessionControl.speaking=false;processing.set(false);
                    if(cue!=null){cue.close();cue=null;cuePending=false;acousticTail.set(now+140);}
                    Wire.send(out,7,("{\"command\":\""+command+"\"}").getBytes(StandardCharsets.UTF_8));
                    if("end".equals(command)){running.set(false);break;}
                    lastInterrupt=now;
                }
                synchronized(outputLock){captions.sample(false);}
                int count = capture.readStereo(pcm);
                if (count < 0) throw new IllegalStateException("Capture read failed: " + count);
                if (count == 0) {SystemClock.sleep(5);continue;}
                if (count % 2 != 0) throw new IllegalStateException("Incomplete stereo frame");
                if(now<acousticTail.get())continue;
                if(cuePending){
                    lead.offer(pcm,count);
                    boolean early=lead.voiced>=16*45;
                    if(!early && now<leadUntil && lead.samples<16*LocalBarge.LEAD_MS)continue;
                    cuePending=false;
                    if(early){
                        // This prefix was captured before the local player started, so it is echo-free.
                        Wire.sendInput(out,lead.audio.take());
                        if(!firstInput){
                            firstInput=true;
                            android.util.Log.i("XiaoheTurn","first_input elapsed_ms="+(SystemClock.elapsedRealtime()-connectedAt));
                        }
                    }else{
                        lead.audio.clear();
                        cue=WakePrompt.atWake(PcmPlayer.appContext);
                        if(cue!=null)android.util.Log.i("XiaoheTurn","cue_scheduled");
                    }
                    if(early||cue!=null)continue;
                }
                if(cue!=null){
                    // A short acknowledgement must play through once it starts.
                    // Keep sampling, but never treat its own echo as speech:
                    // neither pause MediaPlayer nor upload the overlapped PCM.
                    if(!cue.audioQuiet())continue;
                    android.util.Log.i("XiaoheTurn","cue_complete");
                    cue=null;
                }
                if(discard.get()){
                    // Don't splice an old prefix onto a fresh command if an interrupt confirmation gets lost.
                    if(now-lastInterrupt>1250)throw new java.io.IOException("Interrupt acknowledgement timed out");
                    pendingAudio.add(pcm,count);continue;
                }
                byte[] saved=pendingAudio.out.size()==0?null:pendingAudio.take();if(saved!=null)Wire.sendInput(out,saved);
                boolean busy=SessionControl.speaking||processing.get(), sound=audible.get();
                if(busy!=lastBusy){
                    lastBusy=busy;
                    if(interruptEnabled && SessionControl.engine!=null)SessionControl.engine.reset();
                }
                if(busy&&interruptEnabled && now-lastInterrupt>=750 && SessionControl.engine!=null) {
                    float[] mono=new float[count/2];
                    for(int i=0;i<mono.length;i++) {
                        double sample=pcm[2*i],filtered=alpha*(previousOutput+sample-previousInput);
                        previousInput=sample;previousOutput=filtered;
                        mono[i]=(float)(Math.max(-32768,Math.min(32767,filtered*keywordGain))/32768.0);
                    }
                    if(SessionControl.engine.feed(mono) && !(sound && speaksWakeWord.get())){
                        android.util.Log.i("XiaoheTurn","interrupt=wake_word");
                        SessionControl.engine.reset();
                        SessionControl.request("interrupt");
                    }
                }
                // Only a confirmed wake word or explicit command may interrupt a reply.
                // Capture is continuous, but overlapping speaker PCM stays local to KWS.
                if(busy||sound)continue;
                if(now-lastMicDraw>=28){
                    lastMicDraw=now;
                    local.xiaohe.relay.FaceBus.microphoneLevel(micMeter.level(pcm,count));
                }
                byte[] bytes = new byte[count*2];
                for (int i=0;i<count;i++) { bytes[2*i]=(byte)pcm[i]; bytes[2*i+1]=(byte)(pcm[i]>>>8); }
                Wire.sendInput(out,bytes);
                if(!firstInput){
                    firstInput=true;
                    android.util.Log.i("XiaoheTurn","first_input elapsed_ms="+(SystemClock.elapsedRealtime()-connectedAt));
                }
            }
            if(running.get()) Wire.send(out,9,new byte[0]);
        } finally {
            if(cue!=null)cue.close();
            running.set(false); closeSocket(socket);
            SessionControl.clear();
            synchronized(outputLock){captions.stop();try { playback.stop(); } finally { playback.release(); }}
            receiver.join(1000);
        }
        Class<?> transportType=transportFailure.get();
        if(transportType!=null){
            android.util.Log.i("XiaoheTurn","receive_failure="+transportType.getSimpleName());
            throw new java.io.IOException("Relay disconnected");
        }
    }
}
