package local.xiaohe.relay;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Only the dedicated LX04 package/OS boots its explicitly configured listening service. */
public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || !PhoneVoiceGate.speakerBoot(DeviceProfile.isLx04(context), Build.VERSION.SDK_INT)) return;
        RemoteControl.sync(context);
        if (VoiceService.runnable(context)) VoiceService.sync(context);
    }
}