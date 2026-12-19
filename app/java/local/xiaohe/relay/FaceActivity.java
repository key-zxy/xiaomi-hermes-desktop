package local.xiaohe.relay;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.PackageManager;import android.Manifest;import android.view.*;import android.widget.*;import android.text.InputType;import android.graphics.Rect;import android.graphics.drawable.GradientDrawable;import android.view.inputmethod.InputMethodManager;import java.io.*;import org.json.*;
public final class FaceActivity extends Activity {
 EyesView web;boolean ready;GestureDetector gestures;
 private FrameLayout deck,facePage;
 private View configPage,visiblePage,leavingPage;
 private ConversationRimView rim;
 private boolean pageChanging, swipeCaptured,resumed;
 private int shown=PageRoute.NONE;
 private int animation;
 private PageRoute route;
 private Dashboard dashboard;
 private SwipeRoute swipe;
 private DrawerGesture drawerPull;
 private AppDrawer drawer;
 private static final int BG=0xff111115,SURFACE=0xff1b1a20,TEXT=0xfff3e6d9,SUB=0xffc7b6a7,ACCENT=0xffffcd91;

 private static final int PICK_WAKE_RESPONSE=171;
 private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
 private android.os.CancellationSignal promptImport;
 private WakePrompt.Playback promptPreview;
 private long previewRequest;
 private Runnable refreshWakePrompt;

