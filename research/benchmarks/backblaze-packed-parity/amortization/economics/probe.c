#include <linux/perf_event.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <stdio.h>
int main(void){
 int events[]={PERF_COUNT_HW_CPU_CYCLES,PERF_COUNT_HW_REF_CPU_CYCLES,PERF_COUNT_HW_CACHE_MISSES};
 for(int i=0;i<3;i++){
 struct perf_event_attr a={.size=sizeof(a),.type=PERF_TYPE_HARDWARE,.config=events[i],.exclude_kernel=1,.exclude_hv=1};
 int fd=syscall(SYS_perf_event_open,&a,0,-1,-1,0);
 if(fd<0) perror(i==0?"cycles":i==1?"ref-cycles":"cache misses");else {puts("available");close(fd);}
 }}
