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
import java.util.function.IntConsumer;

/** Native, low-motion panels for the 800×480 LX04. The voice screen remains independent. */
final class Dashboard {
 static final int BG=0xff111115, CARD=0xff1b1a20, TEXT=0xfff3e6d9, SUB=0xffbaaca0, AMBER=0xffffcd91, DIM=0xff3b3330, BORDER=0xff302a2c;
 private final Context context;
 private final Handler ui;
 private final IntConsumer navigate;
 private final ExecutorService jobs=Executors.newSingleThreadExecutor();
 private final ExecutorService weatherJobs=Executors.newSingleThreadExecutor();
 private final DeviceMetrics.Reader monitor=new DeviceMetrics.Reader();
 private View deviceView,clockView;
 private final TextView[] values=new TextView[4],details=new TextView[4];
 private final FrameLayout[] tracks=new FrameLayout[3];private final View[] fills=new View[3];
 private TextView time,meridiem,date,weatherMain,weatherDetail;
 private int page=PageRoute.NONE,attemptCity;
 private long lastAttempt;
 private Weather cached;
 private boolean fetching,destroyed,sampling;
 Dashboard(Context context,Handler ui,IntConsumer navigate){this.context=context;this.ui=ui;this.navigate=navigate;}
 private int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color,float radius,boolean outline){
  GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));
  if(outline)bg.setStroke(dp(1),BORDER);return bg;
 }
 private TextView label(String value,float size,int color,String family){
  TextView t=new TextView(context);t.setText(value);t.setTextSize(size);t.setTextColor(color);
  t.setTypeface(Typeface.create(family,Typeface.NORMAL));t.setIncludeFontPadding(false);
  t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);return t;
 }
 private TextView body(String value,float size,int color){return label(value,size,color,"sans-serif");}
 private TextView medium(String value,float size,int color){return label(value,size,color,"sans-serif-medium");}
 private LinearLayout column(){LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private void gap(LinearLayout l,int size){l.addView(new View(context),new LinearLayout.LayoutParams(1,dp(size)));}
 private View wrap(View content){
  FrameLayout frame=new FrameLayout(context);frame.setBackgroundColor(BG);
  frame.setPadding(dp(26),dp(12),dp(26),dp(8));
  frame.addView(content,new FrameLayout.LayoutParams(-1,-1));
  return frame;
 }
 private LinearLayout footer(int active,String prev,int prevPage,String next,int nextPage){
  LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);
  TextView left=nav("‹  "+prev,Gravity.START,prevPage);row.addView(left,new LinearLayout.LayoutParams(0,-1,1));
  LinearLayout dots=new LinearLayout(context);dots.setGravity(Gravity.CENTER);dots.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  for(int i=0;i<4;i++){
   int size=i==active?6:4;View dot=new View(context);dot.setBackground(shape(i==active?AMBER:DIM,4,false));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(size),dp(size));lp.setMargins(dp(3),0,dp(3),0);dots.addView(dot,lp);
  }
  row.addView(dots,new LinearLayout.LayoutParams(dp(60),-1));
  TextView right=nav(next+"  ›",Gravity.END,nextPage);row.addView(right,new LinearLayout.LayoutParams(0,-1,1));
  return row;
 }
 private TextView nav(String text,int alignment,int page){
  TextView t=medium(text,12,SUB);t.setGravity(alignment|Gravity.CENTER_VERTICAL);t.setFocusable(true);
  t.setOnClickListener(v->navigate.accept(page));return t;
 }
 View device(){
  if(deviceView!=null)return deviceView;
  LinearLayout layout=column();deviceView=wrap(layout);
  LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);
  header.addView(medium("设备状态",22,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  header.addView(body("小米 LX04",12,SUB));
  layout.addView(header,new LinearLayout.LayoutParams(-1,dp(39)));gap(layout,6);
  for(int row=0;row<2;row++){
   LinearLayout line=new LinearLayout(context);layout.addView(line,new LinearLayout.LayoutParams(-1,0,1));
   if(row==1)line.setPadding(0,dp(8),0,0);
   for(int col=0;col<2;col++){
    int n=row*2+col;LinearLayout cell=column();cell.setGravity(Gravity.CENTER_VERTICAL);
    cell.setPadding(dp(15),dp(7),dp(15),dp(7));cell.setBackground(shape(CARD,13,true));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(col==1)lp.leftMargin=dp(8);line.addView(cell,lp);
    cell.addView(medium(new String[]{"CPU","内存","储存","芯片温度"}[n],12,SUB));gap(cell,5);
    values[n]=medium("—",27,TEXT);values[n].setFontFeatureSettings("tnum");cell.addView(values[n]);gap(cell,5);
    details[n]=body("等待读取",11,SUB);cell.addView(details[n]);
    if(n<3){
     gap(cell,7);FrameLayout track=new FrameLayout(context);track.setBackground(shape(DIM,2,false));cell.addView(track,new LinearLayout.LayoutParams(-1,dp(2)));
     View fill=new View(context);fill.setBackground(shape(AMBER,2,false));track.addView(fill,new FrameLayout.LayoutParams(0,-1));tracks[n]=track;fills[n]=fill;
    }
   }
  }
  layout.addView(footer(PageRoute.DEVICE,"时钟",PageRoute.CLOCK,"设置",PageRoute.CONFIG),new LinearLayout.LayoutParams(-1,dp(38)));
  return deviceView;
 }
 View clock(){
  if(clockView!=null)return clockView;
  LinearLayout layout=column();clockView=wrap(layout);
  LinearLayout hero=column();hero.setGravity(Gravity.CENTER);layout.addView(hero,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout face=new LinearLayout(context);face.setGravity(Gravity.CENTER);face.setBaselineAligned(false);
  time=label("--:--",98,TEXT,"sans-serif-light");time.setFontFeatureSettings("tnum");time.setLetterSpacing(-.035f);
  time.setGravity(Gravity.CENTER);face.addView(time,new LinearLayout.LayoutParams(-2,-2));
  meridiem=medium("",13,AMBER);meridiem.setGravity(Gravity.CENTER);
  LinearLayout.LayoutParams am=new LinearLayout.LayoutParams(-2,-2);am.gravity=Gravity.BOTTOM;am.leftMargin=dp(9);am.bottomMargin=dp(17);
  face.addView(meridiem,am);hero.addView(face,new LinearLayout.LayoutParams(-2,-2));gap(hero,9);
  date=body("",15,SUB);date.setGravity(Gravity.CENTER);hero.addView(date);
  LinearLayout weather=column();weather.setGravity(Gravity.CENTER);weather.setPadding(dp(13),dp(8),dp(13),dp(8));weather.setBackground(shape(CARD,13,true));
  LinearLayout.LayoutParams card=new LinearLayout.LayoutParams(-1,dp(52));card.leftMargin=dp(48);card.rightMargin=dp(48);
  layout.addView(weather,card);
  weatherMain=medium("天气未开启",14,TEXT);weather.addView(weatherMain);gap(weather,4);
  weatherDetail=body("在设置里选择城市",10,SUB);weatherDetail.setGravity(Gravity.CENTER);weather.addView(weatherDetail);
  layout.addView(footer(PageRoute.CLOCK,"小赫",PageRoute.FACE,"设备",PageRoute.DEVICE),new LinearLayout.LayoutParams(-1,dp(38)));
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
  if(sampling)return;
  sampling=true;jobs.execute(()->{
   DeviceMetrics m=monitor.sample(context);ui.post(()->{
    sampling=false;if(destroyed||page!=PageRoute.DEVICE)return;
    String[] v={m.cpu,m.memory,m.storage,m.temperature},d={m.cpuDetail,m.memoryDetail,m.storageDetail,m.temperatureDetail};
    for(int i=0;i<4;i++){
     boolean missing="—".equals(v[i]);
     values[i].setText(missing?"不可用":v[i]);values[i].setTextSize(missing?15:27);
     values[i].setTextColor(missing?SUB:TEXT);details[i].setText(d[i]);
    }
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
  boolean fullDay=android.text.format.DateFormat.is24HourFormat(context);
  time.setText(new SimpleDateFormat(fullDay?"HH:mm":"h:mm",Locale.ROOT).format(d));
  meridiem.setVisibility(fullDay?View.GONE:View.VISIBLE);
  if(!fullDay)meridiem.setText(new SimpleDateFormat("a",Locale.US).format(d));
  date.setText(new SimpleDateFormat("M月d日  '·'  EEEE",Locale.SIMPLIFIED_CHINESE).format(d));
  int city=Weather.city(VoiceService.prefs(context).getInt(Weather.CITY,0));
  if(city==0){
   weatherMain.setText("天气未开启");weatherDetail.setText("在设置里选择城市");return;
  }
  if(cached==null||cached.city!=city)cached=Weather.load(context,city);
  boolean canShow=cached!=null&&cached.usable(now);
  if(canShow){
   weatherMain.setText(Weather.CITIES[city]+"  ·  "+cached.temp+"°  "+Weather.condition(cached.code));
   String updated=new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(cached.at));
   weatherDetail.setText((cached.fresh(now)?"":"缓存 ")+updated+"  ·  Open-Meteo");
  }else{
   weatherMain.setText(Weather.CITIES[city]+"  ·  天气暂不可用");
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
