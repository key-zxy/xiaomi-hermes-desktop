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

/** Native, low-motion panels for devices, tablets and configured hardware profiles. The voice screen remains independent. */
final class Dashboard {
 static final int BG=0xff111115, CARD=0xff1b1a20, TEXT=0xfff3e6d9, SUB=0xffbaaca0, AMBER=0xffffcd91, DIM=0xff3b3330, BORDER=0xff302a2c;
 private final Context context;
 private final boolean speaker;
 private final Handler ui;
 private final IntConsumer navigate;
 private final ExecutorService jobs=Executors.newSingleThreadExecutor();
 private final ExecutorService rootJobs=Executors.newSingleThreadExecutor();
 private final ExecutorService weatherJobs=Executors.newSingleThreadExecutor();
 private final DeviceMetrics.Reader monitor=new DeviceMetrics.Reader();
 private View deviceView,clockView;
 private final TextView[] values=new TextView[4],details=new TextView[4];
 private final FrameLayout[] tracks=new FrameLayout[3];private final View[] fills=new View[3];
 private final MetricArt[] art=new MetricArt[4];
 private TextView time,meridiem,date,weatherMain,weatherDetail,rootOption;
 private boolean rootEnabled,rootError,askingRoot;
 private RootMetrics.Request rootRequest;
 private RootMetrics.Reading previousRoot;
 private RootMetrics.Display direct;
 private DeviceMetrics ordinary;
 private final Runnable revisitRoot=()->requestRoot(false);
 private int page=PageRoute.NONE,attemptCity;
 private long lastAttempt;
 private Weather cached;
 private boolean fetching,destroyed,sampling;
 private final java.util.function.IntSupplier cityChoice,refreshSeconds;
 Dashboard(Context context,Handler ui,IntConsumer navigate){
  this(context,ui,navigate,()->Weather.city(VoiceService.prefs(context).getInt(Weather.CITY,0)),null);
 }
 Dashboard(Context context,Handler ui,IntConsumer navigate,java.util.function.IntSupplier cityChoice,java.util.function.IntSupplier refreshSeconds){
  this.context=context;this.speaker=DeviceProfile.isSpeakerMode(context);this.ui=ui;this.navigate=navigate;
  this.cityChoice=cityChoice;this.refreshSeconds=refreshSeconds;
 }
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
  int side=dp(speaker?26:20);frame.setPadding(side,dp(speaker?12:0),side,dp(speaker?8:0));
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
  if(!speaker)return deviceDevice();
  LinearLayout layout=column();deviceView=wrap(layout);
  LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);
  header.addView(medium("设备状态",22,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  rootOption=medium("授权硬件读取",12,AMBER);rootOption.setGravity(Gravity.CENTER);
  rootOption.setPadding(dp(12),0,dp(12),0);rootOption.setBackground(shape(CARD,12,true));
  if(speaker)header.addView(rootOption,new LinearLayout.LayoutParams(-2,dp(33)));
  else{
   TextView model=body(android.os.Build.MODEL,13,SUB);model.setGravity(Gravity.END);
   model.setMaxWidth(dp(145));header.addView(model,new LinearLayout.LayoutParams(-2,-2));
  }
  rootOption.setOnClickListener(v->{
   if(rootEnabled||rootRequest!=null){rootEnabled=false;rootError=false;pauseRoot();paintDevice();}
   else new android.app.AlertDialog.Builder(context,android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
    .setTitle("读取设备硬件指标")
    .setMessage("通过系统 Superuser / Magisk 授权，读取整机 CPU 负载和芯片温度。不更改系统；只在设备页采样，关闭应用后需重新开启。")
    .setNegativeButton("取消",null).setPositiveButton("请求授权",(d,n)->requestRoot(true)).show();
  });
  layout.addView(header,new LinearLayout.LayoutParams(-1,dp(speaker?39:40)));gap(layout,speaker?6:4);
  boolean stacked=false;LinearLayout cards=layout;int cols=2;
  for(int row=0;row<4/cols;row++){
   LinearLayout line=new LinearLayout(context);cards.addView(line,new LinearLayout.LayoutParams(-1,speaker?0:-2,1));
   if(row>0)line.setPadding(0,dp(8),0,0);
   for(int col=0;col<cols;col++){
    int n=row*cols+col;LinearLayout cell=column();cell.setGravity(Gravity.CENTER_VERTICAL);
    cell.setPadding(dp(stacked?18:15),dp(speaker?7:10),dp(stacked?18:15),dp(speaker?7:10));cell.setBackground(shape(CARD,13,true));
    if(!speaker)cell.setMinimumHeight(dp(stacked?100:96));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(col>0)lp.leftMargin=dp(8);line.addView(cell,lp);
    cell.addView(medium(new String[]{"CPU","内存","储存","芯片温度"}[n],speaker?12:13,SUB));gap(cell,5);
    values[n]=medium("—",27,TEXT);values[n].setFontFeatureSettings("tnum");cell.addView(values[n]);gap(cell,5);
    details[n]=body("等待读取",speaker?11:12,SUB);
    if(!speaker){details[n].setSingleLine(false);details[n].setMaxLines(2);}
    cell.addView(details[n]);
    if(n<3){
     gap(cell,7);FrameLayout track=new FrameLayout(context);track.setBackground(shape(DIM,2,false));cell.addView(track,new LinearLayout.LayoutParams(-1,dp(2)));
     View fill=new View(context);fill.setBackground(shape(AMBER,2,false));track.addView(fill,new FrameLayout.LayoutParams(0,-1));tracks[n]=track;fills[n]=fill;
    }
   }
  }
  if(speaker)layout.addView(footer(PageRoute.DEVICE,"时钟",PageRoute.CLOCK,"设置",PageRoute.CONFIG),new LinearLayout.LayoutParams(-1,dp(speaker?38:48)));
  return deviceView;
 }
 private View deviceDevice(){
  LinearLayout layout=column();deviceView=wrap(layout);
  LinearLayout top=new LinearLayout(context);top.setGravity(Gravity.CENTER_VERTICAL);
  top.addView(medium("设备状态",23,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  TextView model=medium(android.os.Build.MODEL,11,SUB);model.setMaxWidth(dp(180));
  model.setPadding(dp(10),dp(5),dp(10),dp(5));model.setBackground(shape(0xff242029,12,true));top.addView(model);
  layout.addView(top,new LinearLayout.LayoutParams(-1,dp(45)));
  android.widget.ScrollView scroll=new android.widget.ScrollView(context);
  scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
  layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout grid=column();grid.setPadding(0,0,0,dp(5));scroll.addView(grid,new android.widget.ScrollView.LayoutParams(-1,-2));
  String[] names={"CPU","内存","存储","芯片温度"};
  int[] colors={AMBER,0xffa5c2ff,0xffa8d8bd,0xffefaaa0};
  for(int r=0;r<2;r++){
   LinearLayout pair=new LinearLayout(context);
   LinearLayout.LayoutParams rl=new LinearLayout.LayoutParams(-1,-2,1);if(r==1)rl.topMargin=dp(9);grid.addView(pair,rl);
   for(int j=0;j<2;j++){
    int n=r*2+j;
    LinearLayout card=new LinearLayout(context);card.setGravity(Gravity.CENTER_VERTICAL);
    card.setMinimumHeight(dp(98));card.setPadding(dp(15),dp(10),dp(12),dp(10));card.setBackground(shape(0xff1b1920,18,true));
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-1,1);if(j!=0)cp.leftMargin=dp(9);pair.addView(card,cp);
    LinearLayout words=column();words.setGravity(Gravity.CENTER_VERTICAL);
    card.addView(words,new LinearLayout.LayoutParams(0,-1,3));
    words.addView(medium(names[n],13,colors[n]));gap(words,4);
    values[n]=medium("—",28,TEXT);values[n].setFontFeatureSettings("tnum");words.addView(values[n]);gap(words,5);
    details[n]=body("等待读取",11,SUB);details[n].setSingleLine(false);details[n].setMaxLines(2);words.addView(details[n]);
    art[n]=new MetricArt(context,n);card.addView(art[n],new LinearLayout.LayoutParams(0,dp(71),2));
   }
  }
  return deviceView;
 }
 View clock(){
  if(clockView!=null)return clockView;
  FrameLayout scene=new FrameLayout(context);clockView=scene;scene.setBackgroundColor(BG);
  time=label("--:--",114,TEXT,"sans-serif-light");time.setFontFeatureSettings("tnum");time.setLetterSpacing(-.025f);
  time.setGravity(Gravity.CENTER);
  meridiem=medium("",14,AMBER);
  date=body("",15,SUB);date.setGravity(Gravity.CENTER);date.setLetterSpacing(.018f);
  scene.addView(new ClockFace(),new FrameLayout.LayoutParams(-1,-1));
  FrameLayout.LayoutParams navLp=new FrameLayout.LayoutParams(-1,dp(speaker?38:48),Gravity.BOTTOM);navLp.setMargins(dp(26),0,dp(26),dp(8));
  if(speaker)scene.addView(footer(PageRoute.CLOCK,"小赫",PageRoute.FACE,"设备",PageRoute.DEVICE),navLp);
  // Independent top-right slots: the immersive ROM does not need to resolve nested WRAP_CONTENT/END measurement.
  weatherMain=medium("天气未开启",14,TEXT);
  weatherDetail=body("在设置里选择城市",10,SUB);
  attachWeatherLine(scene,weatherMain,17,22);
  attachWeatherLine(scene,weatherDetail,40,16);
  return clockView;
 }
 private void attachWeatherLine(FrameLayout scene,TextView line,int top,int height){
  line.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  int width=dp(Math.min(170,Math.max(96,context.getResources().getConfiguration().screenWidthDp-52)));
  FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(width,dp(height),Gravity.TOP|Gravity.RIGHT);
  bounds.topMargin=dp(top);bounds.rightMargin=dp(26);
  scene.addView(line,bounds);
 }
 private final class ClockFace extends android.view.ViewGroup {
  private final float nominal=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,114,context.getResources().getDisplayMetrics());
  private final android.text.TextPaint measureTime=new android.text.TextPaint();
  ClockFace(){super(Dashboard.this.context);addView(time);addView(meridiem);addView(date);}
  private int bound(int px){return MeasureSpec.makeMeasureSpec(Math.max(1,px),MeasureSpec.AT_MOST);}
  @Override protected void onMeasure(int widthSpec,int heightSpec){
   int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);
   date.measure(bound(width-dp(48)),bound(height));
   boolean suffix=meridiem.getVisibility()!=GONE;
   if(suffix)meridiem.measure(bound(width),bound(height));
   int limit=ClockPlacement.maxDigitsWidth(width,dp(24),suffix?meridiem.getMeasuredWidth():0,dp(10));
   // Use the widest possible tabular string to keep font size stable across minute changes.
   measureTime.set(time.getPaint());measureTime.setTextSize(nominal);
   android.graphics.Paint.FontMetrics m=measureTime.getFontMetrics();
   float size=ClockPlacement.fit(nominal,measureTime.measureText("88:88")+dp(6),m.descent-m.ascent,limit,Math.max(1,(int)(height*.44f)));
   if(Math.abs(time.getTextSize()-size)>.05f)time.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);
   time.measure(bound(limit),bound(height));
   setMeasuredDimension(width,height);
  }
  @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
   int width=right-left,height=bottom-top;
   int tw=time.getMeasuredWidth(),th=time.getMeasuredHeight(),tx=ClockPlacement.center(width,tw),ty=ClockPlacement.center(height,th);
   time.layout(tx,ty,tx+tw,ty+th);
   if(meridiem.getVisibility()!=GONE){
    int mx=ClockPlacement.suffixLeft(tx,tw,dp(10)),my=ClockPlacement.suffixTop(ty,time.getBaseline(),meridiem.getBaseline());
    meridiem.layout(mx,my,mx+meridiem.getMeasuredWidth(),my+meridiem.getMeasuredHeight());
   }
   int dw=date.getMeasuredWidth(),dh=date.getMeasuredHeight(),dx=ClockPlacement.center(width,dw),dy=ty+th+dp(14);
   date.layout(dx,dy,dx+dw,dy+dh);
  }
 }
 void show(int page){
  if(destroyed)return;
  int old=this.page;this.page=page;ui.removeCallbacks(tick);
  // Magisk can briefly pause the Activity while showing the first explicit consent prompt.
  if(page!=PageRoute.DEVICE&&!(page==PageRoute.NONE&&askingRoot)
      &&(old==PageRoute.DEVICE||rootRequest!=null))pauseRoot();
  if(old!=PageRoute.DEVICE&&page==PageRoute.DEVICE){paintDevice();if(rootEnabled)requestRoot(false);}
  if(page==PageRoute.CLOCK||page==PageRoute.DEVICE)tick.run();
 }
 void destroy(){destroyed=true;page=PageRoute.NONE;ui.removeCallbacks(tick);pauseRoot();jobs.shutdownNow();rootJobs.shutdownNow();weatherJobs.shutdownNow();}
 void changedWeather(){cached=null;attemptCity=0;lastAttempt=0;if(page==PageRoute.CLOCK)clockTick();}
 private final Runnable tick=new Runnable(){public void run(){
  if(destroyed)return;
  if(page==PageRoute.DEVICE){deviceTick();ui.postDelayed(this,refreshSeconds==null?3500:1000L*refreshSeconds.getAsInt());}
  if(page==PageRoute.CLOCK){clockTick();ui.postDelayed(this,Math.max(300,60_000L-System.currentTimeMillis()%60_000L));}
 }};
 private void deviceTick(){
  if(sampling)return;
  sampling=true;jobs.execute(()->{
   DeviceMetrics measurement=monitor.sample(context);ui.post(()->{
    sampling=false;if(destroyed||page!=PageRoute.DEVICE)return;
    ordinary=measurement;paintDevice();
   });
  });
 }
 private void requestRoot(boolean userInitiated){
  if(!speaker||destroyed||page!=PageRoute.DEVICE||rootRequest!=null||(!userInitiated&&!rootEnabled))return;
  rootError=false;askingRoot=userInitiated;RootMetrics.Request request=new RootMetrics.Request();rootRequest=request;updateRootControl();
  rootJobs.execute(()->{
   RootMetrics.Reading result=null;
   try{result=request.read(userInitiated?25_000L:3500L);}catch(Exception ignored){}
   RootMetrics.Reading read=result;
   ui.post(()->{
    if(destroyed||rootRequest!=request)return;
    rootRequest=null;askingRoot=false;
    if(read==null){rootError=true;rootEnabled=false;previousRoot=null;direct=null;}
    else{
     rootEnabled=true;direct=RootMetrics.display(previousRoot,read);previousRoot=read;
     if(page==PageRoute.DEVICE)ui.postDelayed(revisitRoot,direct.cpu<0?1800L:8000L);
    }
    paintDevice();
   });
  });
 }
 private void pauseRoot(){
  ui.removeCallbacks(revisitRoot);RootMetrics.Request stopping=rootRequest;rootRequest=null;askingRoot=false;
  if(stopping!=null)stopping.cancel();
  previousRoot=null;direct=null;
 }
 private void updateRootControl(){
  if(rootOption==null)return;
  rootOption.setText(rootRequest!=null&&!rootEnabled?"取消授权请求":rootEnabled?"停止硬件读取":rootError?"重试授权":"授权硬件读取");
 }
 private void paintDevice(){
  updateRootControl();
  DeviceMetrics m=ordinary;if(m==null||page!=PageRoute.DEVICE)return;
  String[] v={m.cpu,m.memory,m.storage,m.temperature},d={m.cpuDetail,m.memoryDetail,m.storageDetail,m.temperatureDetail};
  int[] percentages={m.cpuPercent,m.memoryPercent,m.storagePercent};
  if(direct!=null&&direct.fresh(android.os.SystemClock.elapsedRealtime())){
   if(direct.cpu>=0){v[0]=direct.cpu+"%";d[0]="整机负载 · 直读";percentages[0]=direct.cpu;}
   else{v[0]="采样中";d[0]="整机负载 · 直读";percentages[0]=-1;}
   v[3]=String.format(Locale.ROOT,"%.1f °C",direct.celsius);d[3]="CPU 芯片 · 直读";
  }else if(rootError&&"—".equals(v[3])){
   d[3]="硬件读取未获授权或不可用";
  }
  for(int i=0;i<4;i++){
   boolean missing="—".equals(v[i]);
   values[i].setText(missing?"不可用":v[i]);values[i].setTextSize(missing||"采样中".equals(v[i])?15:27);
   values[i].setTextColor(missing?SUB:TEXT);details[i].setText(d[i]);
  }
  if(!speaker){
   for(int i=0;i<3;i++)art[i].sample(percentages[i]<0?Float.NaN:percentages[i]);
   float degrees=Float.NaN;
   if(!"—".equals(v[3])){
    try{degrees=Float.parseFloat(v[3].replace("°C","").trim());}catch(NumberFormatException ignored){}
   }
   art[3].sample(degrees);
   return;
  }
  for(int i=0;i<3;i++){final int n=i;FrameLayout t=tracks[i];t.post(()->{
   if(destroyed)return;View f=fills[n];android.view.ViewGroup.LayoutParams p=f.getLayoutParams();
   p.width=Math.max(0,Math.round(t.getWidth()*percentages[n]/100f));f.setLayoutParams(p);
  });}
 }
 private void clockTick(){
  long now=System.currentTimeMillis();Date d=new Date(now);
  boolean fullDay=android.text.format.DateFormat.is24HourFormat(context);
  time.setText(new SimpleDateFormat(fullDay?"HH:mm":"h:mm",Locale.ROOT).format(d));
  meridiem.setVisibility(fullDay?View.GONE:View.VISIBLE);
  if(!fullDay)meridiem.setText(new SimpleDateFormat("a",Locale.US).format(d));
  date.setText(new SimpleDateFormat("M月d日  '·'  EEEE",Locale.SIMPLIFIED_CHINESE).format(d));
  int city=Weather.city(cityChoice.getAsInt());
  if(city==0){
   weatherMain.setText("天气未开启");weatherDetail.setText("在设置里选择城市");return;
  }
  if(cached==null||cached.city!=city)cached=Weather.load(context,city);
  boolean canShow=cached!=null&&cached.usable(now);
  if(canShow){
   weatherMain.setText(Weather.CITIES[city]+" · "+cached.temp+"° "+Weather.condition(cached.code));
   String updated=new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(cached.at));
   weatherDetail.setText((cached.fresh(now)?"":"缓存 ")+updated+"  ·  Open-Meteo");
  }else{
   weatherMain.setText(Weather.CITIES[city]+" · 天气暂不可用");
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
     if(finished!=null&&city==Weather.city(cityChoice.getAsInt()))cached=finished;
     clockTick();
    });
   });
  }
 }
}
