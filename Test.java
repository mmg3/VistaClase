package familia.vista.clase;
class Test {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  Log l=new Log(1000,10000);
  l.accept(100,15,"OS");l.accept(500,1,"A");l.accept(3000,1,"B");l.accept(3500,2,"A");
  l.accept(6000,16,"OS");l.accept(8000,15,"OS");l.accept(9000,1,"A");l.accept(10500,2,"A");l.finish();
  check(l.total==6000 && l.interactive==7000 && l.sums.get("A")==3000 && l.sums.get("B")==3000);
  Log empty=new Log(1000,10000);empty.finish();check(empty.total==0 && empty.events==0);
  Log boot=new Log(0,10000);boot.accept(100,1,"X");boot.accept(900,26,"OS");boot.finish();check(boot.total==800);
  java.time.ZoneId zone=java.time.ZoneId.systemDefault();
  java.time.LocalDate day=java.time.LocalDate.now();
  long a=day.atStartOfDay(zone).toInstant().toEpochMilli(),b=day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
  Log full=new Log(a,b);
  full.accept(a-1000,1,"A");full.accept(a+60000,2,"A");full.accept(b-60000,1,"B");full.finish();
  check(full.total==120000 && full.lines.get(1).contains("24:00:00"));
  System.out.println("OK");
 }
}
