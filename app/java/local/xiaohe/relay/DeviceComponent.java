package local.xiaohe.relay;

import android.view.View;
import java.util.function.IntConsumer;

/** Registry of trusted, compiled renderers. Each contributes its own preference controls. */
enum DeviceComponent {
 CLOCK(DesktopPagePlan.CLOCK,PageRoute.CLOCK,"时间天气"){
  View mount(Dashboard d){return d.clock();}
  void settings(DesktopPagePlan.Page p,Editor e){
   e.choice("天气城市",Weather.CITIES,Weather.city(p.city),i->p.city=i);
  }
 },
 DEVICE(DesktopPagePlan.DEVICE,PageRoute.DEVICE,"设备状态"){
  View mount(Dashboard d){return d.device();}
  void settings(DesktopPagePlan.Page p,Editor e){
   final int[] seconds={2,4,8};
   e.choice("设备刷新",new String[]{"2 秒","4 秒","8 秒"},p.refresh==2?0:p.refresh==8?2:1,i->p.refresh=seconds[i]);
  }
 };
 interface Editor {void choice(String label,String[] options,int selected,IntConsumer update);}
 final int flag,route;
 final String label;
 DeviceComponent(int flag,int route,String label){this.flag=flag;this.route=route;this.label=label;}
 abstract View mount(Dashboard dashboard);
 abstract void settings(DesktopPagePlan.Page page,Editor editor);
}
