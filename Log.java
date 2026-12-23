package familia.vista.clase;
import java.util.*;
import java.time.*;
import java.time.format.*;
class Log {
 final long from,to;
 long since, total,screen=-1,interactive;
 int events;
 String current;
 ArrayList<String> lines=new ArrayList<>();
 Map<String,Long> sums=new HashMap<>();
 Log(long a,long b){from=a;to=b;}
 static String clock(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"));}
 static String endClock(long a,long b){
  ZoneId zone=ZoneId.systemDefault();
  return b==Instant.ofEpochMilli(a).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()?"24:00:00":clock(b);
 }
 static String span(long t){return (t/60000)+" min "+(t/1000%60)+" s";}
 void close(long t){
  long a=Math.max(from,since),b=Math.min(t,to);
  if(current!=null && b>a){
   total+=b-a;
   sums.put(current,sums.getOrDefault(current,0L)+b-a);
   lines.add(clock(a)+" – "+endClock(a,b)+"   "+current+" · "+span(b-a));
  }
  current=null;
 }
 void accept(long t,int kind,String app){
  if(t>=to)return;
  if(t>=from)events++;
  if(kind==1){
   if(!app.equals(current)){close(t);current=app;since=t;}
  }else if(kind==2 && app.equals(current))close(t);
  else if(kind==15){if(screen<0)screen=t;}
  else if(kind==16||kind==26||kind==27){
   close(t);
   if(screen>=0)interactive+=Math.max(0,t-Math.max(screen,from));
   screen=-1;
  }
  if(t>=from && (kind==15||kind==16||kind==26||kind==27))
   lines.add(clock(t)+"   "+(kind==15?"Pantalla interactiva":kind==16?"Pantalla inactiva":kind==26?"Apagado registrado":"Inicio de Android"));
 }
 void finish(){
  close(to);
  if(screen>=0)interactive+=Math.max(0,to-Math.max(screen,from));
 }
}
