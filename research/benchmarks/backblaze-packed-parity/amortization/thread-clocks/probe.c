#include <jni.h>
#include <time.h>
JNIEXPORT jlong JNICALL Java_Probe_read(JNIEnv *e,jclass c,jint type){
struct timespec t;
if(clock_gettime(type?CLOCK_THREAD_CPUTIME_ID:(clockid_t)-3,&t))return -1;
return (long)t.tv_sec*1000000000+t.tv_nsec;
}
