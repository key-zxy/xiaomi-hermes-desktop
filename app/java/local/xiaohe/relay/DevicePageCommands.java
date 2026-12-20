package local.xiaohe.relay;

import java.util.Arrays;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Exact page capability surface; validates an entire request before mutating any state. */
final class DevicePageCommands {
 private DevicePageCommands(){}
 static final String[] OPS={"list_pages","create_page","delete_page","update_page","set_startup_page"};
 static boolean accepts(String op){return Arrays.asList(OPS).contains(op);}
 static JSONObject list(DesktopPagePlan plan)throws JSONException {
  JSONArray types=new JSONArray();
  for(DeviceComponent c:DeviceComponent.values())types.put(new JSONObject().put("id",name(c)).put("label",c.label));
  JSONArray pages=new JSONArray();
  for(DesktopPagePlan.Page p:plan.pages)pages.put(page(p).put("position",pages.length()).put("removable",p.id>=10));
  return new JSONObject().put("components",types).put("pages",pages)
   .put("fixed_pages",new JSONArray(Arrays.asList("小赫","设置"))).put("startup_page_id",plan.start);
 }
 static JSONObject page(DesktopPagePlan.Page p)throws JSONException {
  JSONArray types=new JSONArray();
  for(DeviceComponent c:DeviceComponent.values())if((p.parts&c.flag)!=0)types.put(name(c));
  JSONObject row=new JSONObject().put("id",p.id).put("title",p.title).put("enabled",p.on).put("components",types);
  if((p.parts&DesktopPagePlan.CLOCK)!=0)row.put("weather_city_index",p.city);
  if((p.parts&DesktopPagePlan.DEVICE)!=0)row.put("refresh_seconds",p.refresh);
  return row;
 }
 static String name(DeviceComponent c){return c.name().toLowerCase(java.util.Locale.ROOT);}
 static void fields(JSONObject o,String... allowed){
  Iterator<String> keys=o.keys();
  while(keys.hasNext())if(!Arrays.asList(allowed).contains(keys.next()))throw invalid("invalid_args");
 }
 static IllegalArgumentException invalid(String code){return new IllegalArgumentException(code);}
 static int integer(JSONObject o,String key,int min,int max){
  Object v=o.opt(key);
  if(!(v instanceof Integer)||((Integer)v)<min||((Integer)v)>max)throw invalid("invalid_"+key);
  return (Integer)v;
 }
 static boolean bool(JSONObject o,String k){
  Object v=o.opt(k);if(!(v instanceof Boolean))throw invalid("invalid_"+k);return (Boolean)v;
 }
 static String title(JSONObject o){
  Object raw=o.opt("title");
  if(!(raw instanceof String))throw invalid("invalid_title");
  String s=((String)raw).trim();
  if(s.isEmpty()||s.codePointCount(0,s.length())>18||s.matches("(?s).*[\\p{Cntrl}\\p{Cf}].*"))throw invalid("invalid_title");
  return s;
 }
 static int parts(JSONObject o){
  JSONArray src=o.optJSONArray("components");
  if(src==null||src.length()<1||src.length()>DeviceComponent.values().length)throw invalid("invalid_components");
  int flags=0;
  for(int i=0;i<src.length();i++){
   Object raw=src.opt(i);int bit=0;
   for(DeviceComponent c:DeviceComponent.values())if(name(c).equals(raw))bit=c.flag;
   if(bit==0||(flags&bit)!=0)throw invalid("invalid_components");flags|=bit;
  }
  return flags;
 }
 static JSONObject mutate(DesktopPagePlan plan,String op,JSONObject o)throws JSONException {
  if("list_pages".equals(op)){fields(o);return list(plan);}
  if("create_page".equals(op)){
   fields(o,"title","components","request_id");
   String title=title(o);int bits=parts(o);String request="";
   if(o.has("request_id")){
    Object key=o.opt("request_id");
    if(!(key instanceof String)||!((String)key).matches("[A-Za-z0-9_-]{1,48}"))throw invalid("invalid_request_id");
    request=(String)key;for(DesktopPagePlan.Page p:plan.pages)if(request.equals(p.requestKey))return page(p).put("position",plan.pages.indexOf(p)).put("removable",true);
   }
   DesktopPagePlan.Page created=plan.add(bits,0);
   if(created==null)throw invalid("page_limit");created.title=title;created.requestKey=request;
   return page(created).put("position",plan.pages.indexOf(created)).put("removable",true);
  }
  if("set_startup_page".equals(op)){
   fields(o,"id");int id=integer(o,"id",0,Integer.MAX_VALUE-2);
   DesktopPagePlan.Page selected=plan.get(id);
   if(id!=0&&(selected==null||!selected.on))throw invalid("invalid_page");
   plan.start=id;return new JSONObject().put("startup_page_id",id);
  }
  if(!Arrays.asList("delete_page","update_page").contains(op))throw invalid("unknown_op");
  int id=integer(o,"id",1,Integer.MAX_VALUE-2);DesktopPagePlan.Page selected=plan.get(id);
  if(selected==null)throw invalid("invalid_page");
  if("delete_page".equals(op)){
   fields(o,"id");if(id<10)throw invalid("built_in_use_hide");
   plan.remove(id);return new JSONObject().put("removed_id",id).put("startup_page_id",plan.start);
  }
  fields(o,"id","title","enabled","components","weather_city_index","refresh_seconds","position");
  if(id<10&&(o.has("title")||o.has("components")))throw invalid("built_in_components_locked");
  String title=o.has("title")?title(o):selected.title;
  int bits=o.has("components")?parts(o):selected.parts;
  boolean on=o.has("enabled")?bool(o,"enabled"):selected.on;
  int city=o.has("weather_city_index")?integer(o,"weather_city_index",0,Weather.CITIES.length-1):selected.city;
  int refresh=o.has("refresh_seconds")?integer(o,"refresh_seconds",2,8):selected.refresh;
  if(o.has("weather_city_index")&&(bits&DesktopPagePlan.CLOCK)==0)throw invalid("page_has_no_clock");
  if(o.has("refresh_seconds")&&((bits&DesktopPagePlan.DEVICE)==0||refresh!=2&&refresh!=4&&refresh!=8))
   throw invalid("invalid_refresh_seconds");
  int from=plan.pages.indexOf(selected),pos=o.has("position")?integer(o,"position",0,plan.pages.size()-1):from;
  selected.title=title;selected.parts=bits;selected.on=on;selected.city=city;selected.refresh=refresh;
  plan.move(id,pos-from);plan.normalizeStart();
  return page(selected).put("position",pos).put("removable",selected.id>=10).put("startup_page_id",plan.start);
 }
}
