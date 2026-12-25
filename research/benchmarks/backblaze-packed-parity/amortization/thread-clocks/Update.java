import java.lang.management.*;
public class Update {
 static volatile long s;
 public static void main(String[] args){
  var b=ManagementFactory.getThreadMXBean();long x=771;
  for(int r=-1;r<3;r++) for(int work:new int[]{0,20000}){
    long last=b.getCurrentThreadUserTime(),prev=System.nanoTime(),start=prev;
    long[] delta=new long[100000];long[] duration=delta.clone();
    int steps=0;long calls=0,sum=0;
    for(;;){
      for(int j=0;j<work;j++) x=x*123456791+145;
      long z=b.getCurrentThreadUserTime(),t=System.nanoTime();
      calls++;
      if(z>last){delta[steps]=z-last;sum+=z-last;duration[steps++]=t-prev;prev=t;last=z;}
      if(t-start>=400000000L)break;
    }
    s=x;java.util.Arrays.sort(delta,0,steps);java.util.Arrays.sort(duration,0,steps);
    if(r>=0)System.out.printf("%d,%d,%d,%d,%d,%d,%d,%d,%d%n",Runtime.version().feature(),r,work,calls,steps,delta[steps/2],duration[steps/2],duration[steps-1],sum);
  }
 }
}
