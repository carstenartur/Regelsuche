import java.lang.management.*;
public class Probe {
  static native long read(int type);
  static volatile long sink;
  public static void main(String[] args) {
    var b=ManagementFactory.getThreadMXBean();
    if (args.length==0) {
      for(int i=0;i<6;i++)System.out.println(b.getCurrentThreadUserTime()+" "+b.getCurrentThreadCpuTime());
      return;
    }
    System.loadLibrary("probe");
    for (int r=-1; r<5; r++) {
      for (int type=0; type<2; type++) sample(b,r,type);
    }
  }

  private static void sample(ThreadMXBean b, int r, int type) {
      int out=0,steps=0,n=0,neg=0; long err=0,max=0,min=Long.MAX_VALUE,prev=read(type),start=System.nanoTime();
      long[] hist=new long[500000];long x=1000;
      do {
        for(int i=0;i<1600;i++)x=x*123456791L+6789;
        long lo=read(type);
        long value=type==0?b.getCurrentThreadUserTime():b.getCurrentThreadCpuTime();
        long hi=read(type);
        if(lo<0||hi<0)throw new AssertionError();
        if(value<lo||value>hi){out++;err=Math.max(err,Math.max(lo-value,value-hi));}
        long delta=hi-prev;
        if(delta>0){hist[steps++]=delta;max=Math.max(max,delta);min=Math.min(min,delta);}
        if(delta<0)neg++;
        prev=hi;n++;
      }while(System.nanoTime()-start<250000000L);
      sink=x;
      java.util.Arrays.sort(hist,0,steps);
      if(r>=0)System.out.printf("%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",Runtime.version().feature(),r,type,n,out,err,steps,neg,min,hist[steps/2],max);
  }
}
