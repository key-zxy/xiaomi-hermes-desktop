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

 private static final int PICK_WAKE_RESPONSE=171,PICK_HOME=172;
 private LinearLayout tabStrip;
 private DesktopPagePlan devicePlan;
 private DesktopPagesEditor deviceEditor;
 private DeviceMcpClient deviceMcp;
 private static final String DEVICE_BRIGHTNESS="device_window_brightness";
 private int activeRenderer=PageRoute.NONE;
 private final java.util.Map<Integer,DevicePageHost> deviceHosts=new java.util.HashMap<>();
 private Runnable flushDeviceConnection;
 private int edgeLeft,edgeRight,edgeTop,edgeBottom,keyboard;
 private TextView homeStatus;
 private boolean pendingVoiceTap;
 private boolean speaker(){return DeviceProfile.isSpeakerMode(this);}
 private boolean configured(){return new File(getFilesDir(),"service-config.json").isFile();}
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
 void restoreFace(){
  if(!ready)return;
  if(VoiceService.prefs(this).getBoolean("mute",false))FaceBus.mute(true);
  else if(!configured()){if(speaker())FaceBus.local("setup");else web.state("standby","");}
  else if(!VoiceService.permitted(this)){if(speaker())FaceBus.local("permission");else web.state("standby","");}
  else event("ui",FaceBus.state,FaceBus.text,0);
 }
 private void activateFace(){
  if(!resumed||route==null||route.current!=PageRoute.FACE||pageChanging||drawerOpen())return;
  if(VoiceService.stopOnFaceTap(this)){pendingVoiceTap=false;return;}
  if(VoiceService.prefs(this).getBoolean("mute",false)){
   if(!speaker())Toast.makeText(this,"麦克风已静音，可在设置中开启",Toast.LENGTH_SHORT).show();
   return;
  }
  if(!configured()){settings();return;}
  if(!speaker()&&!getPackageManager().hasSystemFeature(PackageManager.FEATURE_MICROPHONE)){
   Toast.makeText(this,"这台设备没有可用麦克风，桌面仍可正常使用",Toast.LENGTH_SHORT).show();return;
  }
  if(!VoiceService.permitted(this)){pendingVoiceTap=!speaker();permit();return;}
  if(speaker())VoiceService.control("wake");else{pendingVoiceTap=true;maybeTap();}
 }
 private void maybeTap(){
  if(!pendingVoiceTap||!resumed||!hasWindowFocus()||route==null||route.current!=PageRoute.FACE||!VoiceService.permitted(this))return;
  pendingVoiceTap=false;
  if(!VoiceService.tap(this))Toast.makeText(this,"暂时无法开始语音，请再轻触一次",Toast.LENGTH_SHORT).show();
 }
 void immersive(){
  if(speaker()){getWindow().getDecorView().setSystemUiVisibility(5894);return;}
  // DeviceWindow.getInsetsController dereferences mDecor. A cold launch can reach
  // here before mDecor exists, so use the attached content view's controller.
  if(!ready)return;
  View content=findViewById(android.R.id.content);
  if(content==null||!content.isAttachedToWindow())return;
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController c=content.getWindowInsetsController();
   if(c!=null){
    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    c.hide(WindowInsets.Type.systemBars());
   }
  }else getWindow().getDecorView().setSystemUiVisibility(5894);
 }
 @Override public void onCreate(Bundle s){super.onCreate(s);
 if(speaker()){getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);immersive();}
 else{
  getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
  getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
  if(Build.VERSION.SDK_INT>=28){
   WindowManager.LayoutParams wp=getWindow().getAttributes();
   wp.layoutInDisplayCutoutMode=Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
   getWindow().setAttributes(wp);
  }
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
 }
 web=new EyesView(this);ready=true;web.setContentDescription("小赫桌面。轻触对话或打断，左滑看时钟，长按打开设置，在小赫页面上滑打开应用。");
 deck=new FrameLayout(this);deck.setBackgroundColor(BG);
 route=new PageRoute(PageRoute.startupPage(VoiceService.prefs(this).getInt("start_page",2)));
 if(!speaker()){
  devicePlan=DesktopPageStore.read(VoiceService.prefs(this));deviceMcp=new DeviceMcpClient(this);
  route.replace(devicePlan.order());route.manual(devicePlan.start);
 }
 if(s!=null&&s.getLong("voice_process",0)==FaceBus.PROCESS_ID)route.restore(s.getInt("shown_page",route.current),s.getInt("voice_origin",PageRoute.NONE),s.getLong("voice_session",0));
 dashboard=new Dashboard(this,main,this::manualPage);
 facePage=new FrameLayout(this);
 FrameLayout.LayoutParams faceArea=new FrameLayout.LayoutParams(-1,-1);if(!speaker())faceArea.bottomMargin=dp(16);
 facePage.addView(web,faceArea);
 if(speaker()){
  FrameLayout grip=new FrameLayout(this);grip.setContentDescription("打开应用列表");grip.setFocusable(true);
  View dash=new View(this);dash.setBackground(surface(0xff483b36,2));
  grip.addView(dash,new FrameLayout.LayoutParams(dp(34),dp(3),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
  FrameLayout.LayoutParams handle=new FrameLayout.LayoutParams(dp(92),dp(31),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);handle.bottomMargin=dp(8);
  facePage.addView(grip,handle);grip.setOnClickListener(v->showDrawer());
 }
 FrameLayout screen=new FrameLayout(this);screen.setBackgroundColor(BG);
 screen.addView(deck,new FrameLayout.LayoutParams(-1,-1));
 rim=new ConversationRimView(this);screen.addView(rim,new FrameLayout.LayoutParams(-1,-1));
 if(!speaker()){
  tabStrip=new LinearLayout(this);tabStrip.setGravity(Gravity.CENTER);
  tabStrip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  FrameLayout.LayoutParams strip=new FrameLayout.LayoutParams(-2,dp(16),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
  screen.addView(tabStrip,strip);
  screen.setOnApplyWindowInsetsListener((v,insets)->{
   DisplayCutout cutout=Build.VERSION.SDK_INT>=28?insets.getDisplayCutout():null;
   edgeLeft=cutout==null?0:cutout.getSafeInsetLeft();
   edgeTop=cutout==null?0:cutout.getSafeInsetTop();
   edgeRight=cutout==null?0:cutout.getSafeInsetRight();
   edgeBottom=cutout==null?0:cutout.getSafeInsetBottom();
   keyboard=Build.VERSION.SDK_INT>=30?insets.getInsets(WindowInsets.Type.ime()).bottom:0;
   applyDeviceInsets();
   return Build.VERSION.SDK_INT>=30?WindowInsets.CONSUMED:insets.consumeSystemWindowInsets();
  });
 }
 setContentView(screen);renderPage(false);
 if(!speaker())screen.post(()->{if(!isFinishing()&&!isDestroyed()&&hasWindowFocus())immersive();});
 int slop=ViewConfiguration.get(this).getScaledTouchSlop();
 swipe=new SwipeRoute(slop,dp(56));drawerPull=new DrawerGesture(slop,dp(42));
 getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

 gestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
 public boolean onDown(MotionEvent e){return true;}public void onLongPress(MotionEvent e){web.performLongClick();}
 public boolean onSingleTapUp(MotionEvent e){return web.performClick();}});
 web.setFocusable(true);web.setOnClickListener(v->activateFace());web.setOnLongClickListener(v->{settings();return true;});
 web.setOnTouchListener((v,e)->{if(route.current==PageRoute.FACE&&!drawerOpen())gestures.onTouchEvent(e);return true;});
 }
 private void applyDeviceInsets(){
  if(tabStrip==null)return;
  // Only interactive content dodges the camera hole and IME. The artwork and rim stay full bleed.
  for(int i=0;i<deck.getChildCount();i++){
   View child=deck.getChildAt(i);
   if(child==facePage)continue;
   FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)child.getLayoutParams();
   int bottom=keyboard>0?Math.max(keyboard,edgeBottom):edgeBottom+(child==drawer?0:dp(16));
   if(lp.leftMargin!=edgeLeft||lp.rightMargin!=edgeRight||lp.topMargin!=edgeTop||lp.bottomMargin!=bottom){
    lp.setMargins(edgeLeft,edgeTop,edgeRight,bottom);child.setLayoutParams(lp);
   }
  }
  FrameLayout.LayoutParams strip=(FrameLayout.LayoutParams)tabStrip.getLayoutParams();
  if(strip.bottomMargin!=edgeBottom){strip.bottomMargin=edgeBottom;tabStrip.setLayoutParams(strip);}
  tabStrip.setVisibility(keyboard>0||drawerOpen()?View.GONE:View.VISIBLE);
 }
 private void markTab(){
  if(tabStrip==null)return;
  tabStrip.removeAllViews();
  for(int id:route.order()){
   View dot=new View(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(id==shown?13:5),dp(4));
   lp.setMargins(dp(3),0,dp(3),0);dot.setBackground(surface(id==shown?ACCENT:0xff55453e,3));tabStrip.addView(dot,lp);
  }
 }
 private boolean drawerOpen(){return drawer!=null&&drawer.isOpen();}
 private void showDrawer(){
  if(route.current!=PageRoute.FACE||pageChanging||drawerOpen())return;
  if(drawer==null){drawer=new AppDrawer(this,main,()->hideDrawer(true));deck.addView(drawer,new FrameLayout.LayoutParams(-1,-1));}
  facePage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  swipe.cancel();drawerPull.cancel();web.running(false);drawer.reveal();applyDeviceInsets();if(!speaker())VoiceService.sync(this);
 }
 private void hideDrawer(boolean animate){
  if(!drawerOpen())return;
  drawer.hide(animate);applyDeviceInsets();facePage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
  if(drawerPull!=null)drawerPull.cancel();if(web!=null)web.running(resumed&&shown==PageRoute.FACE);if(!speaker())VoiceService.sync(this);
 }
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private boolean isEditingAt(View v,float x,float y){
  if(v.getVisibility()!=View.VISIBLE)return false;
  if(v instanceof EditText||DesktopPagesEditor.ORDER_STRIP.equals(v.getTag())){Rect r=new Rect();return v.getGlobalVisibleRect(r)&&r.contains((int)x,(int)y);}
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
    }else if(!swipeCaptured&&!apps&&swipe.move(e.getX(),e.getY(),route.neighbor(-1)!=PageRoute.NONE,route.neighbor(1)!=PageRoute.NONE)){
     drawerPull.cancel();cancelChildTouch(e);swipeCaptured=true;
    }
    if(swipeCaptured)return true;break;
   case MotionEvent.ACTION_UP:{
    int vertical=drawerPull.up(e.getX(),e.getY());
    if(vertical!=DrawerGesture.NONE){
     if(!swipeCaptured)cancelChildTouch(e);swipeCaptured=false;swipe.cancel();
     if(vertical==DrawerGesture.OPEN)showDrawer();else hideDrawer(true);return true;
    }
    int direction=swipe.up(e.getX(),e.getY(),route.neighbor(-1)!=PageRoute.NONE,route.neighbor(1)!=PageRoute.NONE);
    if(direction!=SwipeRoute.NONE){if(!swipeCaptured)cancelChildTouch(e);swipeCaptured=false;manualPage(route.neighbor(-direction));return true;}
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
 private void manualPage(int page){if(page!=PageRoute.FACE)pendingVoiceTap=false;route.manual(page);renderPage(true);}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);
  if(!speaker()&&route!=null&&Intent.ACTION_MAIN.equals(intent.getAction())&&intent.hasCategory(Intent.CATEGORY_HOME)){
   hideDrawer(false);int home=FaceBus.activeVoice!=0?PageRoute.FACE:devicePlan.start;
   manualPage(home);
  }
 }

 private View pageView(int id){
  if(id==PageRoute.FACE)return facePage;
  if(id==PageRoute.CONFIG){
   if(configPage==null)configPage=createConfigPage();
   return configPage;
  }
  if(!speaker()){
   DevicePageHost host=deviceHosts.get(id);
   if(host==null){host=new DevicePageHost(this,main,devicePlan.get(id));deviceHosts.put(id,host);}
   return host.view;
  }
  if(id==PageRoute.DEVICE)return dashboard.device();
  if(id==PageRoute.CLOCK)return dashboard.clock();
  if(configPage==null)configPage=createConfigPage();
  return configPage;
 }
 private void showRenderer(int next){
  if(speaker()){dashboard.show(next);return;}
  if(activeRenderer==next)return;
  DevicePageHost former=deviceHosts.get(activeRenderer);if(former!=null)former.visible(false);
  activeRenderer=next;
  DevicePageHost active=deviceHosts.get(next);if(active!=null)active.visible(true);
 }
 private void disposeDevicePages(){
  for(DevicePageHost h:deviceHosts.values()){h.destroy();if(h.view.getParent()==deck)deck.removeView(h.view);}
  deviceHosts.clear();activeRenderer=PageRoute.NONE;
 }
 private void pagesEdited(){
  DesktopPageStore.save(VoiceService.prefs(this),devicePlan);
  route.replace(devicePlan.order());
  if(shown!=PageRoute.FACE&&shown!=PageRoute.CONFIG){
   resetAnimation();disposeDevicePages();visiblePage=null;shown=PageRoute.NONE;renderPage(false);
  }else{disposeDevicePages();markTab();}
 }
 boolean deviceMcpVisible(){return !speaker()&&resumed&&ready&&!isFinishing()&&!isDestroyed();}
 boolean deviceVoiceFrontmost(){
  return deviceMcpVisible()&&hasWindowFocus()&&route!=null&&!drawerOpen()
      &&SpeakerMicProfile.wakePage(DeviceProfile.hardwareCaptureProfile(),route.current);
 }
 private void syncDeviceMcp(){if(deviceMcp!=null)deviceMcp.sync();}
 private void deviceBrightness(){
  int value=VoiceService.prefs(this).getInt(DEVICE_BRIGHTNESS,-1);
  WindowManager.LayoutParams attrs=getWindow().getAttributes();
  attrs.screenBrightness=value<0?WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE:value/100f;
  getWindow().setAttributes(attrs);
 }
 private JSONObject readMcpSettings()throws JSONException{
  SharedPreferences p=VoiceService.prefs(this);
  int brightness=p.getInt(DEVICE_BRIGHTNESS,-1);
  android.media.AudioManager audio=getSystemService(android.media.AudioManager.class);
  int max=audio!=null?audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC):0;
  int media=max>0?Math.round(100f*audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)/max):-1;
  return new JSONObject().put("window_brightness_percent",brightness<0?JSONObject.NULL:brightness)
   .put("media_volume_percent",media<0?JSONObject.NULL:media).put("microphone_muted",p.getBoolean("mute",false))
   .put("play_wake_response",p.getBoolean("play_wake_response",true)).put("wake_audio_configured",WakePrompt.configured(this))
   .put("conversation_active",FaceBus.activeVoice!=0).put("startup_page_id",devicePlan.start);
 }
 JSONObject deviceMcpRequest(JSONObject request)throws JSONException{
  String op=request.optString("op","");
  JSONObject args=request.optJSONObject("args");if(args==null)throw DevicePageCommands.invalid("invalid_args");
  if("ping".equals(op)){DevicePageCommands.fields(args);return new JSONObject();}
  if(DevicePageCommands.accepts(op)){
   JSONObject result=DevicePageCommands.mutate(devicePlan,op,args);
   if(!"list_pages".equals(op)){pagesEdited();if(deviceEditor!=null)deviceEditor.refresh();}
   return result;
  }
  if("list_weather_cities".equals(op)){DevicePageCommands.fields(args);return new JSONObject().put("cities",new JSONArray(java.util.Arrays.asList(Weather.CITIES)));}
  if("get_settings".equals(op)){DevicePageCommands.fields(args);return readMcpSettings();}
  if("end_conversation".equals(op)){
   DevicePageCommands.fields(args);boolean active=FaceBus.activeVoice!=0;
   if(active)VoiceService.control("end");return new JSONObject().put("end_requested",active);
  }
  if("update_settings".equals(op)){
   DevicePageCommands.fields(args,"play_wake_response","window_brightness_percent","media_volume_percent");
   Boolean cue=args.has("play_wake_response")?DevicePageCommands.bool(args,"play_wake_response"):null;
   Integer bright=args.has("window_brightness_percent")?(args.isNull("window_brightness_percent")?-1:
      DevicePageCommands.integer(args,"window_brightness_percent",10,100)):null;
   Integer volume=args.has("media_volume_percent")?DevicePageCommands.integer(args,"media_volume_percent",0,100):null;
   if(volume!=null){
    android.media.AudioManager audio=getSystemService(android.media.AudioManager.class);
    if(audio==null||audio.isVolumeFixed())throw DevicePageCommands.invalid("volume_unavailable");
    int max=audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
    audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,Math.round(volume*max/100f),0);
   }
   SharedPreferences.Editor edits=VoiceService.prefs(this).edit();
   if(cue!=null)edits.putBoolean("play_wake_response",cue);
   if(bright!=null)edits.putInt(DEVICE_BRIGHTNESS,bright);
   edits.apply();if(bright!=null)deviceBrightness();
   if(refreshWakePrompt!=null)refreshWakePrompt.run();
   return readMcpSettings();
  }
  throw DevicePageCommands.invalid("unknown_op");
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
  if(before==PageRoute.CONFIG){if(flushDeviceConnection!=null)flushDeviceConnection.run();hideKeyboard();stopPromptPreview();if(refreshWakePrompt!=null)refreshWakePrompt.run();}
  View from=visiblePage,to=pageView(route.current);
  if(to.getParent()==null)deck.addView(to,new FrameLayout.LayoutParams(-1,-1));
  to.bringToFront();to.setVisibility(View.VISIBLE);to.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
  shown=route.current;visiblePage=to;markTab();applyDeviceInsets();
  if(shown==PageRoute.CONFIG&&refreshWakePrompt!=null)refreshWakePrompt.run();
  if(shown==PageRoute.FACE)restoreFace();
  web.running(resumed&&shown==PageRoute.FACE);
  if(resumed){showRenderer(shown);if(!speaker())VoiceService.sync(this);}
  if(from==null)return;
  from.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  float width=deck.getWidth();
  if(!animate||width<1){from.setVisibility(View.GONE);return;}
  pageChanging=true;leavingPage=from;
  int token=animation;
  float dir=route.index(shown)>route.index(before)?-1:1;
  to.setTranslationX(-dir*width);
  from.animate().translationX(dir*width).setDuration(200).start();
  to.animate().translationX(0).setDuration(200).withEndAction(()->{
   if(token!=animation)return;
   from.setVisibility(View.GONE);from.setTranslationX(0);leavingPage=null;pageChanging=false;
  }).start();
 }

 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus){immersive();maybeTap();}if(!speaker())VoiceService.sync(this);}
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
  if(request==PICK_HOME){refreshHomeStatus();return;}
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
  autoCue.setMinHeight(dp(speaker()?42:36));autoCue.setChecked(VoiceService.prefs(this).getBoolean("play_wake_response",true));
  box.addView(autoCue);
  autoCue.setOnCheckedChangeListener((v,on)->VoiceService.prefs(this).edit().putBoolean("play_wake_response",on).apply());
  TextView info=label("",13,SUB);info.setPadding(0,dp(4),0,dp(8));box.addView(info);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);box.addView(row);
  Button pick=action("选择 MP3",false),preview=action("试听",false),remove=action("清除",false);
  for(Button b:new Button[]{pick,preview,remove}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(6);row.addView(b,lp);}
  refreshWakePrompt=()->{
   boolean enabled=WakePrompt.configured(this),busy=promptImport!=null;
   autoCue.setChecked(VoiceService.prefs(this).getBoolean("play_wake_response",true));
   info.setText((busy?"正在读取 MP3…":enabled?"回应音效 · 已设置":"回应音效 · 未设置")+"\n"+(speaker()?WakePrompt.SETTINGS_HINT:"本机 MP3，最长 1.2 秒。点小赫开始对话时播放。"));
   pick.setEnabled(!busy);preview.setEnabled(!busy&&enabled&&(speaker()?mic.isChecked():FaceBus.activeVoice==0)&&promptPreview==null);remove.setEnabled(!busy&&enabled);
   for(Button b:new Button[]{pick,preview,remove})b.setAlpha(b.isEnabled()?1f:.43f);
  };
  pick.setOnClickListener(v->{stopPromptPreview();pickWakeResponse();});
  preview.setOnClickListener(v->{
   if((speaker()&&!VoiceService.prefs(this).getBoolean("mute",false))||(!speaker()&&FaceBus.activeVoice!=0)||promptPreview!=null)return;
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
 @Override public void onRequestPermissionsResult(int req,String[] p,int[] results){super.onRequestPermissionsResult(req,p,results);if(req==170){
  if(speaker())VoiceService.sync(this);
  else if(!VoiceService.permitted(this)){pendingVoiceTap=false;Toast.makeText(this,"未获得麦克风权限，时钟和应用列表仍可用",Toast.LENGTH_SHORT).show();}
  restoreFace();if(!speaker())maybeTap();
 }}
 private String savedToken(File file){
  if(!file.isFile()||file.length()>4096)return "";
  byte[] b=new byte[(int)file.length()];try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(b);return new JSONObject(new String(b,"UTF-8")).optString("token","");}catch(Exception ignored){return "";}
 }
 void settings(){if(swipe!=null)swipe.cancel();if(drawerPull!=null)drawerPull.cancel();manualPage(PageRoute.CONFIG);}
 private GradientDrawable surface(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView label(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setTypeface(android.graphics.Typeface.create("sans-serif",0));v.setIncludeFontPadding(false);return v;}
 Button action(String title,boolean primary){
  Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);b.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x28ffffff),surface(primary?ACCENT:0xff2b2730,16),null));
  b.setMinHeight(dp(44));b.setPadding(dp(15),0,dp(15),0);return b;
 }
 private LinearLayout section(LinearLayout column,String title){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(11),dp(14),dp(10));box.setBackground(surface(SURFACE,16));
  LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,-2);row.bottomMargin=dp(11);column.addView(box,row);
  TextView heading=label(title,15,ACCENT);heading.setPadding(0,0,0,dp(4));box.addView(heading);return box;
 }
 void displayChoice(LinearLayout parent,String title,String[] values,int current,java.util.function.IntConsumer change){
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
  row.addView(label(title,14,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  int[] selected={current>=0&&current<values.length?current:0};Button option=action(values[selected[0]]+"  ▾",false);row.addView(option);
  option.setContentDescription(title+"："+values[selected[0]]);
  option.setOnClickListener(v->new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle(title)
   .setSingleChoiceItems(values,selected[0],(dialog,which)->{
    selected[0]=which;option.setText(values[which]+"  ▾");option.setContentDescription(title+"："+values[which]);change.accept(which);dialog.dismiss();
   }).setNegativeButton("取消",null).show());
 }
 private void refreshHomeStatus(){
  if(homeStatus==null)return;
  Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
  android.content.pm.ResolveInfo current=getPackageManager().resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);
  boolean ours=current!=null&&current.activityInfo!=null&&getPackageName().equals(current.activityInfo.packageName);
  if(Build.VERSION.SDK_INT>=29){android.app.role.RoleManager manager=getSystemService(android.app.role.RoleManager.class);
   if(manager!=null&&manager.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME))ours=manager.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
  }
  homeStatus.setText(ours?"当前为默认桌面":"可作为应用使用，也可设为默认桌面");
 }
 private void chooseHome(){
  if(Build.VERSION.SDK_INT>=29){
   android.app.role.RoleManager roles=getSystemService(android.app.role.RoleManager.class);
   if(roles!=null&&roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)&&!roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)){
    try{startActivityForResult(roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),PICK_HOME);return;}
    catch(ActivityNotFoundException|SecurityException ignored){}
   }
  }
  try{startActivityForResult(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS),PICK_HOME);}
  catch(ActivityNotFoundException|SecurityException denied){Toast.makeText(this,"请在系统设置的「默认应用 / 桌面」中选择小赫",Toast.LENGTH_LONG).show();}
 }
 private LinearLayout settingStack(){
  LinearLayout line=new LinearLayout(this);line.setOrientation(LinearLayout.VERTICAL);return line;
 }
 LinearLayout deviceCard(LinearLayout parent,String title,String eyebrow){
  GradientDrawable panel=surface(0xff1b1920,18);panel.setStroke(dp(1),0xff302a2c);
  LinearLayout card=settingStack();card.setPadding(dp(15),dp(11),dp(15),dp(11));card.setBackground(panel);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);parent.addView(card,lp);
  LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
  TextView name=label(title,16,TEXT);name.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
  head.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  TextView tag=label(eyebrow,10,ACCENT);tag.setPadding(dp(7),dp(4),dp(7),dp(4));tag.setBackground(surface(0xff312722,8));head.addView(tag);
  LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,-2);row.bottomMargin=dp(7);card.addView(head,row);
  return card;
 }
 private EditText deviceField(LinearLayout owner,String heading,String example,int input){
  TextView field=label(heading,11,SUB);
  LinearLayout.LayoutParams title=new LinearLayout.LayoutParams(-1,-2);title.topMargin=dp(5);title.bottomMargin=dp(4);owner.addView(field,title);
  EditText edit=new EditText(this);
  edit.setSingleLine();edit.setTextSize(13);edit.setTextColor(TEXT);edit.setHintTextColor(0xff948797);
  edit.setHint(example);edit.setInputType(input);edit.setSelectAllOnFocus(false);
  edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
  edit.setPadding(dp(9),0,dp(9),0);edit.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
  GradientDrawable bg=surface(0xff141218,9);bg.setStroke(dp(1),0xff35303a);edit.setBackground(bg);
  int id=View.generateViewId();edit.setId(id);field.setLabelFor(id);
  owner.addView(edit,new LinearLayout.LayoutParams(-1,dp(38)));return edit;
 }
 private View createDeviceSettings(){
  LinearLayout page=settingStack();page.setBackgroundColor(BG);page.setFocusableInTouchMode(true);page.setPadding(dp(20),dp(2),dp(20),0);
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
  page.addView(header,new LinearLayout.LayoutParams(-1,dp(52)));
  LinearLayout heading=settingStack();
  TextView title=label("桌面设置",22,TEXT);title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));heading.addView(title);
  heading.addView(label("连接、语音与页面组合",11,SUB));header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
  Button back=action("返回",false);back.setOnClickListener(v->manualPage(PageRoute.FACE));
  Button home=action("默认桌面",false);home.setOnClickListener(v->chooseHome());
  for(Button action:new Button[]{back,home}){
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(42));lp.leftMargin=dp(6);header.addView(action,lp);
  }
  LinearLayout body=new LinearLayout(this);body.setBaselineAligned(false);
  boolean wide=getResources().getConfiguration().screenWidthDp>=570;
  page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout main=settingStack(),side=settingStack();
  if(wide){
   ScrollView left=new ScrollView(this);FrameLayout right=new FrameLayout(this);
   left.setFillViewport(true);left.setVerticalScrollBarEnabled(true);left.setClipToPadding(true);
   left.setClipChildren(true);left.setClipToOutline(true);left.setOverScrollMode(View.OVER_SCROLL_NEVER);
   left.setScrollBarStyle(View.SCROLLBARS_INSIDE_INSET);right.setClipChildren(true);
   GradientDrawable frame=surface(0xff1b1920,18);frame.setStroke(dp(1),0xff302a2c);left.setBackground(frame);
   left.setPadding(dp(7),dp(7),dp(7),0);
   body.addView(left,new LinearLayout.LayoutParams(0,-1,1));
   LinearLayout.LayoutParams columns=new LinearLayout.LayoutParams(0,-1,1);columns.leftMargin=dp(10);body.addView(right,columns);
   left.addView(main,new ScrollView.LayoutParams(-1,-2));right.addView(side,new FrameLayout.LayoutParams(-1,-1));
  }else{
   ScrollView all=new ScrollView(this);body.addView(all,new LinearLayout.LayoutParams(-1,-1));LinearLayout pile=settingStack();
   all.addView(pile,new ScrollView.LayoutParams(-1,-2));pile.addView(main);pile.addView(side);
  }
  SharedPreferences preferences=VoiceService.prefs(this);
  LinearLayout network=deviceCard(main,"Hermes 连接","配对");
  File file=new File(getFilesDir(),"service-config.json");JSONObject initial=new JSONObject();
  if(file.isFile()&&file.length()<=4096){
   try(FileInputStream in=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] chunk=new byte[1024];int n;while((n=in.read(chunk))>0)out.write(chunk,0,n);
    initial=new JSONObject(new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
   }catch(Exception ignored){}
  }
  TextView state=label(initial.optString("host").isEmpty()?"未配置中继":"配置已生效",11,SUB);network.addView(state);
  LinearLayout addrRow=new LinearLayout(this);network.addView(addrRow,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout addr=settingStack(),portCol=settingStack();
  addrRow.addView(addr,new LinearLayout.LayoutParams(0,-2,1));
  LinearLayout.LayoutParams portLp=new LinearLayout.LayoutParams(dp(83),-2);portLp.leftMargin=dp(8);addrRow.addView(portCol,portLp);
  EditText host=deviceField(addr,"服务器地址","局域网 IPv4",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  EditText port=deviceField(portCol,"端口","18879",InputType.TYPE_CLASS_NUMBER);
  boolean alreadyPaired=!initial.optString("mcp_key","").isEmpty();
  LinearLayout pairing=settingStack();network.addView(pairing);
  EditText token=deviceField(pairing,"首次配对码","输入 Hermes 提供的配对码",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  Button replacePair=action("重新配对",false);
  LinearLayout.LayoutParams replaceParams=new LinearLayout.LayoutParams(-2,dp(36));replaceParams.topMargin=dp(5);
  network.addView(replacePair,replaceParams);
  pairing.setVisibility(alreadyPaired?View.GONE:View.VISIBLE);replacePair.setVisibility(alreadyPaired?View.VISIBLE:View.GONE);
  replacePair.setOnClickListener(v->{pairing.setVisibility(View.VISIBLE);replacePair.setVisibility(View.GONE);token.requestFocus();});
  host.setText(initial.optString("host",""));port.setText(Integer.toString(initial.optInt("port",18879)));
  TextView note=label("配对只做一次。以后只改地址或端口，不用重填配对码。",11,SUB);
  note.setPadding(0,dp(7),0,0);network.addView(note);
  LinearLayout voice=deviceCard(main,"语音","麦克风");
  Switch mic=new Switch(this);mic.setText("麦克风静音");mic.setTextColor(TEXT);mic.setMinHeight(dp(37));
  mic.setChecked(preferences.getBoolean("mute",false));voice.addView(mic);
  mic.setOnCheckedChangeListener((v,checked)->{if(checked!=preferences.getBoolean("mute",false))mute();});
  voice.addView(label("轻触小赫对话，离开后停止收音。",11,SUB));
  wakePromptSettings(voice,mic);
  deviceWakeCard(main,preferences);
  deviceEditor=new DesktopPagesEditor(this,side,devicePlan,this::pagesEdited);
  String legacyKey=preferences.getBoolean(DeviceMcpClient.ENABLED,false)?preferences.getString(DeviceMcpClient.KEY,""):"";
  String[] active={initial.optString("host",""),Integer.toString(initial.optInt("port",18879)),initial.optString("token",""),initial.optString("mcp_key",legacyKey)};
  Runnable apply=()->{
   String entered=token.getText().toString();
   DevicePairing pair=DevicePairing.resolve(entered,active[2],active[3]);
   DeviceConnectionDraft checked=pair==null?null:DeviceConnectionDraft.checked(host.getText().toString(),port.getText().toString(),pair.voice,"");
   if(checked==null){state.setText(active[0].isEmpty()?"填齐地址、端口和配对码后生效":"填写完整配置后生效 · 当前连接未变");return;}
   if(checked.host.equals(active[0])&&Integer.toString(checked.port).equals(active[1])&&checked.token.equals(active[2])&&pair.control.equals(active[3])){
    state.setText("配置已生效");return;
   }
   try{
    JSONObject j=new JSONObject().put("host",checked.host).put("port",checked.port).put("token",checked.token).put("mcp_key",pair.control).put("seconds",0).put("voice_interrupt",false);
    android.util.AtomicFile af=new android.util.AtomicFile(file);FileOutputStream o=af.startWrite();
    try{o.write(j.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));af.finishWrite(o);}catch(Exception error){af.failWrite(o);throw error;}
    active[0]=checked.host;active[1]=Integer.toString(checked.port);active[2]=checked.token;active[3]=pair.control;
    VoiceService.control("end");VoiceService.sync(this);FaceBus.local("standby");state.setText("配置已生效");
    if(!pair.control.isEmpty()&&!entered.trim().isEmpty()){
     hideKeyboard();pairing.setVisibility(View.GONE);replacePair.setVisibility(View.VISIBLE);
     token.setText("");
    }
    syncDeviceMcp();
   }catch(Exception error){state.setText("未能应用 · 当前配置未变");}
  };
  flushDeviceConnection=()->{mainHandler().removeCallbacks(apply);apply.run();};
  android.text.TextWatcher watcher=new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(android.text.Editable s){
    state.setText("正在编辑…");mainHandler().removeCallbacks(apply);mainHandler().postDelayed(apply,420);
   }
  };
  for(EditText field:new EditText[]{host,port,token})field.addTextChangedListener(watcher);
  return page;
 }
 private void deviceWakeCard(LinearLayout root,SharedPreferences prefs){
  LinearLayout card=deviceCard(root,"本地语音唤醒","仅前台");
  Switch wake=new Switch(this);wake.setText("启用自定义唤醒词");wake.setTextColor(TEXT);card.addView(wake);
  boolean supported=WakeSettings.isSupported(this);
  wake.setEnabled(supported);wake.setChecked(supported&&prefs.getBoolean("device_wake_enabled",false));
  TextView state=label(supported?(DeviceProfile.hardwareCaptureProfile()?"小赫、时间或设备页可唤醒；离开桌面后停止。":"小赫页可见时才会监听。离开即停止。"):"此安装包或设备没有本地唤醒模型，仍可点按对话。",11,SUB);
  card.addView(state);
  if(!supported)return;
  EditText phrase=deviceField(card,"唤醒词","小赫小赫",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  phrase.setText(prefs.getString("device_wake_phrase",WakeSettings.DEFAULT_PHRASE));
  EditText pinyin=deviceField(card,"拼音覆盖（可选）","如 xiao3 he4 xiao3 he4",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  pinyin.setText(prefs.getString("device_wake_pinyin",""));
  Runnable accept=()->{
   String words=phrase.getText().toString().trim(),override=pinyin.getText().toString().trim();
   try{
    WakeSettings.validate(this,words,override);
    prefs.edit().putString("device_wake_phrase",words).putString("device_wake_pinyin",override).apply();
    state.setText("唤醒词已更新。完成 Hermes 配对并授权麦克风后可用。");VoiceService.sync(this);
   }catch(IllegalArgumentException unsupported){
    state.setText("唤醒词或拼音无效，保留上一条。");
   }catch(IOException unavailable){
    state.setText("本地模型暂不可用，仍可点按对话。");
   }
  };
  android.text.TextWatcher watcher=new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence t,int start,int count,int after){}
   public void onTextChanged(CharSequence t,int start,int before,int count){}
   public void afterTextChanged(android.text.Editable edited){
    main.removeCallbacks(accept);main.postDelayed(accept,350);
   }
  };
  phrase.addTextChangedListener(watcher);pinyin.addTextChangedListener(watcher);
  phrase.setOnFocusChangeListener((v,focus)->{if(!focus){main.removeCallbacks(accept);accept.run();}});
  pinyin.setOnFocusChangeListener((v,focus)->{if(!focus){main.removeCallbacks(accept);accept.run();}});
  wake.setOnCheckedChangeListener((v,on)->{
   prefs.edit().putBoolean("device_wake_enabled",on).apply();
   state.setText(on?"已启用。完成 Hermes 配对并授权麦克风后，在小赫页监听。":"已关闭，仍可点按对话。");
   if(on&&!VoiceService.permitted(this))permit();
   VoiceService.sync(this);
  });
 }
 private Handler mainHandler(){return main;}
 private View createConfigPage(){
  if(!speaker())return createDeviceSettings();
  LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setBackgroundColor(BG);
  page.setFocusableInTouchMode(true);page.setPadding(dp(22),dp(speaker()?8:2),dp(22),dp(speaker()?8:2));
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);page.addView(header,new LinearLayout.LayoutParams(-1,-2));
  TextView title=label("桌面设置",24,TEXT);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  Button back=action("‹  小赫",false);header.addView(back);back.setOnClickListener(v->manualPage(PageRoute.FACE));
  if(speaker()){TextView tip=label("右滑查看设备",12,SUB);tip.setPadding(0,dp(3),0,dp(8));page.addView(tip);}
  ScrollView sv=new ScrollView(this);sv.setFillViewport(false);sv.setClipToPadding(false);page.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,dp(2),0,dp(6));sv.addView(body);
  LinearLayout display=section(body,"主页与天气");
  SharedPreferences preferences=VoiceService.prefs(this);
  if(!speaker()){
   homeStatus=label("",13,SUB);display.addView(homeStatus);refreshHomeStatus();
   Button choose=action("默认桌面",false);
   LinearLayout.LayoutParams pick=new LinearLayout.LayoutParams(-2,-2);pick.leftMargin=dp(4);header.addView(choose,pick);choose.setOnClickListener(v->chooseHome());
  }
  displayChoice(display,"初始显示",new String[]{"小赫","时钟与天气","设备"},PageRoute.startupPage(preferences.getInt("start_page",2)),index->preferences.edit().putInt("start_page",PageRoute.startupPreference(index)).apply());
  displayChoice(display,"天气城市",Weather.CITIES,Weather.city(preferences.getInt(Weather.CITY,0)),index->{
   preferences.edit().putInt(Weather.CITY,index).apply();dashboard.changedWeather();
  });
  TextView displayHint=label("选择城市后，仅向 Open-Meteo 发送该城市的坐标查询天气，不使用定位。",11,SUB);displayHint.setPadding(0,dp(5),0,0);display.addView(displayHint);
  LinearLayout audio=section(body,"语音");
  Switch mic=new Switch(this);mic.setText("麦克风静音");mic.setTextColor(TEXT);mic.setMinHeight(dp(42));mic.setChecked(VoiceService.prefs(this).getBoolean("mute",false));audio.addView(mic);
  mic.setOnCheckedChangeListener((view,checked)->{stopPromptPreview();if(checked!=VoiceService.prefs(this).getBoolean("mute",false))mute();if(refreshWakePrompt!=null)refreshWakePrompt.run();});
  if(speaker())wakePromptSettings(audio,mic);
  else audio.addView(label("轻触小赫开始对话。离开应用后停止收音，不在后台监听唤醒词。",13,SUB));
  if(speaker()){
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
  }
  LinearLayout box=section(body,"Hermes 连接");
  if(!speaker()&&!configured()){body.removeView(box);body.addView(box,0);}
 EditText host=new EditText(this),port=new EditText(this),token=new EditText(this);host.setSingleLine();port.setSingleLine();token.setSingleLine();
 host.setHint("Hermes 局域网 IPv4");port.setHint("端口");port.setInputType(InputType.TYPE_CLASS_NUMBER);token.setHint("设备令牌 · 64 位十六进制");token.setInputType(129);
 File file=new File(getFilesDir(),"service-config.json");JSONObject old=new JSONObject();try{byte[]b=new byte[(int)Math.min(4096,file.length())];try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(b);}old=new JSONObject(new String(b,"UTF-8"));}catch(Exception ignored){}
 host.setText(old.optString("host",""));port.setText(""+old.optInt("port",speaker()?18878:18879));final String saved=old.optString("token","");if(!saved.isEmpty())token.setHint("留空保留现有令牌");
  LinearLayout connectionFields=box;
  if(!speaker()){connectionFields=new LinearLayout(this);box.addView(connectionFields,new LinearLayout.LayoutParams(-1,-2));}
  for(EditText field:new EditText[]{host,port,token}){
   field.setTextColor(TEXT);field.setHintTextColor(SUB);
   if(speaker())connectionFields.addView(field);
   else{field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,field==port?1:2.4f);lp.rightMargin=dp(6);connectionFields.addView(field,lp);}
  }
  CheckBox barge=new CheckBox(this);barge.setTextColor(TEXT);barge.setText("播放时喊“小赫小赫”打断");barge.setChecked(old.optBoolean("voice_interrupt",true));if(speaker())box.addView(barge);
  TextView hint=label(speaker()?"只连接可信家庭局域网。麦克风和唤醒回应的改动即时生效；连接信息需保存。":"填写手机转接服务的局域网地址及本机专用令牌，默认端口 18879。保存不会打开麦克风。",12,SUB);hint.setPadding(0,dp(4),0,dp(8));box.addView(hint);
  Button save=action("保存连接",true);
  if(speaker()){
   LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);page.addView(footer,new LinearLayout.LayoutParams(-1,-2));
   footer.addView(save,new LinearLayout.LayoutParams(-2,-2));
  }else{
   LinearLayout.LayoutParams saveLp=new LinearLayout.LayoutParams(-2,-2);saveLp.leftMargin=dp(4);header.addView(save,saveLp);
  }
  save.setOnClickListener(v->{try{String h=host.getText().toString().trim(),key=token.getText().toString().trim();int n=Integer.parseInt(port.getText().toString().trim());if(key.isEmpty())key=savedToken(file);
 if(!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||!java.net.InetAddress.getByName(h).isSiteLocalAddress()||n<1||n>65535||!key.matches("[0-9a-fA-F]{64}"))throw new IllegalArgumentException();
 JSONObject j=new JSONObject().put("host",h).put("port",n).put("token",key.toLowerCase(java.util.Locale.ROOT)).put("seconds",0).put("voice_interrupt",barge.isChecked());android.util.AtomicFile af=new android.util.AtomicFile(file);FileOutputStream o=af.startWrite();try{o.write(j.toString().getBytes("UTF-8"));af.finishWrite(o);}catch(Exception err){af.failWrite(o);throw err;}
 token.setText("");token.setHint("留空保留现有令牌");hideKeyboard();
   if(speaker()){RemoteControl.reset(this);VoiceService.control("end");if(!VoiceService.permitted(this))permit();else{VoiceService.sync(this);FaceBus.local("standby");}}
   else{VoiceService.control("end");VoiceService.sync(this);FaceBus.local("standby");manualPage(PageRoute.FACE);}
   Toast.makeText(this,"连接设置已保存",Toast.LENGTH_SHORT).show();
  }catch(Exception err){Toast.makeText(this,"请检查内网 IP、端口和设备令牌",Toast.LENGTH_SHORT).show();}});
  if(!speaker()&&getResources().getConfiguration().screenWidthDp>=680){
   body.removeView(box);body.removeView(display);body.removeView(audio);
   LinearLayout columns=new LinearLayout(this);columns.setGravity(Gravity.TOP);
   body.addView(columns,new LinearLayout.LayoutParams(-1,-2));
   LinearLayout left=new LinearLayout(this),right=new LinearLayout(this);
   left.setOrientation(1);right.setOrientation(1);
   columns.addView(left,new LinearLayout.LayoutParams(0,-2,1));
   LinearLayout.LayoutParams other=new LinearLayout.LayoutParams(0,-2,1);other.leftMargin=dp(10);columns.addView(right,other);
   left.addView(box);right.addView(display);right.addView(audio);
  }
  return page;
 }
 void remoteWeatherChanged(){dashboard.changedWeather();}
 @Override protected void onResume(){super.onResume();if(speaker()){RemoteControl.applyBrightness(this);RemoteControl.sync(this);}refreshHomeStatus();resumed=true;FaceBus.target=this;syncVoiceRoute();web.running(shown==PageRoute.FACE&&!drawerOpen());showRenderer(shown);restoreFace();VoiceService.sync(this);if(!speaker()){deviceBrightness();syncDeviceMcp();maybeTap();}}
 @Override protected void onPause(){resumed=false;if(!speaker()){VoiceService.onUiHidden(this);if(deviceMcp!=null)deviceMcp.stop();}syncRim();if(FaceBus.target==this)FaceBus.target=null;web.running(false);showRenderer(PageRoute.NONE);if(flushDeviceConnection!=null)flushDeviceConnection.run();stopPromptPreview();super.onPause();}
 @Override protected void onStop(){if(!speaker())VoiceService.onUiHidden(this);super.onStop();}
 @Override protected void onDestroy(){ready=false;if(deviceMcp!=null)deviceMcp.stop();if(drawer!=null)drawer.destroy();resetAnimation();disposeDevicePages();if(dashboard!=null)dashboard.destroy();web=null;refreshWakePrompt=null;if(promptImport!=null)promptImport.cancel();stopPromptPreview();super.onDestroy();}
}
