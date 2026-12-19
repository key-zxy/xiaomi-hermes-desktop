import org.json.JSONObject;
import local.xiaohe.relay.FaceBus;
public final class UiBridge {
 static void update(JSONObject p){FaceBus.relay(p);}
 static void state(String s,boolean show,boolean clear){FaceBus.local(s);}
}
