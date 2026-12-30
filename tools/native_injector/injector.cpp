#ifndef _WIN32_WINNT
#define _WIN32_WINNT 0x0601
#endif
// AAC native injector: LoadLibraryW the helper DLL into a running JVM.
// Usage: Injector.exe --pid <pid> --dll <aac_inject.dll> [--jar <aac-agent.jar>]
// Writes aac_inject.cfg next to the DLL (agent jar path), clears aac_inject.log,
// injects, then waits for the helper worker to report "done" and prints the log.
#include <windows.h>

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <string>
#include <vector>

std::wstring dirName(const std::wstring& path) {
    size_t pos = path.find_last_of(L"\\/");
    return pos == std::wstring::npos ? L"." : path.substr(0, pos);
}

std::string toUtf8(const std::wstring& w) {
    if (w.empty()) return std::string();
    int len = WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), nullptr, 0, nullptr, nullptr);
    std::string out(len, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), &out[0], len, nullptr, nullptr);
    return out;
}

bool fileExists(const std::wstring& path) {
    DWORD a = GetFileAttributesW(path.c_str());
    return a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_DIRECTORY) == 0;
}

std::string readFile(const std::wstring& path) {
    FILE* f = _wfopen(path.c_str(), L"rb");
    if (f == nullptr) return std::string();
    std::string out;
    char buf[4096];
    size_t n;
    while ((n = fread(buf, 1, sizeof(buf), f)) > 0) out.append(buf, n);
    fclose(f);
    return out;
}

bool writeFile(const std::wstring& path, const std::string& data, bool append) {
    FILE* f = _wfopen(path.c_str(), append ? L"ab" : L"wb");
    if (f == nullptr) return false;
    fwrite(data.data(), 1, data.size(), f);
    fclose(f);
    return true;
}

