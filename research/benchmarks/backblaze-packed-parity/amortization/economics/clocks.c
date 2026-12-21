#include <jni.h>
#include <time.h>
JNIEXPORT jlong JNICALL Java_qualification_Clocks_clock(JNIEnv *env,jclass type,jboolean thread) {
    (void)env; (void)type;
    struct timespec ts;
    if (clock_gettime(thread ? CLOCK_THREAD_CPUTIME_ID : CLOCK_MONOTONIC_RAW,&ts)) return -1;
    return (jlong)ts.tv_sec*1000000000+ts.tv_nsec;
}
