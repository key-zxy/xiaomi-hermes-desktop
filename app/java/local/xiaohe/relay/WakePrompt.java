package local.xiaohe.relay;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.system.Os;
import java.io.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** The device owns its optional wake cue. No network playback, storage permission or TTS dependency. */
public final class WakePrompt {
 static final long MAX_MS=1200;
 static final int MAX_BYTES=512*1024;
 static final String SETTINGS_HINT="MP3，最长 1.2 秒。看到拾音条再说；需先静音才能试听。";
 private static final long PREPARE_MS=650, CLOSE_GRACE_MS=140;

 private static volatile Playback current;
 private WakePrompt(){}
 private static synchronized Playback begin(Context c,Runnable done){
  if(current!=null&&!current.isDone())return null;
  Playback next=new Playback(c.getApplicationContext(),done);
  current=next;return next;
 }
 private static boolean quiet(){
  Playback clip=current;
  return clip==null||WakeCaptureGate.quiet(clip.isDone(),clip.started,clip.finishedAt,SystemClock.elapsedRealtime());
 }
 /** Before creating or restarting AudioRecord, wait for any preview or real cue to become quiet. */
 public static boolean safeToCapture(BooleanSupplier keepGoing){
  return WakeCaptureGate.awaitQuiet(keepGoing,WakePrompt::quiet,SystemClock::elapsedRealtime,()->SystemClock.sleep(10));
 }

 static File file(Context context){return new File(context.getFilesDir(),"wake-response.mp3");}
 public static boolean configured(Context c){File f=file(c);return f.isFile()&&f.length()>0&&f.length()<=MAX_BYTES;}
 static void clear(Context c) throws IOException {
  File f=file(c);if(f.exists()&&!f.delete())throw new IOException("Cannot remove wake response");
 }
 static void importFile(Context c,Uri uri,CancellationSignal cancel) throws Exception {
  if(uri==null||!"content".equals(uri.getScheme()))throw new IOException("File picker did not return a content URI");
  File tmp=File.createTempFile("wake-response-",".pending",c.getFilesDir());
  try{
   try(AssetFileDescriptor afd=c.getContentResolver().openAssetFileDescriptor(uri,"r",cancel)){
    if(afd==null||afd.getLength()>MAX_BYTES)throw new IOException("MP3 too large or unavailable");
    try(InputStream in=afd.createInputStream();FileOutputStream out=new FileOutputStream(tmp)){
     byte[] buf=new byte[8192];int total=0;
     for(int n;(n=in.read(buf))!=-1;){
      cancel.throwIfCanceled();if(n==0)throw new IOException("Empty read");
      total+=n;if(total>MAX_BYTES)throw new IOException("MP3 too large");out.write(buf,0,n);
     }
     if(total==0)throw new IOException("Empty MP3");out.getFD().sync();
    }
   }
   validate(tmp);
   cancel.throwIfCanceled();
   // Both files are in the same app-private directory. Failed import leaves the current clip alone.
   Os.rename(tmp.getAbsolutePath(),file(c).getAbsolutePath());
  }finally{tmp.delete();}
 }
 private static void validate(File f)throws IOException{
  MediaExtractor media=new MediaExtractor();
  try(FileInputStream input=new FileInputStream(f)){
   media.setDataSource(input.getFD());
   if(media.getTrackCount()!=1)throw new IOException("Expected a single MP3 audio track");
   MediaFormat format=media.getTrackFormat(0);
   if(!"audio/mpeg".equals(format.getString(MediaFormat.KEY_MIME))||!format.containsKey(MediaFormat.KEY_DURATION))
    throw new IOException("Expected MP3 audio and known duration");
   long micros=format.getLong(MediaFormat.KEY_DURATION);
   if(micros<40000||micros>MAX_MS*1000)throw new IOException("MP3 duration must be at most 1.2 seconds");
  }finally{media.release();}
 }

 private static class PlaybackLane {
  static final Handler HANDLER=makeHandler();
  static Handler makeHandler(){HandlerThread thread=new HandlerThread("xiaohe-wake-response");thread.start();return new Handler(thread.getLooper());}
 }
 static final class Playback {
  final CountDownLatch done=new CountDownLatch(1);
  final long preparationDeadline=SystemClock.elapsedRealtime()+PREPARE_MS;
  volatile boolean cancelled,started;
  volatile long finishedAt;
  private MediaPlayer player;
  private boolean released;
  final Runnable deadline=this::finish;
  final Runnable uiDone;
  Playback(Context c,Runnable doneOnUi){
   uiDone=doneOnUi;
   PlaybackLane.HANDLER.post(()->prepare(file(c)));
   PlaybackLane.HANDLER.postDelayed(deadline,PREPARE_MS);
  }
  boolean isDone(){return done.getCount()==0;}
  void cancel(){cancelled=true;PlaybackLane.HANDLER.post(deadline);}
  private void prepare(File f){
   if(cancelled||released||SystemClock.elapsedRealtime()>=preparationDeadline){finish();return;}
   try(FileInputStream in=new FileInputStream(f)){
    player=new MediaPlayer();
    player.setAudioAttributes(new AudioAttributes.Builder()
       .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
    player.setOnErrorListener((p,what,extra)->{finish();return true;});
    player.setOnCompletionListener(p->finish());
    player.setOnPreparedListener(p->{
     if(cancelled||released||p!=player||SystemClock.elapsedRealtime()>=preparationDeadline){finish();return;}
     try{
      int ms=p.getDuration();if(ms<40||ms>MAX_MS){finish();return;}
      PlaybackLane.HANDLER.removeCallbacks(deadline);
      // Mark conservatively before the platform call; any emitted audio gets a tail guard.
      p.setVolume(.78f,.78f);started=true;p.start();
      PlaybackLane.HANDLER.postDelayed(deadline,ms+CLOSE_GRACE_MS);
     }catch(RuntimeException error){finish();}
    });
    player.setDataSource(in.getFD());player.prepareAsync();
   }catch(IOException|RuntimeException error){finish();}
  }
  private void finish(){
   if(released)return;
   released=true;PlaybackLane.HANDLER.removeCallbacks(deadline);
   try{if(player!=null)player.release();}catch(RuntimeException ignored){}
   finally{player=null;finishedAt=SystemClock.elapsedRealtime();done.countDown();if(uiDone!=null)new Handler(android.os.Looper.getMainLooper()).post(uiDone);}
  }
 }
 static Playback audition(Context c,Runnable done){return begin(c,done);}

 /** Called with the capture device stopped. No wake sound samples may enter the relay buffer. */
 public static void playBeforeCapture(Context c,BooleanSupplier keepGoing){
  if(!configured(c)||!keepGoing.getAsBoolean())return;
  Playback clip=begin(c,null);if(clip==null)return;
  long end=SystemClock.elapsedRealtime()+PREPARE_MS+MAX_MS+2*CLOSE_GRACE_MS;
  try{
   while(keepGoing.getAsBoolean()&&SystemClock.elapsedRealtime()<end){
    if(clip.done.await(25,TimeUnit.MILLISECONDS))break;
   }
  }catch(InterruptedException interruption){Thread.currentThread().interrupt();}
  finally{if(!clip.isDone())clip.cancel();}
 }
}
