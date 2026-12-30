// AAC native injection helper (Windows, x64 HotSpot).
//
// Loaded with LoadLibraryW inside a running Minecraft JVM that may have
// -XX:+DisableAttachMechanism. The helper resolves the existing JavaVM through
// JNI_GetCreatedJavaVMs, acquires a JVMTI environment (without java.lang.instrument),
// appends the AAC agent JAR to the bootstrap search path, calls
// AacAgent.nativeAttach/nativeWarmup and retransforms the loaded target classes.
// During ClassFileLoadHook it calls AacAgent.nativeTransform for target owners only.
// The DLL must stay loaded while the VM runs because the JVMTI callback points into it.
#if !defined(_WIN32_WINNT)
#define _WIN32_WINNT 0x0601
#endif
#include <windows.h>
#include <tlhelp32.h>
#include <jni.h>
#include <jvmti.h>

#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <string>
#include <vector>

namespace {

HMODULE g_module = nullptr;
JavaVM* g_vm = nullptr;
jvmtiEnv* g_jvmti = nullptr;
jclass g_agentClass = nullptr;
jmethodID g_nativeTransform = nullptr;
CRITICAL_SECTION g_logLock;
std::wstring g_baseDir;
FILE* g_log = nullptr;

thread_local int t_inHook = 0;
std::vector<std::string> g_targetOwners;
volatile LONG g_hookReady = 0;

std::wstring moduleDir(HMODULE mod) {
    wchar_t buf[MAX_PATH * 4];
    DWORD n = GetModuleFileNameW(mod, buf, (DWORD)(sizeof(buf) / sizeof(buf[0])));
    std::wstring s(buf, n);
    size_t pos = s.find_last_of(L"\\/");
    return pos == std::wstring::npos ? L"." : s.substr(0, pos);
}

std::string toUtf8(const std::wstring& w) {
    if (w.empty()) return std::string();
    int len = WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), nullptr, 0, nullptr, nullptr);
    std::string out(len, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), &out[0], len, nullptr, nullptr);
    return out;
}

void logf(const char* fmt, ...) {
    EnterCriticalSection(&g_logLock);
    if (g_log == nullptr) {
        std::wstring path = g_baseDir + L"\\aac_inject.log";
        g_log = _wfopen(path.c_str(), L"a");
    }
    if (g_log != nullptr) {
        SYSTEMTIME st;
        GetLocalTime(&st);
        fprintf(g_log, "[%02d:%02d:%02d.%03d] [aac-native] ", st.wHour, st.wMinute, st.wSecond, st.wMilliseconds);
        va_list ap;
        va_start(ap, fmt);
        vfprintf(g_log, fmt, ap);
        va_end(ap);
        fputc('\n', g_log);
        fflush(g_log);
    }
    LeaveCriticalSection(&g_logLock);
}

void logJavaException(JNIEnv* env, const char* where) {
    if (!env->ExceptionCheck()) return;
    jthrowable ex = env->ExceptionOccurred();
    env->ExceptionClear();
    if (ex == nullptr) return;
    jclass tc = env->FindClass("java/lang/Throwable");
    jmethodID toStr = tc ? env->GetMethodID(tc, "toString", "()Ljava/lang/String;") : nullptr;
    if (toStr != nullptr) {
        jstring s = reinterpret_cast<jstring>(env->CallObjectMethod(ex, toStr));
        if (env->ExceptionCheck()) { env->ExceptionClear(); s = nullptr; }
        if (s != nullptr) {
            const char* utf = env->GetStringUTFChars(s, nullptr);
            logf("exception at %s: %s", where, utf ? utf : "(null)");
            if (utf) env->ReleaseStringUTFChars(s, utf);
            env->DeleteLocalRef(s);
        }
    }
    env->DeleteLocalRef(ex);
}

