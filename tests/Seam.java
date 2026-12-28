import com.example.ytmwidget.WaveMath;
public class Seam {
 public static void main(String[] args){
  for(int layer=0;layer<3;layer++){
   int n=layer==2?43:37;
   double max=0,seam=0,repeat=0;
   for(int x=0;x<=320;x++){
    float first=WaveMath.INSTANCE.height(layer,x,0,n);
    if(first!=WaveMath.INSTANCE.height(layer,x,n,n))throw new AssertionError("closure");
    for(int j=0;j<n;j++){
     float a=WaveMath.INSTANCE.height(layer,x,j,n);
     float b=WaveMath.INSTANCE.height(layer,x,(j+1)%n,n);
     if(a<0||a>12) throw new AssertionError("height");
     max=Math.max(max,Math.abs(a-b));
     if(j==n-1) seam=Math.max(seam,Math.abs(a-b));
    }
   }
   double right=0,left=0;
   for(int j=0;j<n;j++)for(int x=3;x<=317;x++){
    double next=WaveMath.INSTANCE.height(layer,x,(j+1)%n,n);
    right+=Math.pow(next-WaveMath.INSTANCE.height(layer,x-2,j,n),2);
    left+=Math.pow(next-WaveMath.INSTANCE.height(layer,x+2,j,n),2);
   }
   if(right>=left)throw new AssertionError("direction");
   System.out.println("rightward fit "+right+" vs reverse "+left);
   if(seam>.87 || max>.87)throw new AssertionError("jump");
   System.out.println("layer "+layer+" wrap="+seam+" all="+max);
  }
 }
}
