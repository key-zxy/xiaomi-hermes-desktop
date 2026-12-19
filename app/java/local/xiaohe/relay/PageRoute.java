package local.xiaohe.relay;

/** UI policy, independent of voice transport and Android. */
final class PageRoute {
 static final int DEVICE=0, CLOCK=1, FACE=2, CONFIG=3, NONE=-1;
 int current, origin=NONE;
 private long session;
 PageRoute(int start){current=start>=DEVICE&&start<=FACE?start:FACE;}
 long sessionId(){return session;}
 void restore(int page,int from,long id){if(page>=DEVICE&&page<=CONFIG)current=page;origin=from;session=id;}
 int manual(int page){if(page>=DEVICE&&page<=CONFIG&&page!=current){origin=NONE;current=page;}return current;}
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
