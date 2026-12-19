package local.xiaohe.relay;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Keeps real dashboards independent of the voice view and its draw loop. */
final class Dashboard {
 static final int BG=0xff111115, CARD=0xff1b1a20, TEXT=0xfff3e6d9, SUB=0xffc7b6a7, AMBER=0xffffcd91, DIM=0xff413733;
 private final Context context;
 private final Handler ui;
 private final ExecutorService jobs=Executors.newSingleThreadExecutor();
 private final ExecutorService weatherJobs=Executors.newSingleThreadExecutor();
 private final DeviceMetrics.Reader monitor=new DeviceMetrics.Reader();
 private View deviceView, clockView;
 private final TextView[] values=new TextView[4], details=new TextView[4];
 private final FrameLayout[] tracks=new FrameLayout[3];private final View[] fills=new View[3];
 private TextView time,date,weatherMain,weatherDetail;
 private int page=PageRoute.NONE, attemptCity;
 private long lastAttempt;
 private Weather cached;
 private boolean fetching,destroyed,sampling;
 Dashboard(Context c,Handler ui){context=c;this.ui=ui;}
 private int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color,float radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;}
 private TextView text(String value,float size,int color){TextView t=new TextView(context);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);return t;}
 private TextView medium(String value,float size,int color){TextView t=text(value,size,color);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private void gap(LinearLayout l,int size){l.addView(new View(context),new LinearLayout.LayoutParams(1,dp(size)));}
 private FrameLayout wrap(View content){
  FrameLayout page=new FrameLayout(context);page.setBackgroundColor(BG);
  page.setPadding(dp(24),dp(12),dp(24),dp(12));
  page.addView(content,new FrameLayout.LayoutParams(-1,-1));
  return page;
 }
 View device(){
  if(deviceView!=null)return deviceView;
  LinearLayout layout=column();deviceView=wrap(layout);
  LinearLayout head=new LinearLayout(context);head.setGravity(Gravity.CENTER_VERTICAL);
  head.addView(medium("设备",26,TEXT),new LinearLayout.LayoutParams(0,dp(39),1));
  TextView model=text("小米 LX04",13,SUB);head.addView(model);layout.addView(head,new LinearLayout.LayoutParams(-1,dp(42)));
  gap(layout,5);
  for(int row=0;row<2;row++){
   LinearLayout line=new LinearLayout(context);layout.addView(line,new LinearLayout.LayoutParams(-1,0,1));
   if(row==1)line.setPadding(0,dp(8),0,0);
   for(int col=0;col<2;col++){
    int n=row*2+col;LinearLayout cell=column();cell.setGravity(Gravity.CENTER_VERTICAL);cell.setPadding(dp(14),dp(7),dp(12),dp(8));cell.setBackground(shape(CARD,15));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(col==1)lp.leftMargin=dp(8);line.addView(cell,lp);
    cell.addView(medium(new String[]{"CPU","内存","储存","温度"}[n],13,AMBER));gap(cell,6);
    values[n]=medium("—",27,TEXT);cell.addView(values[n]);gap(cell,5);
    details[n]=text("等待读取",11,SUB);details[n].setSingleLine(true);details[n].setEllipsize(android.text.TextUtils.TruncateAt.END);cell.addView(details[n]);
    if(n<3){gap(cell,6);FrameLayout track=new FrameLayout(context);track.setBackground(shape(DIM,2));cell.addView(track,new LinearLayout.LayoutParams(-1,dp(3)));
     View fill=new View(context);fill.setBackground(shape(AMBER,2));track.addView(fill,new FrameLayout.LayoutParams(0,-1));tracks[n]=track;fills[n]=fill;}
   }
  }
  TextView footer=text("左滑  ›  时钟与天气",11,SUB);footer.setGravity(Gravity.CENTER);layout.addView(footer,new LinearLayout.LayoutParams(-1,dp(23)));
  return deviceView;
 }
 View clock(){
  if(clockView!=null)return clockView;
  LinearLayout layout=column();clockView=wrap(layout);
  LinearLayout center=column();center.setGravity(Gravity.CENTER);layout.addView(center,new LinearLayout.LayoutParams(-1,0,1));
  time=medium("--:--",85,TEXT);time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));time.setFontFeatureSettings("tnum");center.addView(time);
  gap(center,8);date=text("",15,SUB);center.addView(date);
  LinearLayout weatherCard=column();weatherCard.setGravity(Gravity.CENTER);weatherCard.setPadding(dp(16),dp(10),dp(16),dp(10));weatherCard.setBackground(shape(CARD,15));layout.addView(weatherCard,new LinearLayout.LayoutParams(-1,dp(67)));
  weatherMain=medium("",17,AMBER);weatherCard.addView(weatherMain);gap(weatherCard,5);
  weatherDetail=text("",11,SUB);weatherDetail.setGravity(Gravity.CENTER);weatherCard.addView(weatherDetail);
  TextView footer=text("‹  设备        小赫  ›",11,SUB);footer.setGravity(Gravity.CENTER);layout.addView(footer,new LinearLayout.LayoutParams(-1,dp(23)));
  return clockView;
 }
 void show(int page){
  if(destroyed)return;
  this.page=page;ui.removeCallbacks(tick);
  if(page==PageRoute.CLOCK||page==PageRoute.DEVICE)tick.run();
 }
 void destroy(){destroyed=true;page=PageRoute.NONE;ui.removeCallbacks(tick);jobs.shutdownNow();weatherJobs.shutdownNow();}
 void changedWeather(){cached=null;attemptCity=0;lastAttempt=0;if(page==PageRoute.CLOCK)clockTick();}
 private final Runnable tick=new Runnable(){public void run(){
  if(destroyed)return;
  if(page==PageRoute.DEVICE){deviceTick();ui.postDelayed(this,3500);}
  if(page==PageRoute.CLOCK){clockTick();ui.postDelayed(this,Math.max(300,60_000L-System.currentTimeMillis()%60_000L));}
 }};
 private void deviceTick(){
  if(sampling)return;sampling=true;jobs.execute(()->{
   DeviceMetrics m=monitor.sample(context);ui.post(()->{
    sampling=false;if(destroyed||page!=PageRoute.DEVICE)return;
    String[] v={m.cpu,m.memory,m.storage,m.temperature},d={m.cpuDetail,m.memoryDetail,m.storageDetail,m.temperatureDetail};
    for(int i=0;i<4;i++){values[i].setText(v[i]);details[i].setText(d[i]);}
    int[] percentages={m.cpuPercent,m.memoryPercent,m.storagePercent};
    for(int i=0;i<3;i++){final int n=i;FrameLayout t=tracks[i];t.post(()->{
     if(destroyed)return;View f=fills[n];android.view.ViewGroup.LayoutParams p=f.getLayoutParams();
     p.width=Math.max(0,Math.round(t.getWidth()*percentages[n]/100f));f.setLayoutParams(p);
    });}
   });
  });
 }
 private void clockTick(){
  long now=System.currentTimeMillis();Date d=new Date(now);
  String timePattern=android.text.format.DateFormat.is24HourFormat(context)?"HH:mm":"a h:mm";
  time.setText(new SimpleDateFormat(timePattern,Locale.SIMPLIFIED_CHINESE).format(d));
  date.setText(new SimpleDateFormat("M月d日  EEEE",Locale.SIMPLIFIED_CHINESE).format(d));
  int city=Weather.city(VoiceService.prefs(context).getInt(Weather.CITY,0));
  if(city==0){
   weatherMain.setText("天气未开启");weatherDetail.setText("在「设置」里选择城市，无需开启定位");return;
  }
  if(cached==null||cached.city!=city)cached=Weather.load(context,city);
  boolean canShow=cached!=null&&cached.usable(now);
  if(canShow){
   weatherMain.setText(Weather.CITIES[city]+"   "+cached.temp+"°   "+Weather.condition(cached.code));
   String updated=new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(cached.at));
   weatherDetail.setText((cached.fresh(now)?"更新于 ":"缓存 · ")+updated+"   ·   Open-Meteo");
  }else{
   weatherMain.setText(Weather.CITIES[city]+"   ·   天气暂不可用");
   weatherDetail.setText(fetching?"正在更新 · Open-Meteo":"稍后自动重试 · Open-Meteo");
  }
  long elapsed=android.os.SystemClock.elapsedRealtime();
  if(!fetching&&(!canShow||!cached.fresh(now))&&(attemptCity!=city||elapsed-lastAttempt>=Weather.RETRY_MS)){
   fetching=true;attemptCity=city;lastAttempt=elapsed;
   if(!canShow)weatherDetail.setText("正在更新 · Open-Meteo");
   weatherJobs.execute(()->{
    Weather result=null;try{result=Weather.fetch(city);result.save(context);}catch(Exception ignored){}
    Weather finished=result;ui.post(()->{
     fetching=false;if(destroyed||page!=PageRoute.CLOCK)return;
     if(finished!=null&&city==Weather.city(VoiceService.prefs(context).getInt(Weather.CITY,0)))cached=finished;
     clockTick();
    });
   });
  }
 }
}
