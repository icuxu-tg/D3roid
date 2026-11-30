/*
 * D3roid stage-2 native scaffold.
 *
 * This translation unit is the placeholder for libdhewm3.so. It establishes:
 *   - the JNI contract used by org.d3roid.launcher.NativeBridge
 *   - the SDL_main entry point that SDLActivity launches on its game thread
 *
 * In stage 3 this file is replaced by the real id Tech 4 core, but the JNI
 * signatures and the argument/config plumbing stay the same.
 */

#include <jni.h>

#include <android/log.h>
#include <SDL.h>

#include <string>
#include <vector>

#define LOG_TAG "D3roid"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace {

std::string g_basePath;
std::string g_savePath;
std::string g_game;
std::string g_nativeLibDir;
std::vector<std::string> g_args;

std::string ToString(JNIEnv *env, jstring value) {
    if (value == nullptr) {
        return {};
    }
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars != nullptr ? chars : "";
    if (chars != nullptr) {
        env->ReleaseStringUTFChars(value, chars);
    }
    return result;
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_org_d3roid_launcher_NativeBridge_nativeConfigure(
        JNIEnv *env, jclass /*clazz*/,
        jstring basePath, jstring savePath, jstring game,
        jstring nativeLibDir, jobjectArray argv) {
    g_basePath = ToString(env, basePath);
    g_savePath = ToString(env, savePath);
    g_game = ToString(env, game);
    g_nativeLibDir = ToString(env, nativeLibDir);

    g_args.clear();
    const jsize argc = argv != nullptr ? env->GetArrayLength(argv) : 0;
    for (jsize i = 0; i < argc; ++i) {
        auto arg = static_cast<jstring>(env->GetObjectArrayElement(argv, i));
        g_args.push_back(ToString(env, arg));
        env->DeleteLocalRef(arg);
    }

    LOGI("nativeConfigure: base=%s save=%s game=%s libs=%s argc=%d",
         g_basePath.c_str(), g_savePath.c_str(), g_game.c_str(),
         g_nativeLibDir.c_str(), static_cast<int>(g_args.size()));
}

extern "C" JNIEXPORT jboolean JNICALL
Java_org_d3roid_launcher_NativeBridge_nativeIsUiMode(
        JNIEnv * /*env*/, jclass /*clazz*/) {
    // Stage 3: query idUserInterface / game state through the engine and
    // return true while menus, PDAs and in-world terminals want an absolute
    // cursor instead of relative look input.
    return JNI_FALSE;
}

extern "C" int SDL_main(int argc, char *argv[]) {
    LOGI("SDL_main (scaffold): argc=%d", argc);
    for (int i = 0; i < argc; ++i) {
        LOGI("  argv[%d] = %s", i, argv[i] != nullptr ? argv[i] : "(null)");
    }

    SDL_SetHint(SDL_HINT_ORIENTATIONS, "LandscapeLeft LandscapeRight");

    if (SDL_Init(SDL_INIT_VIDEO | SDL_INIT_AUDIO) != 0) {
        LOGW("SDL_Init failed: %s", SDL_GetError());
        return 1;
    }

    LOGI("SDL ready: video=%s audio=%s",
         SDL_GetCurrentVideoDriver(), SDL_GetCurrentAudioDriver());

    SDL_Delay(1200);
    SDL_Quit();
    LOGI("Engine scaffold finished, handing control back to the launcher");
    return 0;
}
