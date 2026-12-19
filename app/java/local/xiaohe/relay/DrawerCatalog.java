package local.xiaohe.relay;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Deterministic ordering and package deduplication; native eligibility is resolved upstream. */
final class DrawerCatalog {
 static final class Item<T> {
  final String pkg,clazz,label;final T value;
  Item(String pkg,String clazz,String label,T value){
   this.pkg=pkg;this.clazz=clazz;String clean=label==null?"":label.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]"," ").trim();
   if(clean.length()>120){int end=Character.isHighSurrogate(clean.charAt(119))?119:120;clean=clean.substring(0,end);}
   this.label=clean.isEmpty()?pkg:clean;this.value=value;
  }
 }
 static <T> List<Item<T>> order(List<Item<T>> incoming,String self,Locale locale){
  Collator col=Collator.getInstance(locale);
  List<Item<T>> ordered=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(Item<T> i:incoming)if(i!=null&&i.pkg!=null&&i.clazz!=null&&!i.pkg.isEmpty()&&!i.clazz.isEmpty()&&!i.pkg.equals(self))ordered.add(i);
  ordered.sort((a,b)->{
   int c=col.compare(a.label,b.label);if(c==0)c=a.pkg.compareTo(b.pkg);if(c==0)c=a.clazz.compareTo(b.clazz);return c;
  });
  ordered.removeIf(i->!seen.add(i.pkg));
  return ordered;
 }
}