 void event(String kind,String state,String text,float level){if(!ready||web==null)return;if("level".equals(kind))web.level(level);else if("caption".equals(kind))web.invalidate();else if(state!=null){web.state(state,text);syncRim();}}
 private void syncRim(){if(rim!=null)rim.sync(resumed&&ConversationRim.visible(FaceBus.activeVoice,FaceBus.blocked,FaceBus.state),FaceBus.voiceStartedAt,FaceBus.state);}
 void syncVoiceRoute(){
  if(!ready||route==null)return;
  if(FaceBus.activeVoice!=0){
   long before=route.sessionId();route.wake(FaceBus.activeVoice);
   if(route.sessionId()!=before)hideDrawer(false);
  }
  else if(FaceBus.finishedVoice!=0)route.end(FaceBus.finishedVoice);
  syncRim();
  renderPage(resumed);
 }
 void restoreFace(){if(!ready)return;if(VoiceService.prefs(this).getBoolean("mute",false)){FaceBus.mute(true);}else if(!new File(getFilesDir(),"service-config.json").exists()){FaceBus.local("setup");}else if(!VoiceService.permitted(this)){FaceBus.local("permission");}else event("ui",FaceBus.state,FaceBus.text,0);}
 void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 @Override public void onCreate(Bundle s){super.onCreate(s);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);immersive();
 web=new EyesView(this);ready=true;web.setContentDescription("小赫桌面。轻触唤醒或打断，左滑看时钟，长按打开设置，在小赫页面上滑打开应用。");
 deck=new FrameLayout(this);deck.setBackgroundColor(BG);
 route=new PageRoute(PageRoute.startupPage(VoiceService.prefs(this).getInt("start_page",2)));
 if(s!=null&&s.getLong("voice_process",0)==FaceBus.PROCESS_ID)route.restore(s.getInt("shown_page",route.current),s.getInt("voice_origin",PageRoute.NONE),s.getLong("voice_session",0));
 dashboard=new Dashboard(this,main,this::manualPage);
 facePage=new FrameLayout(this);facePage.addView(web,new FrameLayout.LayoutParams(-1,-1));
 FrameLayout grip=new FrameLayout(this);grip.setContentDescription("打开应用列表");grip.setFocusable(true);
 View dash=new View(this);dash.setBackground(surface(0xff483b36,2));
 grip.addView(dash,new FrameLayout.LayoutParams(dp(34),dp(3),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
 FrameLayout.LayoutParams handle=new FrameLayout.LayoutParams(dp(92),dp(31),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);handle.bottomMargin=dp(8);
 facePage.addView(grip,handle);grip.setOnClickListener(v->showDrawer());
 FrameLayout screen=new FrameLayout(this);screen.addView(deck,new FrameLayout.LayoutParams(-1,-1));
 rim=new ConversationRimView(this);screen.addView(rim,new FrameLayout.LayoutParams(-1,-1));
 setContentView(screen);renderPage(false);
 int slop=ViewConfiguration.get(this).getScaledTouchSlop();
 swipe=new SwipeRoute(slop,dp(56));drawerPull=new DrawerGesture(slop,dp(42));
 getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

 gestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
 public boolean onDown(MotionEvent e){return true;}public void onLongPress(MotionEvent e){settings();}
 public boolean onSingleTapUp(MotionEvent e){if(VoiceService.prefs(FaceActivity.this).getBoolean("mute",false))return true;
 else if(!new File(getFilesDir(),"service-config.json").isFile())settings();else if(!VoiceService.permitted(FaceActivity.this))permit();
 else if(VoicePhase.interruptible(FaceBus.state))VoiceService.control("interrupt");else if(!"listening".equals(FaceBus.state)&&!"waking".equals(FaceBus.state))VoiceService.control("wake");return true;}});
 web.setOnTouchListener((v,e)->{if(route.current==PageRoute.FACE&&!drawerOpen())gestures.onTouchEvent(e);return true;});}
 private boolean drawerOpen(){return drawer!=null&&drawer.isOpen();}
 private void showDrawer(){
  if(route.current!=PageRoute.FACE||pageChanging||drawerOpen())return;
  if(drawer==null){drawer=new AppDrawer(this,main,()->hideDrawer(true));deck.addView(drawer,new FrameLayout.LayoutParams(-1,-1));}
  facePage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  swipe.cancel();drawerPull.cancel();web.running(false);drawer.reveal();
 }
 private void hideDrawer(boolean animate){
  if(!drawerOpen())return;
  drawer.hide(animate);facePage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
  if(drawerPull!=null)drawerPull.cancel();if(web!=null)web.running(resumed&&shown==PageRoute.FACE);
 }
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private boolean isEditingAt(View v,float x,float y){
  if(v.getVisibility()!=View.VISIBLE)return false;
  if(v instanceof EditText){Rect r=new Rect();return v.getGlobalVisibleRect(r)&&r.contains((int)x,(int)y);}
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=g.getChildCount()-1;i>=0;i--)if(isEditingAt(g.getChildAt(i),x,y))return true;}
  return false;
 }
 @Override public boolean dispatchTouchEvent(MotionEvent e){
  if(swipe==null||deck==null)return super.dispatchTouchEvent(e);
  if(pageChanging)return true;
  boolean apps=drawerOpen();
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    swipeCaptured=false;
    swipe.down(e.getX(),e.getY(),!apps&&(route.current!=PageRoute.CONFIG||!isEditingAt(configPage,e.getRawX(),e.getRawY())));
    drawerPull.down(e.getX(),e.getY(),route.current==PageRoute.FACE,apps,deck.getHeight(),apps&&drawer.canDismissFrom(e.getRawX(),e.getRawY()));break;
   case MotionEvent.ACTION_POINTER_DOWN:
    swipe.cancel();drawerPull.cancel();if(swipeCaptured)return true;break;
   case MotionEvent.ACTION_MOVE:
    if(!swipeCaptured&&drawerPull.move(e.getX(),e.getY())){
     swipe.cancel();cancelChildTouch(e);swipeCaptured=true;
    }else if(!swipeCaptured&&!apps&&swipe.move(e.getX(),e.getY(),route.current>PageRoute.FACE,route.current<PageRoute.CONFIG)){
     drawerPull.cancel();cancelChildTouch(e);swipeCaptured=true;
    }
    if(swipeCaptured)return true;break;
   case MotionEvent.ACTION_UP:{
    int vertical=drawerPull.up(e.getX(),e.getY());
    if(vertical!=DrawerGesture.NONE){
     if(!swipeCaptured)cancelChildTouch(e);swipeCaptured=false;swipe.cancel();
     if(vertical==DrawerGesture.OPEN)showDrawer();else hideDrawer(true);return true;
    }
    int direction=swipe.up(e.getX(),e.getY(),route.current>PageRoute.FACE,route.current<PageRoute.CONFIG);
    if(direction!=SwipeRoute.NONE){if(!swipeCaptured)cancelChildTouch(e);swipeCaptured=false;manualPage(route.current-direction);return true;}
    if(swipeCaptured){swipeCaptured=false;return true;}break;
   }
   case MotionEvent.ACTION_CANCEL:
    swipe.cancel();drawerPull.cancel();if(swipeCaptured){swipeCaptured=false;return true;}break;
  }
  return super.dispatchTouchEvent(e);
 }
 private void cancelChildTouch(MotionEvent e){
  MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
  super.dispatchTouchEvent(cancel);cancel.recycle();
 }
 @Override public void onBackPressed(){if(drawerOpen()){hideDrawer(true);return;}if(route.current!=PageRoute.FACE){if(!pageChanging)manualPage(PageRoute.FACE);}else if(FaceBus.activeVoice!=0)VoiceService.control("end");else super.onBackPressed();}
 @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("shown_page",route.current);out.putInt("voice_origin",route.origin);out.putLong("voice_session",route.sessionId());out.putLong("voice_process",FaceBus.PROCESS_ID);}
 private void hideKeyboard(){
  View focused=getCurrentFocus();
  if(focused!=null){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focused.getWindowToken(),0);focused.clearFocus();}
 }
 private void manualPage(int page){route.manual(page);renderPage(true);}
 private View pageView(int id){
  if(id==PageRoute.FACE)return facePage;
  if(id==PageRoute.DEVICE)return dashboard.device();
  if(id==PageRoute.CLOCK)return dashboard.clock();
  if(configPage==null)configPage=createConfigPage();
  return configPage;
 }
 private void resetAnimation(){
  animation++;
  if(visiblePage!=null){visiblePage.animate().cancel();visiblePage.setTranslationX(0);}
  if(leavingPage!=null){leavingPage.animate().cancel();leavingPage.setTranslationX(0);leavingPage.setVisibility(View.GONE);leavingPage=null;}
  pageChanging=false;
 }
 private void renderPage(boolean animate){
  if(route.current==shown)return;
  hideDrawer(false);resetAnimation();
  int before=shown;
  if(before==PageRoute.CONFIG){hideKeyboard();stopPromptPreview();if(refreshWakePrompt!=null)refreshWakePrompt.run();}
  View from=visiblePage,to=pageView(route.current);
  if(to.getParent()==null)deck.addView(to,new FrameLayout.LayoutParams(-1,-1));
  to.bringToFront();to.setVisibility(View.VISIBLE);to.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
  shown=route.current;visiblePage=to;
  if(shown==PageRoute.CONFIG&&refreshWakePrompt!=null)refreshWakePrompt.run();
  if(shown==PageRoute.FACE)restoreFace();
  web.running(resumed&&shown==PageRoute.FACE);
  if(resumed)dashboard.show(shown);
  if(from==null)return;
  from.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  float width=deck.getWidth();
  if(!animate||width<1){from.setVisibility(View.GONE);return;}
  pageChanging=true;leavingPage=from;
  int token=animation;
  float dir=shown>before?-1:1;
  to.setTranslationX(-dir*width);
  from.animate().translationX(dir*width).setDuration(200).start();
  to.animate().translationX(0).setDuration(200).withEndAction(()->{
   if(token!=animation)return;
   from.setVisibility(View.GONE);from.setTranslationX(0);leavingPage=null;pageChanging=false;
  }).start();
 }

 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)immersive();}
 void mute(){boolean on=!VoiceService.prefs(this).getBoolean("mute",false);VoiceService.prefs(this).edit().putBoolean("mute",on).apply();FaceBus.mute(on);
 if(on)VoiceService.stopWorker();VoiceService.sync(this);if(!on)restoreFace();}
 void stopPromptPreview(){previewRequest++;if(promptPreview!=null){promptPreview.cancel();promptPreview=null;}}
 void pickWakeResponse(){
  if(promptImport!=null)return;
  Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("audio/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/mpeg","audio/mp3","audio/x-mp3","application/octet-stream"});
  try{startActivityForResult(pick,PICK_WAKE_RESPONSE);}catch(ActivityNotFoundException e){Toast.makeText(this,"此系统没有文件选择器",Toast.LENGTH_SHORT).show();}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=PICK_WAKE_RESPONSE||result!=RESULT_OK||data==null||data.getData()==null||promptImport!=null)return;
  android.net.Uri uri=data.getData();Context app=getApplicationContext();
  android.os.CancellationSignal signal=new android.os.CancellationSignal();promptImport=signal;
  if(refreshWakePrompt!=null)refreshWakePrompt.run();
  Runnable timeout=()->{if(promptImport==signal){signal.cancel();Toast.makeText(this,"读取超时，请选择已下载到本地的 MP3",Toast.LENGTH_SHORT).show();}};
  main.postDelayed(timeout,10000);
  new Thread(()->{
   boolean ok=false;try{WakePrompt.importFile(app,uri,signal);ok=true;}catch(Exception ignored){}
   final boolean imported=ok;
   main.post(()->{
    main.removeCallbacks(timeout);if(promptImport!=signal||isDestroyed())return;
    promptImport=null;if(refreshWakePrompt!=null)refreshWakePrompt.run();
    if(!signal.isCanceled())Toast.makeText(this,imported?"唤醒回应已更新":"请选择不超过 1.2 秒、512 KB 的 MP3",Toast.LENGTH_SHORT).show();
   });
  },"xiaohe-import-response").start();
 }
 void wakePromptSettings(LinearLayout box,Switch mic){
  Switch autoCue=new Switch(this);autoCue.setText("播放唤醒回应");autoCue.setTextColor(TEXT);
  autoCue.setMinHeight(dp(42));autoCue.setChecked(VoiceService.prefs(this).getBoolean("play_wake_response",true));
  box.addView(autoCue);
  autoCue.setOnCheckedChangeListener((v,on)->VoiceService.prefs(this).edit().putBoolean("play_wake_response",on).apply());
  TextView info=label("",13,SUB);info.setPadding(0,dp(4),0,dp(8));box.addView(info);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);box.addView(row);
  Button pick=action("选择 MP3",false),preview=action("试听",false),remove=action("清除",false);
  for(Button b:new Button[]{pick,preview,remove}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(6);row.addView(b,lp);}
  refreshWakePrompt=()->{
   boolean enabled=WakePrompt.configured(this),busy=promptImport!=null;
   info.setText((busy?"正在读取 MP3…":enabled?"唤醒回应 · 已设置":"唤醒回应 · 未设置")+"\n"+WakePrompt.SETTINGS_HINT);
   pick.setEnabled(!busy);preview.setEnabled(!busy&&enabled&&mic.isChecked()&&promptPreview==null);remove.setEnabled(!busy&&enabled);
   for(Button b:new Button[]{pick,preview,remove})b.setAlpha(b.isEnabled()?1f:.43f);
  };
  pick.setOnClickListener(v->{stopPromptPreview();pickWakeResponse();});
  preview.setOnClickListener(v->{
   if(!VoiceService.prefs(this).getBoolean("mute",false)||promptPreview!=null)return;
   long request=++previewRequest;
   promptPreview=WakePrompt.audition(this,()->{if(request!=previewRequest)return;promptPreview=null;if(refreshWakePrompt!=null)refreshWakePrompt.run();});
   if(promptPreview==null)Toast.makeText(this,"正在结束上一次播放，请稍后重试",Toast.LENGTH_SHORT).show();
   refreshWakePrompt.run();
  });
  remove.setOnClickListener(v->{stopPromptPreview();try{WakePrompt.clear(this);}catch(IOException e){Toast.makeText(this,"清除失败",Toast.LENGTH_SHORT).show();}
   if(refreshWakePrompt!=null)refreshWakePrompt.run();});
  refreshWakePrompt.run();
 }
 void permit(){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},170);}
 @Override public void onRequestPermissionsResult(int req,String[] p,int[] results){super.onRequestPermissionsResult(req,p,results);if(req==170){VoiceService.sync(this);restoreFace();}}
 private String savedToken(File file){
  if(!file.isFile()||file.length()>4096)return "";
  byte[] b=new byte[(int)file.length()];try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(b);return new JSONObject(new String(b,"UTF-8")).optString("token","");}catch(Exception ignored){return "";}
 }
 void settings(){if(swipe!=null)swipe.cancel();if(drawerPull!=null)drawerPull.cancel();manualPage(PageRoute.CONFIG);}
 private GradientDrawable surface(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private TextView label(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setTypeface(android.graphics.Typeface.create("sans-serif",0));v.setIncludeFontPadding(false);return v;}
 private Button action(String title,boolean primary){
  Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);b.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x28ffffff),surface(primary?ACCENT:0xff2b2730,16),null));
  b.setMinHeight(dp(44));b.setPadding(dp(15),0,dp(15),0);return b;
 }
 private LinearLayout section(LinearLayout column,String title){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(11),dp(14),dp(10));box.setBackground(surface(SURFACE,16));
  LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,-2);row.bottomMargin=dp(11);column.addView(box,row);
  TextView heading=label(title,15,ACCENT);heading.setPadding(0,0,0,dp(4));box.addView(heading);return box;
 }
 private void displayChoice(LinearLayout parent,String title,String[] values,int current,java.util.function.IntConsumer change){
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
  row.addView(label(title,14,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  int[] selected={current>=0&&current<values.length?current:0};Button option=action(values[selected[0]]+"  ▾",false);row.addView(option);
  option.setContentDescription(title+"："+values[selected[0]]);
  option.setOnClickListener(v->new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle(title)
   .setSingleChoiceItems(values,selected[0],(dialog,which)->{
    selected[0]=which;option.setText(values[which]+"  ▾");option.setContentDescription(title+"："+values[which]);change.accept(which);dialog.dismiss();
   }).setNegativeButton("取消",null).show());
 }
 private View createConfigPage(){
  LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setBackgroundColor(BG);
  page.setFocusableInTouchMode(true);page.setPadding(dp(22),dp(8),dp(22),dp(8));
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);page.addView(header,new LinearLayout.LayoutParams(-1,-2));
  TextView title=label("桌面设置",24,TEXT);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  Button back=action("‹  小赫",false);header.addView(back);back.setOnClickListener(v->manualPage(PageRoute.FACE));
  TextView tip=label("右滑查看设备",12,SUB);tip.setPadding(0,dp(3),0,dp(8));page.addView(tip);
  ScrollView sv=new ScrollView(this);sv.setFillViewport(false);sv.setClipToPadding(false);page.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,dp(2),0,dp(6));sv.addView(body);
  LinearLayout display=section(body,"主页与天气");
  SharedPreferences preferences=VoiceService.prefs(this);
  displayChoice(display,"初始显示",new String[]{"小赫","时钟与天气","设备"},PageRoute.startupPage(preferences.getInt("start_page",2)),index->preferences.edit().putInt("start_page",PageRoute.startupPreference(index)).apply());
  displayChoice(display,"天气城市",Weather.CITIES,Weather.city(preferences.getInt(Weather.CITY,0)),index->{
   preferences.edit().putInt(Weather.CITY,index).apply();dashboard.changedWeather();
  });
  TextView displayHint=label("选择城市后，仅向 Open-Meteo 发送该城市的坐标查询天气，不使用定位。",11,SUB);displayHint.setPadding(0,dp(5),0,0);display.addView(displayHint);
  LinearLayout audio=section(body,"语音");
  Switch mic=new Switch(this);mic.setText("麦克风静音");mic.setTextColor(TEXT);mic.setMinHeight(dp(42));mic.setChecked(VoiceService.prefs(this).getBoolean("mute",false));audio.addView(mic);
  mic.setOnCheckedChangeListener((view,checked)->{stopPromptPreview();if(checked!=VoiceService.prefs(this).getBoolean("mute",false))mute();if(refreshWakePrompt!=null)refreshWakePrompt.run();});
  wakePromptSettings(audio,mic);
  LinearLayout control=section(body,"Hermes MCP");
  TextView pairingState=label(preferences.getString(RemoteControl.KEY,"").isEmpty()?"未配对":"已启用 · 密钥不会显示",12,SUB);control.addView(pairingState);
  EditText pairing=new EditText(this);pairing.setSingleLine();pairing.setHint("独立配对密钥 · 64 位十六进制");pairing.setInputType(129);pairing.setTextColor(TEXT);pairing.setHintTextColor(SUB);control.addView(pairing);
  Button pair=action("保存配对密钥",false),unpair=action("关闭 MCP 控制",false);control.addView(pair);control.addView(unpair);
  pair.setOnClickListener(v->{
   String key=pairing.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
   if(!key.matches("[0-9a-f]{64}")){pairing.setError("需要 64 位十六进制密钥");return;}
   if(!new File(getFilesDir(),"service-config.json").isFile()){pairing.setError("请先保存 Hermes 连接");return;}
   if(key.equals(savedToken(new File(getFilesDir(),"service-config.json")))){pairing.setError("不能使用语音连接密钥");return;}
   preferences.edit().putString(RemoteControl.KEY,key).apply();pairing.setText("");hideKeyboard();
   RemoteControl.reset(this);pairingState.setText("已启用 · 密钥不会显示");
  });
  unpair.setOnClickListener(v->{preferences.edit().remove(RemoteControl.KEY).apply();RemoteControl.sync(this);pairing.setText("");pairingState.setText("未配对");});
  LinearLayout box=section(body,"Hermes 连接");
 EditText host=new EditText(this),port=new EditText(this),token=new EditText(this);host.setSingleLine();port.setSingleLine();token.setSingleLine();
 host.setHint("Hermes 局域网 IPv4");port.setHint("端口");port.setInputType(InputType.TYPE_CLASS_NUMBER);token.setHint("设备令牌 · 64 位十六进制");token.setInputType(129);
 File file=new File(getFilesDir(),"service-config.json");JSONObject old=new JSONObject();try{byte[]b=new byte[(int)Math.min(4096,file.length())];try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(b);}old=new JSONObject(new String(b,"UTF-8"));}catch(Exception ignored){}
 host.setText(old.optString("host",""));port.setText(""+old.optInt("port",18878));final String saved=old.optString("token","");if(!saved.isEmpty())token.setHint("留空保留现有令牌");
  for(EditText field:new EditText[]{host,port,token}){field.setTextColor(TEXT);field.setHintTextColor(SUB);box.addView(field);}
  CheckBox barge=new CheckBox(this);barge.setTextColor(TEXT);barge.setText("播放时喊“小赫小赫”打断");barge.setChecked(old.optBoolean("voice_interrupt",true));box.addView(barge);
  TextView hint=label("只连接可信家庭局域网。麦克风和唤醒回应的改动即时生效；连接信息需保存。",12,SUB);hint.setPadding(0,dp(4),0,dp(8));box.addView(hint);
  LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);page.addView(footer,new LinearLayout.LayoutParams(-1,-2));
  Button save=action("保存连接",true);
  footer.addView(save,new LinearLayout.LayoutParams(-2,-2));
  save.setOnClickListener(v->{try{String h=host.getText().toString().trim(),key=token.getText().toString().trim();int n=Integer.parseInt(port.getText().toString().trim());if(key.isEmpty())key=savedToken(file);
 if(!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||!java.net.InetAddress.getByName(h).isSiteLocalAddress()||n<1||n>65535||!key.matches("[0-9a-fA-F]{64}"))throw new IllegalArgumentException();
 JSONObject j=new JSONObject().put("host",h).put("port",n).put("token",key.toLowerCase(java.util.Locale.ROOT)).put("seconds",0).put("voice_interrupt",barge.isChecked());android.util.AtomicFile af=new android.util.AtomicFile(file);FileOutputStream o=af.startWrite();try{o.write(j.toString().getBytes("UTF-8"));af.finishWrite(o);}catch(Exception err){af.failWrite(o);throw err;}
 token.setText("");token.setHint("留空保留现有令牌");hideKeyboard();
   RemoteControl.reset(this);VoiceService.control("end");if(!VoiceService.permitted(this))permit();else{VoiceService.sync(this);FaceBus.local("standby");}
   Toast.makeText(this,"连接设置已保存",Toast.LENGTH_SHORT).show();
  }catch(Exception err){Toast.makeText(this,"请检查内网 IP、端口和设备令牌",Toast.LENGTH_SHORT).show();}});
  return page;
 }
 void remoteWeatherChanged(){dashboard.changedWeather();}
 @Override protected void onResume(){super.onResume();RemoteControl.applyBrightness(this);RemoteControl.sync(this);resumed=true;FaceBus.target=this;syncVoiceRoute();web.running(shown==PageRoute.FACE&&!drawerOpen());dashboard.show(shown);restoreFace();VoiceService.sync(this);}
 @Override protected void onPause(){resumed=false;syncRim();if(FaceBus.target==this)FaceBus.target=null;web.running(false);dashboard.show(PageRoute.NONE);stopPromptPreview();super.onPause();}
 @Override protected void onDestroy(){ready=false;if(drawer!=null)drawer.destroy();resetAnimation();dashboard.destroy();web=null;refreshWakePrompt=null;if(promptImport!=null)promptImport.cancel();stopPromptPreview();super.onDestroy();}
}
