package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;

/** Primitive lookup for the three neighbouring signature bins per inverse step.
 * No deletes. A null slot ends the probe sequence even for the key zero. */
final class SignatureIndex<T> {
    // A set bit permits an exact lookup. Collisions only admit extra probes.
    private final long[] near=new long[1024];

    private static int bit(long key) {
        return (int)(key^(key>>>16)) & 65535;
    }

    private void mark(long key) {
        int b=bit(key);
        near[b>>>6]|=1L<<(b&63);
    }

    boolean mayContainNeighbour(long key) {
        int b=bit(key);
        return (near[b>>>6] & (1L<<(b&63)))!=0;
    }

    private long[] keys=new long[1024];
    private final List<List<T>> buckets=new ArrayList<>();
    private int[] slots=new int[keys.length];

    private int find(long key) {
        long z=(key^(key>>>16))*0x9e3779b97f4a7c15L;
        int i=(int)(z>>>32)&(keys.length-1);
        while (slots[i]!=0 && keys[i]!=key) i=(i+1)&(keys.length-1);
        return i;
    }

    List<T> get(long key) {
        int id=slots[find(key)];
        return id==0 ? null : buckets.get(id-1);
    }

    List<T> bucket(long key) {
        if (buckets.size()*2>=keys.length) {
            var oldKeys=keys;
            var oldSlots=slots;
            keys=new long[2*keys.length];
            slots=new int[keys.length];
            for (int j=0;j<oldKeys.length;j++) if (oldSlots[j]!=0) {
                int pos=find(oldKeys[j]);
                keys[pos]=oldKeys[j];
                slots[pos]=oldSlots[j];
            }
        }
        int i=find(key);
        if (slots[i]==0) {
            mark(key-1);
            mark(key);
            mark(key+1);
            keys[i]=key;
            buckets.add(new ArrayList<>(1));
            slots[i]=buckets.size();
        }
        return buckets.get(slots[i]-1);
    }
}
