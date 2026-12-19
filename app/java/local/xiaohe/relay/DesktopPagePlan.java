package local.xiaohe.relay;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Stable page IDs are not component types or swipe positions. No Android dependency. */
final class DesktopPagePlan {
 static final int CLOCK=1, DEVICE=2, ALL=CLOCK|DEVICE, LIMIT=8;
 static final class Page {
  final int id;
  String title, requestKey="";
  int parts, city, refresh;
  boolean on;
  Page(int id,String title,int parts,int city,int refresh,boolean on){
   this.id=id;this.title=title;this.parts=parts;this.city=city;this.refresh=refresh;this.on=on;
  }
 }
 final ArrayList<Page> pages=new ArrayList<>();
 int start=PageRoute.FACE,next=10;
 static DesktopPagePlan defaults(int city,int legacyStart){
  DesktopPagePlan x=new DesktopPagePlan();
  x.pages.add(new Page(PageRoute.CLOCK,"时间天气",CLOCK,city,4,true));
  x.pages.add(new Page(PageRoute.DEVICE,"设备状态",DEVICE,city,4,true));
  x.start=legacyStart;return x;
 }
 static DesktopPagePlan restore(List<Page> rows,int start,int next){
  DesktopPagePlan plan=new DesktopPagePlan();
  HashSet<Integer> seen=new HashSet<>();
  for(Page p:rows){
   if(p==null||p.id<1||p.id==PageRoute.CONFIG||p.id>=Integer.MAX_VALUE-1||!seen.add(p.id)||plan.pages.size()>=LIMIT)continue;
   if((p.parts&ALL)==0)continue;
   p.parts&=ALL;p.title=name(p.title,"自定义页");p.refresh=p.refresh==2||p.refresh==8?p.refresh:4;
   plan.pages.add(p);plan.next=Math.max(plan.next,p.id+1);
  }
  if(next>=10&&next<Integer.MAX_VALUE-1)plan.next=Math.max(plan.next,next);
  plan.start=start;plan.normalizeStart();return plan;
 }
 static String name(String s,String fallback){
  if(s==null||s.trim().isEmpty())return fallback;
  String t=s.trim();
  return t.substring(0,t.offsetByCodePoints(0,Math.min(t.codePointCount(0,t.length()),18)));
 }
 Page get(int id){for(Page p:pages)if(p.id==id)return p;return null;}
 int[] order(){
  int count=2;
  for(Page p:pages)if(p.on)count++;
  int[] ids=new int[count];int i=1;
  for(Page p:pages)if(p.on)ids[i++]=p.id;
  ids[0]=PageRoute.FACE;ids[i]=PageRoute.CONFIG;return ids;
 }
 void normalizeStart(){Page p=get(start);if(start!=PageRoute.FACE&&(p==null||!p.on))start=PageRoute.FACE;}
 Page add(int parts,int city){
  if(pages.size()>=LIMIT||(parts&ALL)==0||next>=Integer.MAX_VALUE-1)return null;
  Page p=new Page(next++,"自定义页 "+(pages.size()+1),parts&ALL,city,4,true);pages.add(p);return p;
 }
 void move(int id,int delta){
  Page p=get(id);int from=pages.indexOf(p),dest=from+delta;
  if(from>=0&&dest>=0&&dest<pages.size()){pages.remove(from);pages.add(dest,p);}
 }
 void remove(int id){
  Page p=get(id);if(p!=null&&id>=10){pages.remove(p);normalizeStart();}
 }
}
