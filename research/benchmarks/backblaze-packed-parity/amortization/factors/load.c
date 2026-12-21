#define _GNU_SOURCE
#include <pthread.h>
#include <sched.h>
#include <stdlib.h>
#include <stdint.h>
#include <unistd.h>
static void *busy(void *arg) {
    cpu_set_t set;
    CPU_ZERO(&set);
    CPU_SET((intptr_t)arg,&set);
    if (sched_setaffinity(0,sizeof(set),&set)) abort();
    unsigned long x=1;
    for (;;) __asm__ volatile("imul $13,%0,%0" : "+r"(x));
    return NULL;
}
int main(void) {
    pthread_t workers[4];
    alarm(10);
    for (intptr_t i=0;i<4;i++)
        if (pthread_create(&workers[i],NULL,busy,(void *)(i+3))) abort();
    pause();
}
