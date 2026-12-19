package local.xiaohe.relay;

import android.content.SharedPreferences;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Versioned preference JSON. Old weather/launch settings migrate on first edit. */
final class DesktopPageStore {
 private static final String KEY="desktop_pages_v1";
 static DesktopPagePlan read(SharedPreferences prefs){
  try{
   JSONObject raw=new JSONObject(prefs.getString(KEY,""));
   if(raw.optInt("schema")!=1)throw new JSONException("schema");
   JSONArray list=raw.getJSONArray("pages");
   ArrayList<DesktopPagePlan.Page> pages=new ArrayList<>();
   for(int i=0;i<Math.min(list.length(),DesktopPagePlan.LIMIT);i++){
    JSONObject e=list.optJSONObject(i);if(e==null)continue;
    DesktopPagePlan.Page page=new DesktopPagePlan.Page(e.optInt("id",-1),e.optString("title",""),e.optInt("parts",0),
      Weather.city(e.optInt("city",0)),e.optInt("refresh",4),e.optBoolean("on",true));
    String request=e.optString("request","");
    if(request.matches("[A-Za-z0-9_-]{1,48}"))page.requestKey=request;
    pages.add(page);
   }
   return DesktopPagePlan.restore(pages,raw.optInt("start",0),raw.optInt("next",10));
  }catch(JSONException|ClassCastException invalid){
   return DesktopPagePlan.defaults(Weather.city(prefs.getInt(Weather.CITY,0)),PageRoute.startupPage(prefs.getInt("start_page",2)));
  }
 }
 static void save(SharedPreferences prefs,DesktopPagePlan plan){
  plan.normalizeStart();
  try{
   JSONArray rows=new JSONArray();
   for(DesktopPagePlan.Page p:plan.pages)rows.put(new JSONObject().put("id",p.id).put("title",p.title)
    .put("parts",p.parts).put("city",p.city).put("refresh",p.refresh).put("on",p.on).put("request",p.requestKey));
   prefs.edit().putString(KEY,new JSONObject().put("schema",1).put("start",plan.start).put("next",plan.next).put("pages",rows).toString()).apply();
  }catch(JSONException impossible){throw new IllegalStateException(impossible);}
 }
}
