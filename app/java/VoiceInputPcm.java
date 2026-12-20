/**
 * Convert local interleaved PCM16 into the relay's fixed 16 kHz stereo stream.
 * The two native HardwareProfile channels stay separate and bit-exact at 16 kHz (the server
 * chooses the speech channel). Mono on devices is mirrored; it is never treated
 * as alternating left and right samples. State survives short/non-blocking reads.
 */
final class VoiceInputPcm {
    static final int RATE = 16000;
    static final int BLOCK_FRAMES = 320;
    private final int hz, channels;
    private int phase;
    private long leftArea, rightArea;
    private boolean haveLeft;
    private short pendingLeft;

    VoiceInputPcm(int hz, int channels) {
        if ((channels != 1 && channels != 2) || hz < RATE || hz > 192000)
            throw new IllegalArgumentException("Unsupported microphone format");
        this.hz = hz; this.channels = channels;
    }

    /** A read no larger than this always fits the given stereo destination. */
    int maxInputShorts(int stereoCapacity) {
        return (int) (((long)(stereoCapacity / 2) * hz) / RATE) * channels;
    }

    void reset() {
        phase = 0; leftArea = rightArea = 0; haveLeft = false;
    }

    int convert(short[] input, int count, short[] out) {
        if (count < 0 || count > input.length || count > maxInputShorts(out.length))
            throw new IllegalArgumentException("PCM buffer bounds");
        int read=0, written=0;
        // Fast path for the speaker; no per-sample or floating-point work.
        if (hz == RATE && channels == 2 && !haveLeft) {
            int complete = count & ~1;
            System.arraycopy(input, 0, out, 0, complete);
            if (complete != count) { pendingLeft=input[complete]; haveLeft=true; }
            return complete;
        }
        while (read < count) {
            short l, r;
            if (channels == 1) { l=input[read++]; r=l; }
            else {
                if (haveLeft) { l=pendingLeft; haveLeft=false; }
                else l=input[read++];
                if (read == count) { pendingLeft=l; haveLeft=true; break; }
                r=input[read++];
            }
            if (hz == RATE) { out[written++]=l; out[written++]=r; continue; }
            // Time-weighted averaging across each output sample interval suppresses
            // aliasing and avoids drift, including fractional rates such as 44.1 kHz.
            int remain=RATE;
            while (remain>0) {
                int weight=Math.min(remain, hz-phase);
                leftArea+=(long)l*weight; rightArea+=(long)r*weight;
                remain-=weight; phase+=weight;
                if (phase==hz) {
                    out[written++]=round(leftArea,hz); out[written++]=round(rightArea,hz);
                    phase=0; leftArea=rightArea=0;
                }
            }
        }
        return written;
    }
    private static short round(long area,int scale) {
        return (short)(area>=0 ? (area+scale/2)/scale : -((-area+scale/2)/scale));
    }
}
