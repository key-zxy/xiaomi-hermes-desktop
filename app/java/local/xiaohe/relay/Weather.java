package local.xiaohe.relay;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Personal-use Open-Meteo; requires a city explicitly selected by the user. */
final class Weather {
 static final String CITY="weather_city";
 static final long REFRESH_MS=25*60_000L, STALE_MS=3*60*60_000L, RETRY_MS=5*60_000L;
 static final String[] CITIES={"关闭","苏州","上海","北京","杭州","南京","广州","深圳","成都","武汉","西安","重庆","天津","郑州","合肥","无锡","宁波","长沙","青岛","厦门","济南","昆明","香港","台北"};
 private static final String[] COORDS={"","31.2989,120.5853","31.2304,121.4737","39.9042,116.4074","30.2741,120.1551","32.0603,118.7969","23.1291,113.2644","22.5431,114.0579","30.5728,104.0668","30.5928,114.3055","34.3416,108.9398","29.5630,106.5516","39.0842,117.2010","34.7466,113.6254","31.8206,117.2272","31.4912,120.3119","29.8684,121.5440","28.2282,112.9388","36.0671,120.3826","24.4798,118.0894","36.6512,117.1201","25.0389,102.7183","22.3193,114.1694","25.0330,121.5654"};
 final int city,temp,code;
 final long at;
 private Weather(int city,int temp,int code,long at){this.city=city;this.temp=temp;this.code=code;this.at=at;}
 static int city(int id){return id>=1&&id<CITIES.length?id:0;}
 boolean usable(long now){return at>0&&now>=at&&now-at<=STALE_MS;}
 boolean fresh(long now){return usable(now)&&now-at<REFRESH_MS;}
 static Weather load(Context c,int city){
  SharedPreferences p=VoiceService.prefs(c);String k="weather_"+city+"_";
  long at=p.getLong(k+"at",0);int t=p.getInt(k+"temp",1000),code=p.getInt(k+"code",-1);
  return at>0&&t>=-90&&t<=70&&code>=0&&code<=99?new Weather(city,t,code,at):null;
 }
 void save(Context c){String k="weather_"+city+"_";VoiceService.prefs(c).edit().putLong(k+"at",at).putInt(k+"temp",temp).putInt(k+"code",code).apply();}
 static Weather fetch(int city) throws Exception {
  if(city(city)==0)throw new IOException("Weather is off");
  String[] xy=COORDS[city].split(",");
  URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude="+xy[0]+"&longitude="+xy[1]+"&current=temperature_2m,weather_code&timeformat=unixtime");
  HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
  c.setConnectTimeout(6500);c.setReadTimeout(6500);c.setInstanceFollowRedirects(false);
  try{
   if(c.getResponseCode()!=200)throw new IOException("Weather unavailable");
   try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){if(out.size()+n>64*1024)throw new IOException("Weather payload too large");out.write(b,0,n);}
    return parse(city,new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)),System.currentTimeMillis());
   }
  }finally{c.disconnect();}
 }
 static Weather parse(int city,JSONObject payload,long now) throws Exception {
  JSONObject current=payload.getJSONObject("current"),units=payload.getJSONObject("current_units");
  double temp=current.getDouble("temperature_2m");int code=current.getInt("weather_code");long seconds=current.getLong("time");
  if(!"°C".equals(units.optString("temperature_2m"))||Double.isNaN(temp)||temp< -90||temp>70||code<0||code>99||seconds<1||seconds>now/1000+900)throw new IOException("Invalid weather data");
  Weather result=new Weather(city,(int)Math.round(temp),code,Math.min(now,seconds*1000));
  if(!result.usable(now))throw new IOException("Stale weather snapshot");
  return result;
 }
 static String condition(int c){
  switch(c){
   case 0:return "晴";case 1:case 2:return "多云";case 3:return "阴";case 45:case 48:return "雾";
   case 51:case 53:case 55:return "毛毛雨";case 56:case 57:case 66:case 67:return "冻雨";
   case 61:case 63:case 65:return "雨";case 71:case 73:case 75:case 77:case 85:case 86:return "雪";
   case 80:case 81:case 82:return "阵雨";case 95:case 96:case 99:return "雷雨";default:return "天气状况未知";
  }
 }
}
