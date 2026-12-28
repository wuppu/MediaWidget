import com.example.ytmwidget.RailTiming;
public class RailTest {
 public static void main(String[] args) {
  var timing=RailTiming.INSTANCE;
  for(long duration:new long[]{30000,180000,240000,360000,3600000}){
   for(float speed:new float[]{.5f,1f,2f}){
    long ms=timing.interval(duration,speed,false);
    if(ms<100||ms>1000||timing.interval(duration,speed,true)!=1000) throw new AssertionError();
    if(speed==1f)System.out.println(duration+"ms -> "+ms+"ms");
   }
  }
 }
}
