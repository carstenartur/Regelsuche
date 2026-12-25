#define _GNU_SOURCE
#include <errno.h>
#include <linux/perf_event.h>
#include <stdio.h>
#include <string.h>
#include <sys/syscall.h>
#include <unistd.h>

/* Current thread, user mode only. Probe one event at a time. */
static int probe(const char *name, unsigned type, unsigned config) {
    struct perf_event_attr a = {
        .size = sizeof(a), .type = type, .config = config,
        .exclude_kernel = 1, .exclude_hv = 1
    };
    int fd = syscall(SYS_perf_event_open, &a, 0, -1, -1, 0);
    if (fd < 0) {
        int err = errno;
        printf("%s,open,%d,%s\n",name,err,strerror(err));
        return 1;
    }
    volatile unsigned long dummy = 1;
    for (unsigned i=1;i<200000;i++) dummy = dummy*33+i;
    unsigned long long value = 0;
    ssize_t n = read(fd,&value,sizeof(value));
    int err = n < 0 ? errno : 0;
    close(fd);
    if (n != (ssize_t)sizeof(value)) {
        printf("%s,read,%d,%s\n",name,err,err ? strerror(err) : "short read");
        return 1;
    }
    printf("%s,read,0,%llu\n",name,value);
    return 0;
}

int main(void) {
    puts("event,stage,errno,result");
    int failed = probe("cycles",PERF_TYPE_HARDWARE,PERF_COUNT_HW_CPU_CYCLES);
    failed |= probe("instructions",PERF_TYPE_HARDWARE,PERF_COUNT_HW_INSTRUCTIONS);
    failed |= probe("cache-misses",PERF_TYPE_HARDWARE,PERF_COUNT_HW_CACHE_MISSES);
    failed |= probe("ref-cycles",PERF_TYPE_HARDWARE,PERF_COUNT_HW_REF_CPU_CYCLES);
    probe("task-clock",PERF_TYPE_SOFTWARE,PERF_COUNT_SW_TASK_CLOCK);
    probe("context-switches",PERF_TYPE_SOFTWARE,PERF_COUNT_SW_CONTEXT_SWITCHES);
    probe("cpu-migrations",PERF_TYPE_SOFTWARE,PERF_COUNT_SW_CPU_MIGRATIONS);
    probe("page-faults",PERF_TYPE_SOFTWARE,PERF_COUNT_SW_PAGE_FAULTS);
    return failed;
}
