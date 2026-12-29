// SPDX-License-Identifier: MIT
#include <jni.h>
#include <string.h>
#include "tinyasr.h"

static void fail(JNIEnv *env, const char *reason) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass error = (*env)->FindClass(env, "java/io/IOException");
    if (error) (*env)->ThrowNew(env, error, reason);
}

JNIEXPORT jint JNICALL Java_creatorfilter_speech_TinyAsr_version(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    return (jint)tinyasr_version();
}

JNIEXPORT void JNICALL Java_creatorfilter_speech_TinyAsr_recognize(
        JNIEnv *env, jclass type, jstring modelPath, jstring vadPath, jstring language,
        jshortArray samples, jint count, jobject receiver) {
    (void)type;
    if (!modelPath || !vadPath || !language || !samples || !receiver || count <= 0 ||
            count > (*env)->GetArrayLength(env, samples) || count > 300 * 16000) {
        fail(env, "Invalid speech input");
        return;
    }
    jclass target = (*env)->GetObjectClass(env, receiver);
    if (!target) return;
    jmethodID send = (*env)->GetMethodID(env, target, "accept", "(Ljava/lang/Object;)V");
    if (!send) return;

    char err[512];
    const char *asr = (*env)->GetStringUTFChars(env, modelPath, NULL);
    if (!asr) return;
    const char *vad = (*env)->GetStringUTFChars(env, vadPath, NULL);
    tinyasr_models *models = NULL;
    if (vad) {
        models = tinyasr_load_file(asr, vad, err, sizeof err);
        (*env)->ReleaseStringUTFChars(env, vadPath, vad);
    }
    (*env)->ReleaseStringUTFChars(env, modelPath, asr);
    if (!models) {
        fail(env, "Cannot load speech model");
        return;
    }
    tinyasr_set_threads(models, 2);
    const char *lang = (*env)->GetStringUTFChars(env, language, NULL);
    tinyasr_file *file = NULL;
    if (lang) {
        file = tinyasr_file_new(models, lang, 4, err, sizeof err);
        (*env)->ReleaseStringUTFChars(env, language, lang);
    }
    if (!file) {
        fail(env, "Cannot initialize transcription");
        goto done;
    }

    // Copy bounded slices instead of pinning the full Java array while inference runs.
    jshort frame[4000];
    float pcm[4000];
    for (jint pos = 0; pos < count;) {
        (*env)->CallVoidMethod(env, receiver, send, (jobject)NULL);
        if ((*env)->ExceptionCheck(env)) goto done;
        jint length = count - pos < 4000 ? count - pos : 4000;
        (*env)->GetShortArrayRegion(env, samples, pos, length, frame);
        if ((*env)->ExceptionCheck(env)) goto done;
        for (jint i = 0; i < length; i++) pcm[i] = frame[i] / 32768.0f;
        tinyasr_file_push(file, pcm, (size_t)length);
        pos += length;
        if (pos == count) tinyasr_file_finish(file);

        const char *json;
        while ((json = tinyasr_file_next(file)) != NULL) {
            jsize bytes = (jsize)strlen(json);
            jbyteArray result = (*env)->NewByteArray(env, bytes);
            if (!result) goto done;
            (*env)->SetByteArrayRegion(env, result, 0, bytes, (const jbyte *)json);
            if ((*env)->ExceptionCheck(env)) goto done;
            (*env)->CallVoidMethod(env, receiver, send, result);
            (*env)->DeleteLocalRef(env, result);
            if ((*env)->ExceptionCheck(env)) goto done;
        }
    }
done:
    tinyasr_file_free(file);
    tinyasr_free(models);
}
