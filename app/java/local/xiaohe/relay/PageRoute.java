package local.xiaohe.relay;

/** UI policy, independent of voice transport and Android. */
final class PageRoute {
 static final int FACE=0, CLOCK=1, DEVICE=2, CONFIG=3, NONE=-1;
 int current, origin=NONE;
 private long session;
 PageRoute(int start){current=start>=FACE&&start<=DEVICE?start:FACE;}
 // Persist the 0.1.8 preference values, independently of screen order.
 static int startupPage(int preference){return preference==0?DEVICE:preference==1?CLOCK:FACE;}
 static int startupPreference(int page){return page==DEVICE?0:page==CLOCK?1:2;}
 long sessionId(){return session;}
 void restore(int page,int from,long id){if(page>=FACE&&page<=CONFIG)current=page;origin=from;session=id;}
 int manual(int page){if(page>=FACE&&page<=CONFIG&&page!=current){origin=NONE;current=page;}return current;}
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
