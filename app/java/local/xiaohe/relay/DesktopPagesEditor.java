package local.xiaohe.relay;

import android.app.AlertDialog;
import android.content.ClipData;
import android.graphics.drawable.GradientDrawable;
import android.view.DragEvent;
import android.widget.HorizontalScrollView;
import android.text.InputFilter;
import android.util.SparseIntArray;
import android.widget.ScrollView;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Edits only extension pages; the fixed face and settings are never editable entries. */
final class DesktopPagesEditor {
 private final FaceActivity ui;
 private final DesktopPagePlan plan;
 private final Runnable changed;
 private final LinearLayout root;
 static final String ORDER_STRIP="xiaohe.page.order";
 private int selected=PageRoute.NONE;
 private HorizontalScrollView rail;
 private View activeTab;
 private ScrollView detailScroll;
 private int detailPage=PageRoute.NONE;
 private final SparseIntArray detailPositions=new SparseIntArray();
 DesktopPagesEditor(FaceActivity ui,LinearLayout root,DesktopPagePlan plan,Runnable changed){
  this.ui=ui;this.root=root;this.plan=plan;this.changed=changed;
  if(!plan.pages.isEmpty())selected=plan.pages.get(0).id;
  paint();
 }
 void refresh(){if(plan.get(selected)==null)selected=plan.pages.isEmpty()?PageRoute.NONE:plan.pages.get(0).id;paint();}
 private void apply(){changed.run();}
 private void repaint(){apply();paint();}
 private void paint(){
  if(detailScroll!=null)detailPositions.put(detailPage,detailScroll.getScrollY());
  detailScroll=null;
  root.removeAllViews();
  LinearLayout card=ui.deviceCard(root,"页面设置","页面组合");
  boolean wide=ui.getResources().getConfiguration().screenWidthDp>=570;
  LinearLayout.LayoutParams pane=(LinearLayout.LayoutParams)card.getLayoutParams();
  pane.height=wide?-1:ui.dp(355);pane.bottomMargin=0;card.setLayoutParams(pane);
  card.setClipToOutline(true);card.setClipChildren(true);card.setClipToPadding(true);
  LinearLayout bar=new LinearLayout(ui);bar.setGravity(Gravity.CENTER_VERTICAL);
  TextView hint=ui.label("长按页签拖动排序",11,Dashboard.SUB);
  bar.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
  Button add=ui.action("＋ 添加页",false);add.setEnabled(plan.pages.size()<DesktopPagePlan.LIMIT);
  LinearLayout.LayoutParams addLp=new LinearLayout.LayoutParams(-2,ui.dp(44));addLp.setMarginStart(ui.dp(8));
  bar.addView(add,addLp);add.setOnClickListener(v->addPage());
  LinearLayout.LayoutParams barLp=new LinearLayout.LayoutParams(-1,-2);barLp.bottomMargin=ui.dp(6);
  card.addView(bar,barLp);
  rail=new HorizontalScrollView(ui);
  rail.setTag(ORDER_STRIP);rail.setHorizontalScrollBarEnabled(false);rail.setFillViewport(false);
  rail.setClipChildren(true);rail.setClipToPadding(true);rail.setOverScrollMode(View.OVER_SCROLL_NEVER);
  rail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  activeTab=null;
  LinearLayout strip=new LinearLayout(ui);strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);strip.setGravity(Gravity.CENTER_VERTICAL);
  rail.addView(strip,new HorizontalScrollView.LayoutParams(-2,-1));
  LinearLayout.LayoutParams stripLp=new LinearLayout.LayoutParams(-1,ui.dp(49));stripLp.bottomMargin=ui.dp(7);
  card.addView(rail,stripLp);
  for(DesktopPagePlan.Page item:plan.pages){
   boolean active=item.id==selected;
   TextView tab=ui.label(item.title+(item.on?"":" · 已隐藏"),13,active?Dashboard.BG:item.on?Dashboard.TEXT:Dashboard.SUB);
   tab.setGravity(Gravity.CENTER);tab.setSingleLine(true);
   tab.setMinWidth(ui.dp(52));tab.setMaxWidth(ui.dp(188));tab.setEllipsize(android.text.TextUtils.TruncateAt.END);
   tab.setPadding(ui.dp(12),0,ui.dp(12),0);tab.setFocusable(true);tab.setSelected(active);
   GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(ui.dp(12));bg.setColor(active?Dashboard.AMBER:0xff28232d);
   tab.setBackground(bg);
   tab.setContentDescription(item.title+(item.on?"":"，已隐藏")+(active?"，当前设置":""));
   LinearLayout.LayoutParams pill=new LinearLayout.LayoutParams(-2,ui.dp(44));pill.rightMargin=ui.dp(8);strip.addView(tab,pill);
   if(active)activeTab=tab;
   tab.setOnClickListener(v->{selected=item.id;paint();});
   tab.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("desktop page",""),new View.DragShadowBuilder(v),item,0));
   tab.setOnDragListener((v,event)->{
    if(!(event.getLocalState() instanceof DesktopPagePlan.Page))return false;
    DesktopPagePlan.Page from=(DesktopPagePlan.Page)event.getLocalState();
    switch(event.getAction()){
     case DragEvent.ACTION_DRAG_STARTED:return true;
     case DragEvent.ACTION_DRAG_ENTERED:if(from!=item)v.setAlpha(.55f);return true;
     case DragEvent.ACTION_DRAG_EXITED:
     case DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1f);return true;
     case DragEvent.ACTION_DROP:
      v.setAlpha(1f);
      if(from!=item&&plan.pages.contains(from)&&plan.pages.contains(item)){
       int delta=plan.pages.indexOf(item)-plan.pages.indexOf(from);
       plan.move(from.id,delta);selected=from.id;v.post(this::repaint);
      }
      return true;
     default:return true;
    }
   });
  }
  if(activeTab!=null){
   final View focus=activeTab;final HorizontalScrollView scroller=rail;
   scroller.post(()->{if(rail==scroller&&focus.getLeft()+focus.getWidth()>scroller.getWidth())
     scroller.scrollTo(Math.max(0,focus.getRight()-scroller.getWidth()),0);});
  }
  DesktopPagePlan.Page page=plan.get(selected);
  if(page==null){
   TextView empty=ui.label("还没有可编辑的页面，可在上方添加。",13,Dashboard.SUB);
   empty.setPadding(0,ui.dp(14),0,0);card.addView(empty);return;
  }
  View separator=new View(ui);separator.setBackgroundColor(0xff302a33);
  card.addView(separator,new LinearLayout.LayoutParams(-1,ui.dp(1)));
  LinearLayout details=new LinearLayout(ui);details.setOrientation(LinearLayout.VERTICAL);
  details.setPadding(0,ui.dp(12),0,ui.dp(8));
  ScrollView settings=new ScrollView(ui);settings.setFillViewport(false);
  settings.setClipChildren(true);settings.setClipToPadding(true);settings.setVerticalScrollBarEnabled(true);
  settings.setNestedScrollingEnabled(true);
  settings.setOverScrollMode(View.OVER_SCROLL_NEVER);
  settings.setScrollBarStyle(View.SCROLLBARS_INSIDE_INSET);
  settings.setPadding(0,0,ui.dp(5),ui.dp(5));
  card.addView(settings,new LinearLayout.LayoutParams(-1,0,1));
  settings.addView(details,new ScrollView.LayoutParams(-1,-2));
  detailScroll=settings;detailPage=page.id;
  final int savedScroll=detailPositions.get(page.id,0);
  if(savedScroll>0)settings.post(()->{if(detailScroll==settings)settings.scrollTo(0,savedScroll);});

  LinearLayout pageOptions=group(details,"页面选项");
  LinearLayout prefs=new LinearLayout(ui);prefs.setGravity(Gravity.CENTER_VERTICAL);
  TextView shown=ui.label("在桌面显示",13,Dashboard.TEXT);prefs.addView(shown,new LinearLayout.LayoutParams(0,-2,1));
  Switch on=new Switch(ui);on.setShowText(false);on.setChecked(page.on);on.setContentDescription("显示 "+page.title);
  prefs.addView(on,new LinearLayout.LayoutParams(-2,ui.dp(48)));
  on.setOnCheckedChangeListener((v,checked)->{page.on=checked;plan.normalizeStart();repaint();});
  pageOptions.addView(prefs,new LinearLayout.LayoutParams(-1,-2));
  Button launch=ui.action(plan.start==page.id?"启动页：此页":"设为启动页",false);launch.setEnabled(page.on);
  launch.setOnClickListener(v->{plan.start=plan.start==page.id?PageRoute.FACE:page.id;repaint();});
  pageOptions.addView(launch,fullControl(4));

  LinearLayout order=group(details,"桌面顺序");
  int idx=plan.pages.indexOf(page);
  TextView position=ui.label("第 "+(idx+1)+" 项，共 "+plan.pages.size()+" 项",12,Dashboard.SUB);
  order.addView(position,new LinearLayout.LayoutParams(-1,-2));
  Button prev=ui.action("← 左移",false),next=ui.action("右移 →",false);
  prev.setContentDescription("将 "+page.title+" 向左移");next.setContentDescription("将 "+page.title+" 向右移");
  prev.setEnabled(idx>0);next.setEnabled(idx+1<plan.pages.size());
  prev.setOnClickListener(v->{plan.move(page.id,-1);repaint();});next.setOnClickListener(v->{plan.move(page.id,1);repaint();});
  buttonPair(order,prev,next);

  if(page.id>=10){
   LinearLayout available=group(details,"显示组件");
   for(DeviceComponent component:DeviceComponent.values()){
    android.widget.CheckBox choose=new android.widget.CheckBox(ui);
    choose.setText(component.label);choose.setTextColor(Dashboard.TEXT);choose.setChecked((page.parts&component.flag)!=0);
    choose.setMinHeight(ui.dp(48));
    available.addView(choose,new LinearLayout.LayoutParams(-1,-2));
    choose.setOnCheckedChangeListener((button,enabled)->{
     int newParts=enabled?page.parts|component.flag:page.parts&~component.flag;
     if(newParts==0){button.setChecked(true);android.widget.Toast.makeText(ui,"每页至少保留一个组件",android.widget.Toast.LENGTH_SHORT).show();return;}
     if(newParts!=page.parts){page.parts=newParts;repaint();}
    });
   }
  }
  for(DeviceComponent component:DeviceComponent.values())if((page.parts&component.flag)!=0){
   LinearLayout options=group(details,component.label);
   component.settings(page,(label,values,i,update)->choice(options,label,values,i,value->{update.accept(value);apply();}));
  }
  if(page.id>=10){
   LinearLayout actions=group(details,"页面管理");
   Button edit=ui.action("改名",false),remove=ui.action("移除",false);
   buttonPair(actions,edit,remove);
   edit.setOnClickListener(v->rename(page));
   remove.setOnClickListener(v->new AlertDialog.Builder(ui,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle("移除「"+page.title+"」？")
    .setMessage("只移除这个页面，不影响其他页面。").setNegativeButton("取消",null)
    .setPositiveButton("移除",(d,w)->{plan.remove(page.id);detailScroll=null;detailPositions.delete(page.id);selected=plan.pages.isEmpty()?PageRoute.NONE:plan.pages.get(0).id;repaint();}).show());
  }
 }
 private LinearLayout group(LinearLayout parent,String label){
  LinearLayout box=new LinearLayout(ui);box.setOrientation(LinearLayout.VERTICAL);
  box.setPadding(ui.dp(10),ui.dp(9),ui.dp(10),ui.dp(10));
  GradientDrawable background=new GradientDrawable();background.setColor(0xff231f27);background.setCornerRadius(ui.dp(12));
  box.setBackground(background);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=ui.dp(10);parent.addView(box,lp);
  TextView heading=ui.label(label,12,Dashboard.AMBER);
  LinearLayout.LayoutParams caption=new LinearLayout.LayoutParams(-1,-2);caption.bottomMargin=ui.dp(5);
  box.addView(heading,caption);return box;
 }
 private LinearLayout.LayoutParams fullControl(int gap){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=ui.dp(gap);return lp;
 }
 private void buttonPair(LinearLayout parent,Button first,Button second){
  LinearLayout pair=new LinearLayout(ui){
   @Override protected void onMeasure(int w,int h){
    boolean stack=MeasureSpec.getMode(w)!=MeasureSpec.UNSPECIFIED&&MeasureSpec.getSize(w)<ui.dp(190);
    int direction=stack?VERTICAL:HORIZONTAL;
    if(getOrientation()!=direction||getChildAt(0).getLayoutParams().width==-2){
     setOrientation(direction);
     getChildAt(0).setLayoutParams(stack?fullControl(0):new LinearLayout.LayoutParams(0,-2,1));
     LinearLayout.LayoutParams next=stack?fullControl(8):new LinearLayout.LayoutParams(0,-2,1);
     if(!stack)next.setMarginStart(ui.dp(8));
     getChildAt(1).setLayoutParams(next);
    }
    super.onMeasure(w,h);
   }
  };
  for(Button button:new Button[]{first,second}){
   button.setPadding(ui.dp(8),ui.dp(3),ui.dp(8),ui.dp(3));
   pair.addView(button,new LinearLayout.LayoutParams(-2,-2));
  }
  parent.addView(pair,fullControl(8));
 }
 private void choice(LinearLayout parent,String title,String[] values,int current,java.util.function.IntConsumer update){
  TextView caption=ui.label(title,13,Dashboard.TEXT);parent.addView(caption,fullControl(4));
  int[] selected={current>=0&&current<values.length?current:0};
  Button button=ui.action(values[selected[0]]+"  ▾",false);
  button.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
  button.setContentDescription(title+"："+values[selected[0]]);
  parent.addView(button,fullControl(6));
  button.setOnClickListener(v->new AlertDialog.Builder(ui,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle(title)
   .setSingleChoiceItems(values,selected[0],(dialog,which)->{
    selected[0]=which;button.setText(values[which]+"  ▾");button.setContentDescription(title+"："+values[which]);update.accept(which);dialog.dismiss();
   }).setNegativeButton("取消",null).show());
 }
 private void addPage(){
  final boolean[] selectedParts=new boolean[DeviceComponent.values().length];selectedParts[0]=true;
  String[] labels=new String[selectedParts.length];
  for(int i=0;i<labels.length;i++)labels[i]=DeviceComponent.values()[i].label;
  AlertDialog dialog=new AlertDialog.Builder(ui,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle("添加自定义页")
   .setMultiChoiceItems(labels,selectedParts,(d,which,checked)->selectedParts[which]=checked)
   .setNegativeButton("取消",null).setPositiveButton("添加",null).create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   int parts=0;for(int i=0;i<labels.length;i++)if(selectedParts[i])parts|=DeviceComponent.values()[i].flag;
   DesktopPagePlan.Page item=plan.add(parts,0);
   if(item==null){android.widget.Toast.makeText(ui,"请至少选择一个组件",android.widget.Toast.LENGTH_SHORT).show();return;}
   selected=item.id;dialog.dismiss();repaint();
  }));dialog.show();
 }
 private void rename(DesktopPagePlan.Page page){
  EditText box=new EditText(ui);box.setSingleLine();box.setText(page.title);box.selectAll();box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(36)});
  box.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
  LinearLayout wrap=new LinearLayout(ui);wrap.setPadding(ui.dp(18),0,ui.dp(18),0);wrap.addView(box,new LinearLayout.LayoutParams(-1,-2));
  new AlertDialog.Builder(ui,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle("页面名称").setView(wrap)
   .setNegativeButton("取消",null).setPositiveButton("确定",(d,w)->{page.title=DesktopPagePlan.name(box.getText().toString(),page.title);repaint();}).show();
 }
}
