package local.xiaohe.relay;

import android.content.Context;
import android.os.Handler;
import android.view.View;
import android.widget.LinearLayout;
import java.util.EnumMap;
import java.util.Map;

/** Mount independent renderer instances: either component may appear on multiple pages. */
final class DevicePageHost {
 final LinearLayout view;
 private final EnumMap<DeviceComponent,Dashboard> renderers=new EnumMap<>(DeviceComponent.class);
 DevicePageHost(Context context,Handler ui,DesktopPagePlan.Page page){
  view=new LinearLayout(context);
  boolean side=context.getResources().getConfiguration().screenWidthDp>=680;
  view.setOrientation(side?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  view.setBaselineAligned(false);
  for(DeviceComponent kind:DeviceComponent.values())if((page.parts&kind.flag)!=0){
   Dashboard d=new Dashboard(context,ui,ignored->{},()->page.city,()->page.refresh);
   renderers.put(kind,d);
   View child=kind.mount(d);
   view.addView(child,new LinearLayout.LayoutParams(side?0:-1,side?-1:0,1));
  }
 }
 void visible(boolean visible){for(Map.Entry<DeviceComponent,Dashboard> e:renderers.entrySet())e.getValue().show(visible?e.getKey().route:PageRoute.NONE);}
 void destroy(){for(Dashboard d:renderers.values())d.destroy();renderers.clear();}
}
