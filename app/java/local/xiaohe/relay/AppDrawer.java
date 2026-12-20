package local.xiaohe.relay;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A native launcher panel. All package discovery stays on the device. */
final class AppDrawer extends FrameLayout {
 private static final int BG=0xff111115,TEXT=0xfff3e6d9,SUB=0xffbaaca0,DIM=0xff483b36;
 private final Activity owner;
 private final boolean speaker;
 private final Handler ui;
 private final Runnable close;
 private final ExecutorService loader=Executors.newSingleThreadExecutor();
 private final GridView grid;
 private final android.graphics.Rect listBounds=new android.graphics.Rect();
 private final TextView status,count;
 private final AppsAdapter adapter=new AppsAdapter();
 private List<App> apps=Collections.emptyList();
 private boolean open,loading,destroyed;
 private int animation;
 private static final class App {
  final ComponentName target;
  final String label;
  final Drawable icon;
  App(ComponentName target,String label,Drawable icon){this.target=target;this.label=label;this.icon=icon;}
 }
 AppDrawer(Activity owner,Handler ui,Runnable close){
  super(owner);this.owner=owner;this.speaker=DeviceProfile.isSpeakerMode(owner);this.ui=ui;this.close=close;setBackgroundColor(BG);setClickable(true);
  LinearLayout stack=new LinearLayout(owner);stack.setOrientation(LinearLayout.VERTICAL);stack.setPadding(dp(21),0,dp(21),dp(10));
  addView(stack,new LayoutParams(-1,-1));
  FrameLayout pull=new FrameLayout(owner);pull.setFocusable(true);pull.setContentDescription("收起应用列表");
  View dash=new View(owner);dash.setBackground(shape(DIM,2));
  pull.addView(dash,new LayoutParams(dp(37),dp(3),Gravity.CENTER));
  stack.addView(pull,new LinearLayout.LayoutParams(-1,dp(speaker?31:48)));pull.setOnClickListener(v->close.run());
  LinearLayout head=new LinearLayout(owner);head.setGravity(Gravity.CENTER_VERTICAL);
  TextView title=label("应用",25,TEXT,"sans-serif-medium");head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  count=label("",12,SUB,"sans-serif");head.addView(count);
  stack.addView(head,new LinearLayout.LayoutParams(-1,dp(39)));
  FrameLayout body=new FrameLayout(owner);stack.addView(body,new LinearLayout.LayoutParams(-1,0,1));
  grid=new GridView(owner);grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(dp(speaker?90:74));
  grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setGravity(Gravity.CENTER);
  grid.setHorizontalSpacing(dp(4));grid.setVerticalSpacing(dp(5));grid.setPadding(0,dp(7),0,dp(4));grid.setClipToPadding(false);
  grid.setAdapter(adapter);grid.setOnItemClickListener((parent,v,pos,id)->{if(open&&pos>=0&&pos<apps.size())launch(apps.get(pos));});
  body.addView(grid,new LayoutParams(-1,-1));
  status=label("正在读取应用…",14,SUB,"sans-serif");status.setGravity(Gravity.CENTER);
  body.addView(status,new LayoutParams(-1,-1));
  setVisibility(GONE);
 }
 private int dp(float n){return Math.round(owner.getResources().getDisplayMetrics().density*n);}
 private TextView label(String title,float size,int color,String family){
  TextView t=new TextView(owner);t.setText(title);t.setTextSize(size);t.setTextColor(color);
  t.setTypeface(Typeface.create(family,Typeface.NORMAL));t.setIncludeFontPadding(false);return t;
 }
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 void reveal(){
  if(destroyed||open)return;
  open=true;animation++;animate().cancel();setTranslationY(dp(42));setAlpha(0);setVisibility(VISIBLE);bringToFront();
  animate().translationY(0).alpha(1).setDuration(180).start();
  if(!loading){
   loading=true;if(apps.isEmpty()){status.setText("正在读取应用…");status.setVisibility(VISIBLE);}
   loader.execute(()->{
    List<App> result=Collections.emptyList();boolean failed=false;
    try{result=discover();}catch(RuntimeException ignored){failed=true;}
    List<App> published=result;boolean error=failed;
    ui.post(()->{
     if(destroyed)return;loading=false;
     if(!error){apps=published;adapter.notifyDataSetChanged();}
     count.setText(apps.isEmpty()?"":apps.size()+" 个");
     status.setVisibility(apps.isEmpty()?VISIBLE:GONE);status.setText(error?"暂时无法读取应用":"没有可启动的应用");
    });
   });
  }
 }
 void hide(boolean animated){
  if(!open)return;open=false;int token=++animation;animate().cancel();
  if(animated){animate().translationY(dp(38)).alpha(0).setDuration(150).withEndAction(()->{if(animation==token)setVisibility(GONE);}).start();}
  else{setVisibility(GONE);setTranslationY(0);setAlpha(1);}
 }
 boolean isOpen(){return open;}
 boolean canDismissFrom(float rawX,float rawY){
  // Evaluate once on ACTION_DOWN; reaching top mid-drag must not turn a list scroll into dismissal.
  return !grid.canScrollVertically(-1)||!grid.getGlobalVisibleRect(listBounds)||!listBounds.contains((int)rawX,(int)rawY);
 }
 void destroy(){destroyed=true;animation++;animate().cancel();loader.shutdownNow();}
 private List<App> discover(){
  PackageManager pm=owner.getPackageManager();Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  List<ResolveInfo> matches=pm.queryIntentActivities(query,0);
  List<DrawerCatalog.Item<ResolveInfo>> items=new ArrayList<>();
  for(ResolveInfo info:matches){
   ActivityInfo a=info.activityInfo;
   if(a==null||!a.enabled||!a.exported||a.applicationInfo==null||!a.applicationInfo.enabled
       ||(a.applicationInfo.flags&ApplicationInfo.FLAG_SUSPENDED)!=0)continue;
   CharSequence text=pm.getApplicationLabel(a.applicationInfo);
   items.add(new DrawerCatalog.Item<>(a.packageName,a.name,text==null?null:text.toString(),info));
  }
  Locale locale=owner.getResources().getConfiguration().getLocales().get(0);
  List<App> result=new ArrayList<>();
  for(DrawerCatalog.Item<ResolveInfo> item:DrawerCatalog.order(items,owner.getPackageName(),locale)){
   Drawable icon;try{icon=item.value.loadIcon(pm);}catch(RuntimeException ignored){icon=null;}
   result.add(new App(new ComponentName(item.pkg,item.clazz),item.label,icon));
  }
  return result;
 }
 private void launch(App app){
  Intent intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.target)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
  try{owner.startActivity(intent);close.run();}
  catch(RuntimeException denied){Toast.makeText(owner,"暂时无法打开这个应用",Toast.LENGTH_SHORT).show();}
 }
 private final class AppsAdapter extends BaseAdapter {
  public int getCount(){return apps.size();}
  public App getItem(int position){return apps.get(position);}
  public long getItemId(int position){return position;}
  public View getView(int position,View convert,ViewGroup parent){
   Tile tile=convert instanceof Tile?(Tile)convert:new Tile();
   App item=getItem(position);tile.icon.setImageDrawable(item.icon);tile.title.setText(item.label);
   tile.setContentDescription(item.label);return tile;
  }
 }
 private final class Tile extends LinearLayout {
  final ImageView icon;
  final TextView title;
  Tile(){
   super(owner);setOrientation(VERTICAL);setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);setPadding(dp(2),dp(5),dp(2),0);
   setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,dp(speaker?78:94)));
   icon=new ImageView(owner);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   addView(icon,new LinearLayout.LayoutParams(dp(speaker?41:46),dp(speaker?41:46)));
   title=label("",speaker?12:13,TEXT,"sans-serif");title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);title.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
   LinearLayout.LayoutParams textLp=new LinearLayout.LayoutParams(-1,0,1);textLp.topMargin=dp(6);addView(title,textLp);
  }
 }
}
