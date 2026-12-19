package local.xiaohe.relay;

/** UI policy, independent of voice transport and Android. */
final class PageRoute {
 static final int FACE=0, CLOCK=1, DEVICE=2, CONFIG=3, NONE=-1;
 int current, origin=NONE;
 private long session;
 private int[] pages={FACE,CLOCK,DEVICE,CONFIG};
 PageRoute(int start){current=start>=FACE&&start<=DEVICE?start:FACE;}
 void replace(int[] order){
  pages=order.clone();
  if(index(current)<0)current=FACE;
  if(index(origin)<0)origin=NONE;
 }
 int[] order(){return pages.clone();}
 int index(int page){for(int i=0;i<pages.length;i++)if(pages[i]==page)return i;return -1;}
 int neighbor(int offset){int i=index(current)+offset;return i>=0&&i<pages.length?pages[i]:NONE;}
 // Persist the 0.1.8 preference values, independently of screen order.
 static int startupPage(int preference){return preference==0?DEVICE:preference==1?CLOCK:FACE;}
 static int startupPreference(int page){return page==DEVICE?0:page==CLOCK?1:2;}
 long sessionId(){return session;}
 void restore(int page,int from,long id){if(index(page)>=0)current=page;origin=index(from)>=0?from:NONE;session=id;}
 int manual(int page){if(index(page)>=0&&page!=current){origin=NONE;current=page;}return current;}
 int wake(long id){
  if(id<=session)return current;
  session=id;
  origin=current!=FACE?current:NONE;
  current=FACE;
  return current;
 }
 int end(long id){
  if(id!=session||origin==NONE)return current;
  if(current==FACE)current=origin;
  origin=NONE;
  return current;
 }
}
