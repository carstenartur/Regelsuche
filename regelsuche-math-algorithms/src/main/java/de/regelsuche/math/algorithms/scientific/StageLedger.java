package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Checkpoints between sequential computations. Single-threaded. Interrupted
 * atomic operations are retried, completed prefix operations are not repeated. */
public final class StageLedger<T> {
    public record Entry<T>(String name,T value,long cpuNanos) {}
    private record Step<T>(String name,Supplier<T> operation) {}
    private final List<Step<T>> steps=new ArrayList<>();
    private final List<Entry<T>> completed=new ArrayList<>();
    private long consumed;
    private boolean started;
    public void add(String name,Supplier<T> operation) {
        if(started || steps.stream().anyMatch(s->s.name.equals(name)))throw new IllegalStateException(name);
        steps.add(new Step<>(name,operation));
    }
    public T last() {
        for(int i=completed.size()-1;i>=0;i--)if(completed.get(i).value!=null)return completed.get(i).value;
        return null;
    }
    public List<Entry<T>> entries(){return List.copyOf(completed);}
    public long spent(){return consumed;}
    public boolean finished(){return completed.size()==steps.size();}
    /** Prefix reuse for counterfactual evaluation. Caller must supply the same observations. */
    public void restore(List<Entry<T>> prefix) {
        if(started || !completed.isEmpty() || prefix.size()>steps.size())throw new IllegalStateException();
        for(int i=0;i<prefix.size();i++)if(!steps.get(i).name.equals(prefix.get(i).name)
                ||prefix.get(i).cpuNanos<0)throw new IllegalArgumentException("prefix");
        completed.addAll(prefix);
        for(var e:prefix)consumed+=e.cpuNanos;
        started=true;
    }
    /** The supplied operation must be side-effect free until its result is accepted. */
    public boolean resume(LongSupplier clock,long until,int count,String omit) {
        started=true;
        while(!finished() && count-->0) {
            var step=steps.get(completed.size());
            long begin=clock.getAsLong();
            if(begin>=until)return false;
            T value=step.name.equals(omit)?null:step.operation.get();
            long end=clock.getAsLong();
            consumed+=end-begin;
            if(end>until)return false;
            completed.add(new Entry<>(step.name,value,end-begin));
        }
        return finished();
    }
}
