#define _GNU_SOURCE
#include "qualification_Worker.h"
#include <linux/perf_event.h>
#include <sys/resource.h>
#include <sys/syscall.h>
#include <unistd.h>

/* One JMH worker per fork. No inheritance from the requesting thread. */
static _Thread_local int fd[5] = {-1,-1,-1,-1,-1};
static const unsigned events[] = {PERF_COUNT_SW_TASK_CLOCK, PERF_COUNT_HW_CPU_CYCLES,
    PERF_COUNT_HW_INSTRUCTIONS, PERF_COUNT_HW_CACHE_MISSES, PERF_COUNT_HW_REF_CPU_CYCLES};

JNIEXPORT void JNICALL Java_qualification_Worker_start(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    for (int i=0;i<5;i++) {
        struct perf_event_attr a = {
            .size = sizeof(a), .type = i ? PERF_TYPE_HARDWARE : PERF_TYPE_SOFTWARE,
            .config = events[i], .exclude_kernel = 1, .exclude_hv = 1,
            .read_format = PERF_FORMAT_TOTAL_TIME_ENABLED | PERF_FORMAT_TOTAL_TIME_RUNNING
        };
        fd[i] = syscall(SYS_perf_event_open,&a,0,-1,-1,0);
    }
}

JNIEXPORT void JNICALL Java_qualification_Worker_snapshot(JNIEnv *env, jclass type, jlongArray out) {
    (void)type;
    jlong data[9] = {-1,-1,-1,-1,-1,-1,-1,-1,-1};
    for (int i=0;i<5;i++) {
        struct { unsigned long long value, enabled, running; } item;
        if (fd[i]>=0 && read(fd[i],&item,sizeof(item))==(ssize_t)sizeof(item)
                && item.enabled==item.running && item.running>0)
            data[i] = (jlong)item.value;
    }
    struct rusage usage;
    if (getrusage(RUSAGE_THREAD,&usage)==0) {
        data[5] = usage.ru_nvcsw;
        data[6] = usage.ru_nivcsw;
        data[7] = usage.ru_minflt;
        data[8] = usage.ru_majflt;
    }
    (*env)->SetLongArrayRegion(env,out,0,9,data);
}

JNIEXPORT void JNICALL Java_qualification_Worker_stop(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    for (int i=0;i<5;i++) {
        if (fd[i]>=0) close(fd[i]);
        fd[i] = -1;
    }
}
