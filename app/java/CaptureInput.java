import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

/** Actual recording open/start is the capability test, not just a minBuffer query. */
final class CaptureInput implements AutoCloseable {
    static final int[] RATES = {16000,48000,44100};
    final AudioRecord record;
    private final VoiceInputPcm wire;
    private final short[] raw;
    private CaptureInput(AudioRecord record,int hz,int channels) {
        this.record=record;
        wire=new VoiceInputPcm(hz,channels);
        raw=new short[wire.maxInputShorts(2*VoiceInputPcm.BLOCK_FRAMES)];
    }
    static CaptureInput wrapStarted(AudioRecord record) {
        return new CaptureInput(record,record.getSampleRate(),record.getChannelCount());
    }
    static CaptureInput open(boolean speaker) {
        int[] channels=speaker?new int[]{2,1}:new int[]{1,2};
        RuntimeException last=null;
        for(int rate:RATES) for(int ch:channels) {
            int cfg=ch==2?AudioFormat.CHANNEL_IN_STEREO:AudioFormat.CHANNEL_IN_MONO;
            int min=AudioRecord.getMinBufferSize(rate,cfg,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)continue;
            AudioRecord candidate=null;
            try {
                // 1.2 s is the profile-provided driver buffer, scaled for the actual hardware
                // format. Never upload pre-wake samples from it.
                candidate=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,cfg,
                        AudioFormat.ENCODING_PCM_16BIT,Math.max(min,rate*ch*12/5));
                if(candidate.getState()!=AudioRecord.STATE_INITIALIZED)continue;
                candidate.startRecording();
                if(candidate.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)continue;
                CaptureInput in=wrapStarted(candidate);
                Log.i("XiaoheTurn","capture_format="+candidate.getSampleRate()+"Hz/"+candidate.getChannelCount()+"ch");
                candidate=null; // ownership passed to in
                return in;
            } catch(SecurityException denied) {
                throw denied; // respect microphone permission/restrictions; never route around them
            } catch(RuntimeException unsupported) {
                last=unsupported;
            } finally {
                if(candidate!=null)release(candidate);
            }
        }
        throw new IllegalStateException("No supported microphone input (16/44.1/48 kHz PCM16)",last);
    }
    boolean recording() {
        return record.getState()==AudioRecord.STATE_INITIALIZED &&
                record.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING;
    }
    int readStereo(short[] out) {
        int max=Math.min(raw.length,wire.maxInputShorts(out.length));
        int n=record.read(raw,0,max,AudioRecord.READ_NON_BLOCKING);
        if(n<=0)return n;
        return wire.convert(raw,n,out);
    }
    /** Drain raw pre-wake data, including any incomplete resampler/driver frame. */
    int discardQueuedBlock() {
        wire.reset();
        return record.read(raw,0,raw.length,AudioRecord.READ_NON_BLOCKING);
    }
    public void close() { release(record); }
    private static void release(AudioRecord rec) {
        try { if(rec.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING) rec.stop(); }
        catch(RuntimeException ignored) { }
        finally { try {rec.release();} catch(RuntimeException ignored) { } }
    }
}