std::string readAgentJarPath() {
    std::wstring cfg = g_baseDir + L"\\aac_inject.cfg";
    FILE* f = _wfopen(cfg.c_str(), L"rb");
    if (f == nullptr) return std::string();
    char buf[4096];
    size_t n = fread(buf, 1, sizeof(buf) - 1, f);
    fclose(f);
    buf[n] = '\0';
    std::string s(buf);
    while (!s.empty() && (s.back() == '\n' || s.back() == '\r' || s.back() == ' ' || s.back() == '\t')) s.pop_back();
    if (s.size() >= 3 && (unsigned char)s[0] == 0xEF && (unsigned char)s[1] == 0xBB && (unsigned char)s[2] == 0xBF) {
        s = s.substr(3);
    }
    return s;
}

std::string signatureToDotted(const char* sig) {
    if (sig == nullptr) return std::string();
    std::string s(sig);
    if (s.size() >= 2 && s[0] == 'L' && s.back() == ';') s = s.substr(1, s.size() - 2);
    for (char& c : s) {
        if (c == '/') c = '.';
    }
    return s;
}

std::string signatureToInternal(const char* sig) {
    if (sig == nullptr) return std::string();
    std::string s(sig);
    if (s.size() >= 2 && s[0] == 'L' && s.back() == ';') s = s.substr(1, s.size() - 2);
    return s;
}

bool isTargetOwner(const char* name) {
    if (name == nullptr) return false;
    for (const std::string& owner : g_targetOwners) {
        if (owner == name) return true;
    }
    return false;
}

void JNICALL classFileLoadHook(jvmtiEnv* jvmti, JNIEnv* env, jclass class_being_redefined,
                               jobject loader, const char* name, jobject protection_domain,
                               jint class_data_len, const unsigned char* class_data,
                               jint* new_class_data_len, unsigned char** new_class_data) {
    (void)class_being_redefined;
    (void)loader;
    (void)protection_domain;
    if (g_hookReady == 0 || name == nullptr || class_data_len <= 0) return;
    if (g_nativeTransform == nullptr || g_agentClass == nullptr) return;
    if (!isTargetOwner(name)) return;
    logf("hook enter %s len=%d", name, (int)class_data_len);
    if (t_inHook != 0) return;
    t_inHook = 1;
    jbyteArray input = env->NewByteArray(class_data_len);
    if (input != nullptr) {
        env->SetByteArrayRegion(input, 0, class_data_len, reinterpret_cast<const jbyte*>(class_data));
        jstring jowner = env->NewStringUTF(name);
        if (jowner != nullptr) {
            jobject output = env->CallStaticObjectMethod(g_agentClass, g_nativeTransform, jowner, input);
            if (env->ExceptionCheck()) {
                logf("nativeTransform exception for %s", name);
                logJavaException(env, "nativeTransform");
                output = nullptr;
            }
            if (output != nullptr) {
                jsize outLen = env->GetArrayLength(reinterpret_cast<jbyteArray>(output));
                unsigned char* buf = nullptr;
                if (jvmti->Allocate(outLen, &buf) == JVMTI_ERROR_NONE && buf != nullptr) {
                    env->GetByteArrayRegion(reinterpret_cast<jbyteArray>(output), 0, outLen,
                                            reinterpret_cast<jbyte*>(buf));
                    *new_class_data_len = outLen;
                    *new_class_data = buf;
                }
                env->DeleteLocalRef(output);
            }
            env->DeleteLocalRef(jowner);
        }
        env->DeleteLocalRef(input);
    }
    t_inHook = 0;
}

HMODULE findJvmModule() {
    HMODULE mod = GetModuleHandleA("jvm.dll");
    if (mod != nullptr) return mod;
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPMODULE, GetCurrentProcessId());
    if (snap == INVALID_HANDLE_VALUE) return nullptr;
    MODULEENTRY32W me;
    me.dwSize = sizeof(me);
    HMODULE found = nullptr;
    if (Module32FirstW(snap, &me)) {
        do {
            std::wstring w(me.szModule);
            if (w.size() >= 7 && _wcsicmp(w.c_str() + w.size() - 7, L"jvm.dll") == 0) {
                found = me.hModule;
                break;
            }
        } while (Module32NextW(snap, &me));
    }
    CloseHandle(snap);
    return found;
}

typedef jint(JNICALL* JNI_GetCreatedJavaVMs_t)(JavaVM**, jsize, jsize*);

