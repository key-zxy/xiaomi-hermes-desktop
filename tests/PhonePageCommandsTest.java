package local.xiaohe.relay;
import org.json.JSONArray;
import org.json.JSONObject;

final class PhonePageCommandsTest {
 static int n;
 static void ok(boolean value){if(!value)throw new AssertionError(n);n++;}
 static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted "+n);}catch(IllegalArgumentException expected){n++;}}
 static JSONObject args(String json){return new JSONObject(json);}
 public static void main(String[] v)throws Exception{
  DesktopPagePlan p=DesktopPagePlan.defaults(0,0);
  ok(PhonePageCommands.list(p).getJSONArray("fixed_pages").length()==2);
  ok(PhonePageCommands.list(p).getJSONArray("pages").length()==2);
  JSONObject create=new JSONObject().put("title","晨间面板").put("request_id","proof-one").put("components",new JSONArray().put("clock").put("device"));
  int id=PhonePageCommands.mutate(p,"create_page",create).getInt("id");
  ok(id==10&&PhonePageCommands.mutate(p,"create_page",create).getInt("id")==id&&p.pages.size()==3);
  JSONObject update=new JSONObject().put("id",id).put("weather_city_index",2).put("refresh_seconds",8).put("position",0);
  ok(PhonePageCommands.mutate(p,"update_page",update).getInt("position")==0&&p.get(id).city==2&&p.get(id).refresh==8);
  rejects(()->PhonePageCommands.mutate(p,"update_page",new JSONObject().put("id",id).put("title","should-not-apply").put("refresh_seconds",5)));
  ok(!p.get(id).title.equals("should-not-apply"));
  rejects(()->PhonePageCommands.mutate(p,"create_page",new JSONObject().put("title","x").put("components",new JSONArray().put("script"))));
  rejects(()->PhonePageCommands.mutate(p,"update_page",new JSONObject().put("id",1).put("token","fixture")));
  rejects(()->PhonePageCommands.mutate(p,"delete_page",new JSONObject().put("id",1)));
  PhonePageCommands.mutate(p,"set_startup_page",new JSONObject().put("id",id));ok(p.start==id);
  PhonePageCommands.mutate(p,"update_page",new JSONObject().put("id",id).put("enabled",false));ok(p.start==0);
  rejects(()->PhonePageCommands.mutate(p,"set_startup_page",new JSONObject().put("id",id)));
  PhonePageCommands.mutate(p,"delete_page",new JSONObject().put("id",id));ok(p.get(id)==null);
  ok(!PhonePageCommands.list(p).toString().contains("proof-one"));
  System.out.println("PASS "+n+" phone MCP page contract checks");
 }
}