int wmain(int argc, wchar_t** argv) {
    int pid = 0;
    std::wstring dll;
    std::wstring jar;
    for (int i = 1; i < argc; i++) {
        std::wstring a = argv[i];
        if (a == L"--pid" && i + 1 < argc) {
            pid = _wtoi(argv[++i]);
        } else if (a == L"--dll" && i + 1 < argc) {
            dll = argv[++i];
        } else if (a == L"--jar" && i + 1 < argc) {
            jar = argv[++i];
        } else {
            fwprintf(stderr, L"unknown argument: %ls\n", a.c_str());
            return 2;
        }
    }
    if (pid <= 0 || dll.empty()) {
        fwprintf(stderr, L"usage: Injector.exe --pid <pid> --dll <aac_inject.dll> [--jar <aac-agent.jar>]\n");
        return 2;
    }
    wchar_t fullDllBuf[MAX_PATH * 4];
    if (GetFullPathNameW(dll.c_str(), MAX_PATH * 4, fullDllBuf, nullptr) == 0 || !fileExists(fullDllBuf)) {
        fwprintf(stderr, L"error: DLL not found: %ls\n", dll.c_str());
        return 2;
    }
    std::wstring fullDll(fullDllBuf);
    std::wstring dir = dirName(fullDll);
    if (!jar.empty()) {
        wchar_t fullJarBuf[MAX_PATH * 4];
        if (GetFullPathNameW(jar.c_str(), MAX_PATH * 4, fullJarBuf, nullptr) == 0 || !fileExists(fullJarBuf)) {
            fwprintf(stderr, L"error: agent JAR not found: %ls\n", jar.c_str());
            return 2;
        }
        std::string jarUtf8 = toUtf8(std::wstring(fullJarBuf));
        if (!writeFile(dir + L"\\aac_inject.cfg", jarUtf8, false)) {
            fwprintf(stderr, L"error: cannot write aac_inject.cfg in %ls\n", dir.c_str());
            return 2;
        }
    } else if (!fileExists(dir + L"\\aac_inject.cfg")) {
        fwprintf(stderr, L"error: no --jar given and aac_inject.cfg is missing next to the DLL\n");
        return 2;
    }
    std::wstring logPath = dir + L"\\aac_inject.log";
    writeFile(logPath, std::string(), false);

    DWORD access = PROCESS_CREATE_THREAD | PROCESS_QUERY_INFORMATION | PROCESS_VM_OPERATION
                 | PROCESS_VM_WRITE | PROCESS_VM_READ | SYNCHRONIZE;
    HANDLE proc = OpenProcess(access, FALSE, (DWORD)pid);
    if (proc == nullptr) {
        fprintf(stderr, "error: OpenProcess(%d) failed: %lu\n", pid, (unsigned long)GetLastError());
        return 3;
    }
    SIZE_T bytes = (fullDll.size() + 1) * sizeof(wchar_t);
    LPVOID remote = VirtualAllocEx(proc, nullptr, bytes, MEM_COMMIT | MEM_RESERVE, PAGE_READWRITE);
    if (remote == nullptr) {
        fprintf(stderr, "error: VirtualAllocEx failed: %lu\n", (unsigned long)GetLastError());
        CloseHandle(proc);
        return 4;
    }
    if (!WriteProcessMemory(proc, remote, fullDll.c_str(), bytes, nullptr)) {
        fprintf(stderr, "error: WriteProcessMemory failed: %lu\n", (unsigned long)GetLastError());
        VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
        CloseHandle(proc);
        return 4;
    }
    HMODULE kernel32 = GetModuleHandleW(L"kernel32.dll");
    FARPROC loadLibrary = kernel32 == nullptr ? nullptr : GetProcAddress(kernel32, "LoadLibraryW");
    if (loadLibrary == nullptr) {
        fprintf(stderr, "error: LoadLibraryW is unavailable in kernel32.dll\n");
        VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
        CloseHandle(proc);
        return 5;
    }
    HANDLE thread = CreateRemoteThread(proc, nullptr, 0,
        reinterpret_cast<LPTHREAD_START_ROUTINE>(loadLibrary), remote, 0, nullptr);
    if (thread == nullptr) {
        fprintf(stderr, "error: CreateRemoteThread failed: %lu\n", (unsigned long)GetLastError());
        VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
        CloseHandle(proc);
        return 5;
    }
    DWORD wait = WaitForSingleObject(thread, 30000);
    DWORD waitError = wait == WAIT_FAILED ? GetLastError() : ERROR_SUCCESS;
    DWORD moduleBase = 0;
    BOOL gotExitCode = wait == WAIT_OBJECT_0 && GetExitCodeThread(thread, &moduleBase);
    CloseHandle(thread);
    // A timed-out loader thread may still be reading this path. The target owns
    // the allocation until it exits, so only release it after confirmed completion.
    if (wait == WAIT_OBJECT_0) VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
    DWORD processWait = WaitForSingleObject(proc, 0);
    CloseHandle(proc);
    if (processWait == WAIT_OBJECT_0) {
        fprintf(stderr, "error: target process exited while loading the helper\n");
        return 6;
    }
    if (wait != WAIT_OBJECT_0 || !gotExitCode || moduleBase == 0) {
        fprintf(stderr, "error: LoadLibraryW remote thread failed (wait=%lu module=%lu err=%lu)\n",
                (unsigned long)wait, (unsigned long)moduleBase,
                (unsigned long)(waitError != ERROR_SUCCESS ? waitError : GetLastError()));
        return 6;
    }
    printf("helper loaded (module=0x%lx); waiting for worker...\n", (unsigned long)moduleBase);
    // The helper worker runs asynchronously; wait until it reports "done" or times out.
    std::string content;
    bool terminal = false;
    bool targetExited = false;
    HANDLE target = OpenProcess(SYNCHRONIZE, FALSE, (DWORD)pid);
    for (int i = 0; i < 100; i++) {
        if (target != nullptr && WaitForSingleObject(target, 200) == WAIT_OBJECT_0) {
            targetExited = true;
            break;
        }
        if (target == nullptr) Sleep(200);
        content = readFile(logPath);
        if (content.find("result=OK") != std::string::npos ||
                content.find("result=FAIL") != std::string::npos) {
            terminal = true;
            break;
        }
    }
    if (target != nullptr) CloseHandle(target);
    fputs(content.c_str(), stdout);
    if (targetExited) {
        fprintf(stderr, "error: target process exited before helper completion\n");
        return 7;
    }
    if (!terminal) {
        fprintf(stderr, "error: helper worker did not report completion\n");
        return 7;
    }
    if (content.find("result=OK") == std::string::npos || content.find("ERROR") != std::string::npos) {
        return 8;
    }
    return 0;
}