DWORD runWorker() {
    InitializeCriticalSection(&g_logLock);
    g_baseDir = moduleDir(g_module);
    logf("helper loaded, pid=%lu", (unsigned long)GetCurrentProcessId());

    std::string jar = readAgentJarPath();
    if (jar.empty()) {
        logf("ERROR: missing aac_inject.cfg next to the helper DLL");
        return 1;
    }
    logf("agent jar: %s", jar.c_str());

    HMODULE jvmModule = findJvmModule();
    if (jvmModule == nullptr) {
        logf("ERROR: jvm.dll not found in target process");
        return 2;
    }
    JNI_GetCreatedJavaVMs_t getVms =
        reinterpret_cast<JNI_GetCreatedJavaVMs_t>(GetProcAddress(jvmModule, "JNI_GetCreatedJavaVMs"));
    if (getVms == nullptr) {
        logf("ERROR: JNI_GetCreatedJavaVMs not exported by jvm.dll");
        return 3;
    }
    JavaVM* vms[8];
    jsize vmCount = 0;
    if (getVms(vms, 8, &vmCount) != JNI_OK || vmCount < 1) {
        logf("ERROR: no created Java VM (count=%d)", (int)vmCount);
        return 4;
    }
    g_vm = vms[0];

    JNIEnv* env = nullptr;
    bool attached = false;
    jint res = g_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
    if (res == JNI_EDETACHED) {
        if (g_vm->AttachCurrentThread(reinterpret_cast<void**>(&env), nullptr) != JNI_OK) {
            logf("ERROR: AttachCurrentThread failed");
            return 5;
        }
        attached = true;
    } else if (res != JNI_OK) {
        logf("ERROR: GetEnv(JNI) failed: %d", (int)res);
        return 5;
    }

    if (g_vm->GetEnv(reinterpret_cast<void**>(&g_jvmti), JVMTI_VERSION_1_2) != JNI_OK) {
        logf("ERROR: GetEnv(JVMTI) failed");
        if (attached) g_vm->DetachCurrentThread();
        return 6;
    }
    logf("attached to VM, JVMTI acquired");

    jvmtiCapabilities caps;
    memset(&caps, 0, sizeof(caps));
    caps.can_retransform_classes = 1;
    jvmtiError err = g_jvmti->AddCapabilities(&caps);
    if (err != JVMTI_ERROR_NONE) {
        logf("ERROR: AddCapabilities(can_retransform_classes) failed: %d", (int)err);
        if (attached) g_vm->DetachCurrentThread();
        return 7;
    }
    logf("capabilities: can_retransform_classes");

    err = g_jvmti->AddToBootstrapClassLoaderSearch(jar.c_str());
    if (err != JVMTI_ERROR_NONE) {
        logf("WARN: AddToBootstrapClassLoaderSearch returned %d", (int)err);
    }

    jvmtiEventCallbacks callbacks;
    memset(&callbacks, 0, sizeof(callbacks));
    callbacks.ClassFileLoadHook = &classFileLoadHook;
    err = g_jvmti->SetEventCallbacks(&callbacks, (jint)sizeof(callbacks));
    if (err != JVMTI_ERROR_NONE) {
        logf("ERROR: SetEventCallbacks failed: %d", (int)err);
        if (attached) g_vm->DetachCurrentThread();
        return 8;
    }

    // Resolve dev.aac.agent.AacAgent through the system loader (delegates to bootstrap first).
    jclass clClass = env->FindClass("java/lang/ClassLoader");
    jmethodID getSys = clClass == nullptr ? nullptr
        : env->GetStaticMethodID(clClass, "getSystemClassLoader", "()Ljava/lang/ClassLoader;");
    jobject sysLoader = (getSys == nullptr) ? nullptr : env->CallStaticObjectMethod(clClass, getSys);
    if (env->ExceptionCheck()) { env->ExceptionClear(); sysLoader = nullptr; }
    jmethodID loadClass = (clClass == nullptr) ? nullptr
        : env->GetMethodID(clClass, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;");
    jstring jname = env->NewStringUTF("dev.aac.agent.AacAgent");
    jclass agent = (sysLoader != nullptr && loadClass != nullptr)
        ? reinterpret_cast<jclass>(env->CallObjectMethod(sysLoader, loadClass, jname)) : nullptr;
    if (env->ExceptionCheck()) {
        logf("ERROR: exception while loading dev.aac.agent.AacAgent");
        logJavaException(env, "loadClass");
        agent = nullptr;
    }
    if (agent == nullptr) {
        logf("ERROR: dev.aac.agent.AacAgent not found after bootstrap append");
        if (attached) g_vm->DetachCurrentThread();
        return 9;
    }
    g_agentClass = reinterpret_cast<jclass>(env->NewGlobalRef(agent));
    g_nativeTransform = env->GetStaticMethodID(g_agentClass, "nativeTransform", "(Ljava/lang/String;[B)[B");
    jmethodID mAttach = env->GetStaticMethodID(g_agentClass, "nativeAttach", "([Ljava/lang/String;)Z");
    jmethodID mTargets = env->GetStaticMethodID(g_agentClass, "nativeTargets", "()[Ljava/lang/String;");
    jmethodID mWarmup = env->GetStaticMethodID(g_agentClass, "nativeWarmup", "()V");
    if (g_nativeTransform == nullptr || mAttach == nullptr || mTargets == nullptr || mWarmup == nullptr) {
        logf("ERROR: AAC native entry points missing");
        if (env->ExceptionCheck()) env->ExceptionClear();
        if (attached) g_vm->DetachCurrentThread();
        return 10;
    }
    jmethodID mSetJar = env->GetStaticMethodID(g_agentClass, "nativeSetJar", "(Ljava/lang/String;)V");
    if (mSetJar != nullptr) {
        jstring jjar = env->NewStringUTF(jar.c_str());
        env->CallStaticVoidMethod(g_agentClass, mSetJar, jjar);
        if (env->ExceptionCheck()) {
            logf("WARN: nativeSetJar threw");
            logJavaException(env, "nativeSetJar");
        }
        env->DeleteLocalRef(jjar);
    } else if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    jint clsCount = 0;
    jclass* classes = nullptr;
    if (g_jvmti->GetLoadedClasses(&clsCount, &classes) != JVMTI_ERROR_NONE) {
        logf("ERROR: GetLoadedClasses failed");
        if (attached) g_vm->DetachCurrentThread();
        return 11;
    }
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray loadedNames = env->NewObjectArray(clsCount, stringClass, nullptr);
    std::vector<std::string> loadedInternal;
    loadedInternal.resize(clsCount);
    for (jint i = 0; i < clsCount; i++) {
        char* sig = nullptr;
        if (g_jvmti->GetClassSignature(classes[i], &sig, nullptr) == JVMTI_ERROR_NONE && sig != nullptr) {
            loadedInternal[i] = signatureToInternal(sig);
            std::string dotted = signatureToDotted(sig);
            jstring js = env->NewStringUTF(dotted.c_str());
            env->SetObjectArrayElement(loadedNames, i, js);
            env->DeleteLocalRef(js);
            g_jvmti->Deallocate(reinterpret_cast<unsigned char*>(sig));
        }
    }
    logf("calling nativeAttach");
    jboolean ok = env->CallStaticBooleanMethod(g_agentClass, mAttach, loadedNames);
    if (env->ExceptionCheck()) {
        logf("ERROR: nativeAttach threw");
        logJavaException(env, "nativeAttach");
        ok = JNI_FALSE;
    }
    logf("nativeAttach -> %s (loaded classes=%d)", ok ? "true" : "false", (int)clsCount);

    jobjectArray targets = reinterpret_cast<jobjectArray>(env->CallStaticObjectMethod(g_agentClass, mTargets));
    std::vector<jclass> toRetransform;
    if (targets != nullptr) {
        jsize targetCount = env->GetArrayLength(targets);
        for (jsize t = 0; t < targetCount; t++) {
            jstring jt = reinterpret_cast<jstring>(env->GetObjectArrayElement(targets, t));
            if (jt == nullptr) continue;
            const char* utf = env->GetStringUTFChars(jt, nullptr);
            if (utf != nullptr) {
                std::string owner(utf);
                if (!isTargetOwner(owner.c_str())) g_targetOwners.push_back(owner);
                bool found = false;
                for (jint i = 0; i < clsCount; i++) {
                    if (loadedInternal[i] == owner) {
                        jboolean modifiable = JNI_FALSE;
                        if (g_jvmti->IsModifiableClass(classes[i], &modifiable) == JVMTI_ERROR_NONE
                                && modifiable) {
                            toRetransform.push_back(classes[i]);
                        }
                        found = true;
                        break;
                    }
                }
                if (found) logf("target loaded: %s", utf);
                env->ReleaseStringUTFChars(jt, utf);
            }
            env->DeleteLocalRef(jt);
        }
        env->DeleteLocalRef(targets);
    } else if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    logf("target owners=%d loaded=%d", (int)g_targetOwners.size(), (int)toRetransform.size());

    // Warm up the Java patcher before the hook can fire: calling into Java during a
    // retransform must not load classes (ClassCircularityError otherwise).
    env->CallStaticVoidMethod(g_agentClass, mWarmup);
    if (env->ExceptionCheck()) {
        logf("WARN: nativeWarmup threw");
        logJavaException(env, "nativeWarmup");
    }

    g_hookReady = 1;
    err = g_jvmti->SetEventNotificationMode(JVMTI_ENABLE, JVMTI_EVENT_CLASS_FILE_LOAD_HOOK, nullptr);
    if (err != JVMTI_ERROR_NONE) {
        logf("ERROR: SetEventNotificationMode(ClassFileLoadHook) failed: %d", (int)err);
        if (attached) g_vm->DetachCurrentThread();
        return 12;
    }
    jint retransformError = 0;
    if (!toRetransform.empty()) {
        // Retransform one class at a time: one class that fails verification must not block
        // the core Minecraft tick/render hooks from being installed.
        int okCount = 0;
        int failedCount = 0;
        for (size_t i = 0; i < toRetransform.size(); i++) {
            jclass cls = toRetransform[i];
            std::string owner = "(unknown)";
            char* sig = nullptr;
            if (g_jvmti->GetClassSignature(cls, &sig, nullptr) == JVMTI_ERROR_NONE && sig != nullptr) {
                owner = signatureToInternal(sig);
                g_jvmti->Deallocate(reinterpret_cast<unsigned char*>(sig));
            }
            err = g_jvmti->RetransformClasses(1, &cls);
            if (err == JVMTI_ERROR_NONE) {
                okCount++;
                logf("RetransformClasses %s -> OK", owner.c_str());
            } else {
                failedCount++;
                logf("WARN: RetransformClasses %s -> error %d", owner.c_str(), (int)err);
            }
        }
        logf("RetransformClasses summary: ok=%d failed=%d total=%d",
             okCount, failedCount, (int)toRetransform.size());
        if (okCount == 0 && failedCount > 0) retransformError = 13;
    } else {
        logf("no loaded AAC target classes to retransform");
    }
    if (env->ExceptionCheck()) env->ExceptionClear();

    for (jint i = 0; i < clsCount; i++) {
        if (classes[i] != nullptr) env->DeleteLocalRef(classes[i]);
    }
    g_jvmti->Deallocate(reinterpret_cast<unsigned char*>(classes));
    env->DeleteLocalRef(loadedNames);
    if (attached) g_vm->DetachCurrentThread();
    return retransformError;
}

DWORD WINAPI worker(LPVOID) {
    DWORD result = runWorker();
    logf("result=%s code=%lu", result == 0 ? "OK" : "FAIL", (unsigned long)result);
    logf("done");
    return result;
}

}  // namespace

BOOL WINAPI DllMain(HINSTANCE instance, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        g_module = instance;
        DisableThreadLibraryCalls(instance);
        // Do as little as possible under the loader lock: initialization happens on the worker.
        HANDLE thread = CreateThread(nullptr, 0, worker, nullptr, 0, nullptr);
        if (thread != nullptr) CloseHandle(thread);
    }
    return TRUE;
}
