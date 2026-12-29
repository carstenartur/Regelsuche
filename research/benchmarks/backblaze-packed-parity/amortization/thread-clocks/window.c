#define _GNU_SOURCE
#include <jni.h>
#include <sys/resource.h>
JNIEXPORT jlong JNICALL Java_qualification_Windows_systemNanos(JNIEnv *env,jclass type) {
    (void)env; (void)type;
    struct rusage usage;
    if (getrusage(RUSAGE_THREAD,&usage)) return -1;
    return (jlong)usage.ru_stime.tv_sec*1000000000LL + usage.ru_stime.tv_usec*1000LL;
}
