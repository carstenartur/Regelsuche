package qualification;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import jdk.jfr.consumer.*;

public final class Dump {
    private static String name(RecordedMethod m) {
        return m==null?"-":m.getType().getName()+"::"+m.getName();
    }

    public static void main(String[] args) throws Exception {
        System.out.println("run,kind,start_ns,end_ns,id,method,level,reason,action,phase,trial,n,arm,stack");
        for (String file:args) {
            Path path = Path.of(file);
            var events = RecordingFile.readAllEvents(path);
            var zero = events.stream().filter(e -> e.getEventType().getName().equals("study.Arm"))
                .map(RecordedEvent::getStartTime).min(Comparator.naturalOrder()).orElseThrow();
            for (RecordedEvent e:events) {
                String type = e.getEventType().getName();
                if (type.equals("jdk.DataLoss")) throw new AssertionError();
                String prefix = path.getFileName().toString().replace(".jfr","")+","+type+","
                    +Duration.between(zero,e.getStartTime()).toNanos()+","+Duration.between(zero,e.getEndTime()).toNanos()+",";
                switch(type) {
                    case "study.Arm" -> System.out.println(prefix+",,,,,"+e.getString("phase")+","+e.getInt("trial")+","+e.getInt("calls")+","+e.getInt("encoder")+",");
                    case "jdk.Compilation" -> System.out.println(prefix+e.getInt("compileId")+","+name(e.getValue("method"))+","+e.getShort("compileLevel")+","+e.getBoolean("isOsr")+","+e.getBoolean("succeded")+",,,,,");
                    case "jdk.Deoptimization" -> {
                        StringJoiner frames = new StringJoiner("|");
                        if(e.getStackTrace()!=null) for (var frame:e.getStackTrace().getFrames()) frames.add(name(frame.getMethod()));
                        System.out.println(prefix+e.getInt("compileId")+","+name(e.getValue("method"))+",,"+e.getString("reason")+","+e.getString("action")+",,,,,"+frames);
                    }
                    case "jdk.GarbageCollection" -> System.out.println(prefix+e.getInt("gcId")+",,,"+e.getString("cause")+",,,,,,");
                    default -> { }
                }
            }
        }
    }
}
