package familia.vista.clase;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import android.view.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

public class Main extends Activity {
 LinearLayout root,out;
 int offset,generation;
 String report;
 int px(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 LinearLayout stack(LinearLayout parent,boolean row){
  LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
  if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(-1,-2));
  return l;
 }
 TextView label(LinearLayout parent,String s,int size){
  TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(0xff153948);
  v.setPadding(0,px(6),0,px(6));parent.addView(v);return v;
 }
 void btn(LinearLayout parent,String s,Runnable fn){
  Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);
  b.setOnClickListener(v->fn.run());
  parent.addView(b,new LinearLayout.LayoutParams(parent.getOrientation()==0?0:-1,-2,1));
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  if(b!=null)offset=b.getInt("day");
  ScrollView scroll=new ScrollView(this);root=stack(null,false);
  root.setBackgroundColor(0xfff3f7f6);root.setPadding(px(18),px(16),px(18),px(28));
  scroll.addView(root);
  if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
   android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(x.left,x.top,x.right,x.bottom);return i;
  });
  setContentView(scroll);
 }
 protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("day",offset);}
 protected void onResume(){super.onResume();draw();}
 protected void onPause(){generation++;super.onPause();}
 void draw(){
  int id=++generation;report=null;root.removeAllViews();
  label(root,"VISTA CLASE    /    USO LOCAL",13).setTextColor(0xff076961);
  LocalDate day=LocalDate.now().minusDays(offset);
  String date=day.format(DateTimeFormatter.ofPattern("EEEE d MMMM",new Locale("es")));
  label(root,date,26);
  LinearLayout nav=stack(root,true);
  btn(nav,"Anterior",()->{if(offset<6){offset++;draw();}});
  btn(nav,"Hoy",()->{offset=0;draw();});
  btn(nav,"Siguiente",()->{if(offset>0){offset--;draw();}});
  label(root,"Consulta las apps y horas que registra Android. Solo se comparte el resumen si lo eliges.",15);
  btn(root,"Acceso a datos de uso",()->{
   try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
   catch(ActivityNotFoundException e){Toast.makeText(this,"Busca Acceso de uso en Ajustes",Toast.LENGTH_LONG).show();}
  });
  AppOpsManager ops=getSystemService(AppOpsManager.class);
  if(ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())!=AppOpsManager.MODE_ALLOWED){
   label(root,"Para empezar, abre el acceso de uso, elige Vista Clase y permite la consulta. Puedes revocarlo allí mismo.",17);return;
  }
  out=stack(root,false);
  long a=day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
  long b=Math.min(System.currentTimeMillis(),day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
  if(b<=a){label(out,"Aún no hay datos de hoy.",17);return;}
  label(out,"Consultando el historial…",16);
  new Thread(()->{
   try{
    Log log=new Log(a,b);
    UsageEvents data=getSystemService(UsageStatsManager.class).queryEvents(a-3600000,b);
    UsageEvents.Event ev=new UsageEvents.Event();
    Map<String,String> names=new HashMap<>();
    PackageManager pm=getPackageManager();
    while(data!=null && data.hasNextEvent()){
     data.getNextEvent(ev);
     int t=ev.getEventType();
     if(t!=1&&t!=2&&t!=15&&t!=16&&t!=26&&t!=27)continue;
     String p=ev.getPackageName();
     if(p==null)p="Android";
     if(!names.containsKey(p)){
      String name=p;
      try{name=pm.getApplicationLabel(pm.getApplicationInfo(p,0)).toString();}catch(PackageManager.NameNotFoundException ignored){}
      names.put(p,name);
     }
     log.accept(ev.getTimeStamp(),t,names.get(p));
    }
    log.finish();
    runOnUiThread(()->{if(id==generation)render(log,day);});
   }catch(RuntimeException ex){runOnUiThread(()->{if(id==generation){out.removeAllViews();label(out,"No se pudo consultar Android. Revisa el permiso y vuelve a abrir la aplicación.",16);}});}
  }).start();
 }
 void render(Log log,LocalDate date){
  out.removeAllViews();
  if(log.events==0&&log.total==0&&log.interactive==0){label(out,"Sin datos para este día. El historial puede estar incompleto.",17);return;}
  String title="Vista Clase · "+date+"\n"+Log.clock(log.from)+" – "+Log.endClock(log.from,log.to);
  String metrics="Apps visibles · "+Log.span(log.total)+"\nPantalla interactiva · "+Log.span(log.interactive);
  label(out,metrics,20).setTextColor(0xff076961);
  String note="Estimaciones parciales. Una app visible o una pantalla activa no demuestran distracción.";
  label(out,note,14);
  ArrayList<String> apps=new ArrayList<>(log.sums.keySet());
  apps.sort((x,y)->Long.compare(log.sums.get(y),log.sums.get(x)));
  StringBuilder summary=new StringBuilder(title+"\n"+metrics+"\n"+note+"\n");
  for(String app:apps)summary.append("\n").append(app).append(" · ").append(Log.span(log.sums.get(app)));
  report=summary.toString();
  btn(out,"Revisar y compartir resumen",()->{
   final String text=report;
   new AlertDialog.Builder(this).setTitle("Resumen para compartir").setMessage(text).setNegativeButton("Cancelar",null)
    .setPositiveButton("Compartir",(d,w)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Compartir con…"))).show();
  });
  label(out,"Por aplicación",21);
  for(String app:apps)label(out,app+"  ·  "+Log.span(log.sums.get(app)),16);
  label(out,"Cronología local",21);
  Collections.sort(log.lines);
  label(out,String.join("\n",log.lines),14).setLineSpacing(px(5),1);
 }
}
