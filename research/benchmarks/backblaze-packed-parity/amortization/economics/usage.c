#define _GNU_SOURCE
#include <jni.h>
#include <sys/resource.h>
JNIEXPORT jlong JNICALL Java_qualification_ThreadTimes_systemNanos(JNIEnv *env,jclass type) {
    (void)env; (void)type;
    struct rusage usage;
    if (getrusage(RUSAGE_THREAD,&usage)) return -1;
    return (jlong)usage.ru_stime.tv_sec*1000000000LL + usage.ru_stime.tv_usec*1000LL;
}
JNIEXPORT void JNICALL Java_qualification_Pages_snapshot(JNIEnv *env,jclass type,jlongArray dest) {
    (void)type;
    struct rusage u;
    if (getrusage(RUSAGE_THREAD,&u)) return;
    jlong values[4] = { (jlong)u.ru_utime.tv_sec*1000000+u.ru_utime.tv_usec,
                        (jlong)u.ru_stime.tv_sec*1000000+u.ru_stime.tv_usec,
                        u.ru_minflt, u.ru_majflt };
    (*env)->SetLongArrayRegion(env,dest,0,4,values);
}
