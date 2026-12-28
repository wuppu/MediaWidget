import com.example.ytmwidget.TitleTiming;
public class TitleTest {
 public static void main(String[] args){
  var clock=TitleTiming.INSTANCE;
  double min=100,max=0,ratio=0;
  int n=0;
  int[] original={24,30,36,43,51,61,73,88,106,128,154,185,224,270,325,395,480,580};
  for(int width=90;width<=700;width+=10) for(int text=width+1;text<=6000;text+=13){
   var plan=clock.plan(text,width);
   double duration=clock.getDurationsMs()[plan.getIndex()]/1000.0;
   double dx=text+plan.getSpacingDp();
   double speed=dx/duration;
   double blank=(dx-width-text)/speed;
   float oldTarget=(text+width)/Math.max(5f,Math.min(15f,(text+40f)/21f))+2.5f;
   int bucket=0;
   for(int i=1;i<original.length;i++)
    if(Math.abs(original[i]-oldTarget)<Math.abs(original[bucket]-oldTarget)) bucket=i;
   double oldPadding=2.5*(text+width)/(original[bucket]-2.5);
   double priorSpeed=(text+width+oldPadding)/original[bucket];
   if(Math.abs(priorSpeed-speed)>1e-8) throw new AssertionError("speed");
   min=Math.min(min,blank);max=Math.max(max,blank);
   ratio=Math.max(ratio,speed/((text+40)/14.0));
   if(Math.abs(blank)>1e-8 || speed>17 || speed>=(text+40)/14.0) throw new AssertionError(width+" "+text+" "+blank+" "+speed);
   n++;
  }
  System.out.println(n+" cases, gap "+min+".."+max+" s, max ratio "+ratio);
 }
}
