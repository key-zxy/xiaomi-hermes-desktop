/** Local-only microphone envelope gate. No microphone samples are sent while the speaker is audible. */
final class LocalBarge {
 static final int NONE=0, DUCK=1, RESTORE=2, CONFIRM=3;
 static final int TAIL_MS=140, LEAD_MS=75;
 private static final int CONFIRM_MS=55, CANDIDATE_MS=60, PROBE_MS=265, ACK_MS=170;
 private final VoiceTurnPolicy.Prefix clean=new VoiceTurnPolicy.Prefix(300);
 private long requested=-1, cooldown=-1;
 private int candidate, voiced, quietFrames; private double floor=12,initialEnergy,echoEstimate,candidatePeak;
 boolean probing(){return requested>=0;}
 void reset(){requested=cooldown=-1;candidate=voiced=quietFrames=0;floor=12;initialEnergy=echoEstimate=candidatePeak=0;clean.clear();}
 void ambient(short[] pcm,int count){
  double v=VoiceTurnPolicy.level(pcm,count);
  if(v<floor*1.5+5)floor+=.045*(Math.max(5,v)-floor);
 }
 int feed(long now,short[] pcm,int count,long mutedSince){
  double v=VoiceTurnPolicy.level(pcm,count);int samples=count/2;
  if(requested>=0){
   if(mutedSince<0)return now-requested>=ACK_MS?restore(now):NONE;
   long quietFor=now-mutedSince;
   if(quietFor<TAIL_MS)return NONE;
   double threshold=Math.max(23,Math.min(70,1.65*floor+7));
   if(v>=threshold){
    if(voiced==0)initialEnergy=v;
    clean.add(pcm,count);voiced+=samples;quietFrames=0;
    // A falling reverberation tail is not enough, even if it remains above the room floor.
    if(voiced>=16*CONFIRM_MS && v>=initialEnergy*.66){requested=-1;return CONFIRM;}
   }else if(voiced>0){
    clean.add(pcm,count);quietFrames+=samples;
    if(quietFrames>=16*25){voiced=quietFrames=0;clean.clear();}
   }
   return quietFor>=PROBE_MS?restore(now):NONE;
  }
  if(now<cooldown)return NONE;
  // A chance to probe—not a command. Speaker output alone may ask to duck, but cannot confirm.
  echoEstimate+=.03*(v-echoEstimate);
  double onset=Math.max(Math.max(27,Math.min(95,2.05*floor+10)),echoEstimate*1.20+7);
  if(v>=onset){candidate+=samples;candidatePeak=Math.max(candidatePeak,v);}
  else {candidate=Math.max(0,candidate-2*samples);if(candidate==0)candidatePeak=0;ambient(pcm,count);}
  if(candidate<16*CANDIDATE_MS)return NONE;
  requested=now;candidate=voiced=quietFrames=0;clean.clear();return DUCK;
 }
 private int restore(long now){
  requested=-1;cooldown=now+600;echoEstimate=Math.max(echoEstimate,candidatePeak*.90);candidatePeak=0;candidate=voiced=quietFrames=0;clean.clear();return RESTORE;
 }
 byte[] confirmed(){return clean.take();}
}
