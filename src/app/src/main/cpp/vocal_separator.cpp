#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <string>
#include <vector>

#include "crispasr.h"
#include "crispasr_session.h"

namespace {
void writeU16(std::ofstream& out, uint16_t value) {
    const char bytes[] = {static_cast<char>(value), static_cast<char>(value >> 8)};
    out.write(bytes, sizeof(bytes));
}
void writeU32(std::ofstream& out, uint32_t value) {
    const char bytes[] = {
        static_cast<char>(value), static_cast<char>(value >> 8),
        static_cast<char>(value >> 16), static_cast<char>(value >> 24)
    };
    out.write(bytes, sizeof(bytes));
}
bool writeWav(const char* path, const float* samples, int frames, int sampleRate) {
    if (!samples || frames <= 0) return false;
    std::ofstream out(path, std::ios::binary);
    if (!out) return false;
    const uint32_t dataBytes = static_cast<uint32_t>(frames) * 2u * 2u;
    out.write("RIFF", 4); writeU32(out, 36u + dataBytes);
    out.write("WAVEfmt ", 8); writeU32(out, 16); writeU16(out, 1);
    writeU16(out, 2); writeU32(out, sampleRate);
    writeU32(out, static_cast<uint32_t>(sampleRate * 4)); writeU16(out, 4);
    writeU16(out, 16); out.write("data", 4); writeU32(out, dataBytes);
    for (int i = 0; i < frames * 2; ++i) {
        const float v = std::clamp(samples[i], -1.0f, 1.0f);
        const auto pcm = static_cast<int16_t>(v < 0 ? v * 32768.0f : v * 32767.0f);
        writeU16(out, static_cast<uint16_t>(pcm));
    }
    return out.good();
}
void fail(JNIEnv* env, const char* message) {
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type) env->ThrowNew(type, message);
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_shark_dizzer_backend_audio_VocalSeparator_nativeSeparate(
    JNIEnv* env, jobject /* this */, jstring modelPath, jstring inputPath, jstring outputPath) {
    const char* model = env->GetStringUTFChars(modelPath, nullptr);
    const char* input = env->GetStringUTFChars(inputPath, nullptr);
    const char* output = env->GetStringUTFChars(outputPath, nullptr);
    if (!model || !input || !output) {
        fail(env, "Could not read the model or audio path.");
        return nullptr;
    }

    float *left16 = nullptr, *right16 = nullptr;
    int inputFrames = 0, inputRate = 0, channels = 0;
    int rc = crispasr_audio_load_stereo(input, &left16, &right16, &inputFrames, &inputRate, &channels);
    if (rc != 0 || !left16 || !right16 || inputFrames <= 0) {
        if (left16) crispasr_audio_free(left16);
        if (right16) crispasr_audio_free(right16);
        fail(env, "The selected audio could not be decoded.");
        goto cleanup;
    }

    {
        float *left44 = nullptr, *right44 = nullptr;
        int frames44 = 0, rightFrames44 = 0;
        rc = crispasr_audio_resample(left16, inputFrames, inputRate, 44100, &left44, &frames44);
        if (rc == 0) rc = crispasr_audio_resample(right16, inputFrames, inputRate, 44100, &right44, &rightFrames44);
        crispasr_audio_free(left16); left16 = nullptr;
        crispasr_audio_free(right16); right16 = nullptr;
        if (rc != 0 || !left44 || !right44 || frames44 <= 0 || frames44 != rightFrames44) {
            if (left44) crispasr_audio_free(left44);
            if (right44) crispasr_audio_free(right44);
            fail(env, "Could not convert the audio to 44.1 kHz stereo.");
            goto cleanup;
        }

        std::vector<float> interleaved(static_cast<size_t>(frames44) * 2);
        for (int i = 0; i < frames44; ++i) {
            interleaved[static_cast<size_t>(i) * 2] = left44[i];
            interleaved[static_cast<size_t>(i) * 2 + 1] = right44[i];
        }
        crispasr_audio_free(left44);
        crispasr_audio_free(right44);

        crispasr_session* session = crispasr_session_open(model, 4);
        if (!session) {
            fail(env, "The vocal-separation model could not be loaded.");
            goto cleanup;
        }
        const int stems = crispasr_session_separate(session, interleaved.data(), frames44);
        int vocalsIndex = -1;
        for (int i = 0; i < stems; ++i) {
            const char* name = crispasr_session_separate_stem_name(session, i);
            if (name && std::strcmp(name, "vocals") == 0) { vocalsIndex = i; break; }
        }
        int vocalFrames = 0;
        const float* vocals = vocalsIndex >= 0
            ? crispasr_session_separate_stem(session, vocalsIndex, &vocalFrames) : nullptr;
        const bool saved = stems > 0 && vocals && vocalFrames > 0 &&
            writeWav(output, vocals, vocalFrames, crispasr_session_separate_sample_rate(session));
        crispasr_session_close(session);
        if (!saved) {
            fail(env, "Separation did not return a vocal stem.");
            goto cleanup;
        }
    }

    env->ReleaseStringUTFChars(modelPath, model);
    env->ReleaseStringUTFChars(inputPath, input);
    env->ReleaseStringUTFChars(outputPath, output);
    return env->NewStringUTF(output);

cleanup:
    if (left16) crispasr_audio_free(left16);
    if (right16) crispasr_audio_free(right16);
    env->ReleaseStringUTFChars(modelPath, model);
    env->ReleaseStringUTFChars(inputPath, input);
    env->ReleaseStringUTFChars(outputPath, output);
    return nullptr;
}
