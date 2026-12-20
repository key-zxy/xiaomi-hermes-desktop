package local.xiaohe.relay;
import org.json.JSONArray;
import org.json.JSONObject;

final class DevicePageCommandsTest {
 static int n;
 static void ok(boolean value){if(!value)throw new AssertionError(n);n++;}
 static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted "+n);}catch(IllegalArgumentException expected){n++;}}
 static JSONObject args(String json){return new JSONObject(json);}
 public static void main(String[] v)throws Exception{
  DesktopPagePlan p=DesktopPagePlan.defaults(0,0);
  ok(DevicePageCommands.list(p).getJSONArray("fixed_pages").length()==2);
  ok(DevicePageCommands.list(p).getJSONArray("pages").length()==2);
  JSONObject create=new JSONObject().put("title","晨间面板").put("request_id","proof-one").put("components",new JSONArray().put("clock").put("device"));
  int id=DevicePageCommands.mutate(p,"create_page",create).getInt("id");
  ok(id==10&&DevicePageCommands.mutate(p,"create_page",create).getInt("id")==id&&p.pages.size()==3);
  JSONObject update=new JSONObject().put("id",id).put("weather_city_index",2).put("refresh_seconds",8).put("position",0);
  ok(DevicePageCommands.mutate(p,"update_page",update).getInt("position")==0&&p.get(id).city==2&&p.get(id).refresh==8);
  rejects(()->DevicePageCommands.mutate(p,"update_page",new JSONObject().put("id",id).put("title","should-not-apply").put("refresh_seconds",5)));
  ok(!p.get(id).title.equals("should-not-apply"));
  rejects(()->DevicePageCommands.mutate(p,"create_page",new JSONObject().put("title","x").put("components",new JSONArray().put("script"))));
  rejects(()->DevicePageCommands.mutate(p,"update_page",new JSONObject().put("id",1).put("token","fixture")));
  rejects(()->DevicePageCommands.mutate(p,"delete_page",new JSONObject().put("id",1)));
  DevicePageCommands.mutate(p,"set_startup_page",new JSONObject().put("id",id));ok(p.start==id);
  DevicePageCommands.mutate(p,"update_page",new JSONObject().put("id",id).put("enabled",false));ok(p.start==0);
  rejects(()->DevicePageCommands.mutate(p,"set_startup_page",new JSONObject().put("id",id)));
  DevicePageCommands.mutate(p,"delete_page",new JSONObject().put("id",id));ok(p.get(id)==null);
  ok(!DevicePageCommands.list(p).toString().contains("proof-one"));
  System.out.println("PASS "+n+" device MCP page contract checks");
 }
}
