package local.xiaohe.relay;
import android.content.*;
public final class Boot extends BroadcastReceiver {public void onReceive(Context c,Intent i){if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&VoiceService.runnable(c))VoiceService.sync(c);}}
