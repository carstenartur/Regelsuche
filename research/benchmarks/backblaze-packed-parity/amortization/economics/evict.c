#include <jni.h>
#include <emmintrin.h>
#include <stdint.h>
/* Only the benchmark's own Java arrays. Fail if the VM supplies a copy. */
JNIEXPORT jboolean JNICALL Java_qualification_Locality_touch(JNIEnv *env, jclass type,
        jintArray row, jboolean evict) {
    (void)type;
    jboolean copied;
    jsize n = (*env)->GetArrayLength(env,row);
    jint *p = (*env)->GetPrimitiveArrayCritical(env,row,&copied);
    if (!p) return JNI_FALSE;
    volatile jint value = 0;
    for (jsize i=0;i<n;i+=16) {
        if (evict) _mm_clflush(p+i);
        else value ^= p[i];
    }
    if (evict) _mm_clflush(p+n-1);
    else value ^= p[n-1];
    _mm_mfence();
    (*env)->ReleasePrimitiveArrayCritical(env,row,p,JNI_ABORT);
    return !copied;
}
