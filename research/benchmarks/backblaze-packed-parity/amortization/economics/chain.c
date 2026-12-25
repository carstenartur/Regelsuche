#include <jni.h>
#include <stdint.h>
/* Dependent multiplies: fixed work, independent of the Java compiler. */
JNIEXPORT jlong JNICALL Java_qualification_Payback_chain(JNIEnv *env, jclass type, jlong value) {
    (void)env; (void)type;
    for (unsigned i=0;i<8192;i++) {
        __asm__ volatile(".rept 16\n imul $13,%0,%0\n .endr" : "+r"(value));
    }
    return value;
}
