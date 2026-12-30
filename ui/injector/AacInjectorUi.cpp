// AAC Injector GUI (Windows, x64).
// Detects running Minecraft/Lunar/CheatBreaker Java processes, shows them in a list and injects
// the AAC agent into the selected process through aac_inject.dll (JNI + JVMTI, no Attach API).
#ifndef _WIN32_WINNT
#define _WIN32_WINNT 0x0601
#endif
#include <windows.h>
#include <tlhelp32.h>
#include <shellapi.h>
#include <objidl.h>
#include <gdiplus.h>

#include <math.h>
#include <stdarg.h>

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include <algorithm>
#include <string>
#include <vector>

#ifndef PROCESS_QUERY_LIMITED_INFORMATION
#define PROCESS_QUERY_LIMITED_INFORMATION 0x1000
#endif

namespace {

const wchar_t* kAppTitle = L"AAC Injector \u00b7 Aether Assist Client";
const UINT WM_APP_INJECT_DONE = WM_APP + 1;
const UINT_PTR kTimer = 1;
const int kTimerIntervalMs = 33;      // ~30 FPS while progress is animating
const int kIdleTimerIntervalMs = 1500;
const int kErrorTimerIntervalMs = 250;
const int kSuccessOverlayDuration = 68; // ~2.2s success transition overlay

struct ClientInfo {
    DWORD pid = 0;
    std::wstring name;
    std::wstring status;
    std::wstring detail;
};

struct InjectJob {
    HWND hwnd = nullptr;
    DWORD pid = 0;
    std::wstring dll;
    std::wstring jar;
};

struct InjectOutcome {
    bool ok = false;
    std::wstring text;
};

std::vector<ClientInfo> g_clients;
bool g_busy = false;
int g_selectedPid = 0;
int g_listScroll = 0;
int g_hoverRow = -1;
int g_hoverAction = 0;
int g_pressedAction = 0;
int g_phase = 0;
int g_timerTicks = 0;
int g_statusKind = 0; // 0 info, 1 success, 2 error
std::wstring g_statusText;
bool g_attemptFailed = false;
DWORD g_attemptFailedPid = 0;
std::wstring g_attemptFailedName;
std::wstring g_attemptShortCause;
bool g_keyboardNav = false;
float g_mouseX = -1.0f;
float g_mouseY = -1.0f;
std::wstring g_paintTooltip;
volatile LONG g_injectStage = 0; // 0..5 updated from worker thread
float g_visualProgress = 0.08f;
int g_successOverlayTicks = 0;
DWORD g_activeTargetPid = 0;
std::wstring g_activeTargetName;
float g_scale = 1.0f;
ULONG_PTR g_gdiplusToken = 0;
Gdiplus::FontFamily* g_fontFamily = nullptr;
Gdiplus::FontFamily* g_fontFamilyLatin = nullptr;
Gdiplus::FontFamily* g_fontFamilyLatinSemi = nullptr;

std::wstring toLower(std::wstring s) {
    for (wchar_t& c : s) {
        if (c >= L'A' && c <= L'Z') c = (wchar_t)(c - L'A' + L'a');
    }
    return s;
}

std::string toUtf8(const std::wstring& w) {
    if (w.empty()) return std::string();
    int len = WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), nullptr, 0, nullptr, nullptr);
    std::string out(len, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), &out[0], len, nullptr, nullptr);
    return out;
}

std::wstring exeDir() {
    wchar_t buf[MAX_PATH * 4];
    DWORD n = GetModuleFileNameW(nullptr, buf, (DWORD)(sizeof(buf) / sizeof(buf[0])));
    std::wstring s(buf, n);
    size_t pos = s.find_last_of(L"\\/");
    return pos == std::wstring::npos ? L"." : s.substr(0, pos);
}

bool fileExists(const std::wstring& path) {
    DWORD a = GetFileAttributesW(path.c_str());
    return a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_DIRECTORY) == 0;
}

std::wstring fullPath(const std::wstring& path) {
    wchar_t buf[MAX_PATH * 4];
    if (GetFullPathNameW(path.c_str(), (DWORD)(sizeof(buf) / sizeof(buf[0])), buf, nullptr) == 0) {
        return path;
    }
    return std::wstring(buf);
}

std::wstring format(const wchar_t* fmt, ...) {
    wchar_t buf[1024];
    buf[0] = 0;
    va_list ap;
    va_start(ap, fmt);
    int n = _vsnwprintf(buf, _countof(buf) - 1, fmt, ap);
    va_end(ap);
    buf[_countof(buf) - 1] = 0;
    if (n < 0) buf[0] = 0;
    return std::wstring(buf);
}

typedef LONG(NTAPI* NtQueryInformationProcess_t)(HANDLE, ULONG, PVOID, ULONG, PULONG);

struct ProcessBasicInformation {
    PVOID Reserved1;
    PVOID PebBaseAddress;
    PVOID Reserved2[2];
    ULONG_PTR UniqueProcessId;
    PVOID Reserved3;
};

// Reads the target process command line through the PEB (x64 layout).
std::wstring readCommandLine(DWORD pid) {
    HANDLE proc = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION | PROCESS_VM_READ, FALSE, pid);
    if (proc == nullptr) return L"";
    std::wstring result;
    HMODULE ntdll = GetModuleHandleW(L"ntdll.dll");
    NtQueryInformationProcess_t ntQuery = ntdll == nullptr ? nullptr
        : (NtQueryInformationProcess_t)GetProcAddress(ntdll, "NtQueryInformationProcess");
    ProcessBasicInformation pbi;
    memset(&pbi, 0, sizeof(pbi));
    if (ntQuery != nullptr && ntQuery(proc, 0, &pbi, sizeof(pbi), nullptr) == 0 && pbi.PebBaseAddress != nullptr) {
        unsigned char* peb = (unsigned char*)pbi.PebBaseAddress;
        PVOID params = nullptr;
        if (ReadProcessMemory(proc, peb + 0x20, &params, sizeof(params), nullptr) && params != nullptr) {
            USHORT len = 0;
            PWSTR buf = nullptr;
            if (ReadProcessMemory(proc, (unsigned char*)params + 0x70, &len, sizeof(len), nullptr)
                    && ReadProcessMemory(proc, (unsigned char*)params + 0x78, &buf, sizeof(buf), nullptr)
                    && len > 0 && len < 32767 && buf != nullptr) {
                std::vector<wchar_t> w(len / 2 + 1);
                SIZE_T got = 0;
                if (ReadProcessMemory(proc, buf, w.data(), len, &got) && got >= 2) {
                    w[len / 2] = 0;
                    result = w.data();
                }
            }
        }
    }
    CloseHandle(proc);
    return result;
}

bool moduleContains(DWORD pid, const wchar_t* namePart) {
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPMODULE | TH32CS_SNAPMODULE32, pid);
    if (snap == INVALID_HANDLE_VALUE) return false;
    MODULEENTRY32W me;
    me.dwSize = sizeof(me);
    bool found = false;
    if (Module32FirstW(snap, &me)) {
        do {
            if (toLower(me.szModule).find(toLower(namePart)) != std::wstring::npos) {
                found = true;
                break;
            }
        } while (Module32NextW(snap, &me));
    }
    CloseHandle(snap);
    return found;
}

std::wstring readExePath(DWORD pid) {
    HANDLE proc = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, FALSE, pid);
    if (proc == nullptr) return L"";
    wchar_t buf[MAX_PATH * 4];
    DWORD size = (DWORD)(sizeof(buf) / sizeof(buf[0]));
    std::wstring result;
    if (QueryFullProcessImageNameW(proc, 0, buf, &size)) result.assign(buf, size);
    CloseHandle(proc);
    return result;
}

ClientInfo classify(DWORD pid, const std::wstring& exeName, const std::wstring& cmd, const std::wstring& exePath) {
    ClientInfo c;
    c.pid = pid;
    std::wstring lower = toLower(cmd + L" | " + exePath + L" | " + exeName);
    if (lower.find(L"aac-agent.jar") != std::wstring::npos || moduleContains(pid, L"aac_inject.dll")) {
        c.status = L"已注入";
    } else {
        c.status = L"未注入";
    }
    bool lunar = lower.find(L"lunarclient") != std::wstring::npos || lower.find(L"lunar client") != std::wstring::npos
            || lower.find(L"moonsworth") != std::wstring::npos || lower.find(L"genesis") != std::wstring::npos;
    bool cb = lower.find(L"cheatbreaker") != std::wstring::npos;
    bool mc = lower.find(L"minecraft") != std::wstring::npos || lower.find(L"net.minecraft.client.main") != std::wstring::npos
            || lower.find(L"forge") != std::wstring::npos || lower.find(L"optifine") != std::wstring::npos
            || lower.find(L"1.8.9") != std::wstring::npos;
    if (cb) {
        c.name = L"CheatBreaker 1.8.9";
    } else if (lunar) {
        c.name = L"Lunar Client 1.8.9";
    } else if (mc) {
        c.name = L"Minecraft 1.8.9";
        if (lower.find(L"forge") != std::wstring::npos) c.name += L" (Forge)";
        else if (lower.find(L"optifine") != std::wstring::npos) c.name += L" (OptiFine)";
    } else if (cmd.empty() && (moduleContains(pid, L"minecraft") || moduleContains(pid, L"lunar") || moduleContains(pid, L"cheatbreaker"))) {
        c.name = lower.find(L"lunar") != std::wstring::npos ? L"Lunar Client 1.8.9" : (lower.find(L"cheatbreaker") != std::wstring::npos ? L"CheatBreaker 1.8.9" : L"Minecraft 1.8.9");
    } else {
        c.name.clear(); // not a recognised Minecraft client; hidden from the list
    }
    std::wstring detail = cmd.empty() ? exeName : cmd;
    if (detail.size() > 130) detail = detail.substr(0, 127) + L"...";
    c.detail = detail;
    return c;
}

bool isJavaExe(const std::wstring& name) {
    std::wstring n = toLower(name);
    return n == L"java.exe" || n == L"javaw.exe" || n == L"java" || n == L"javaw";
}

std::vector<ClientInfo> scanClientsData() {
    std::vector<ClientInfo> out;
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return out;
    PROCESSENTRY32W pe;
    pe.dwSize = sizeof(pe);
    if (Process32FirstW(snap, &pe)) {
        do {
            if (pe.th32ProcessID == 0 || pe.th32ProcessID == 4) continue;
            if (!isJavaExe(pe.szExeFile)) continue;
            std::wstring cmd = readCommandLine(pe.th32ProcessID);
            std::wstring exePath = readExePath(pe.th32ProcessID);
            ClientInfo info = classify(pe.th32ProcessID, pe.szExeFile, cmd, exePath);
            if (info.name.empty()) continue; // only show recognised Minecraft clients
            out.push_back(info);
        } while (Process32NextW(snap, &pe));
    }
    CloseHandle(snap);
    std::stable_sort(out.begin(), out.end(), [](const ClientInfo& a, const ClientInfo& b) {
        if (a.name != b.name) return a.name < b.name;
        return a.pid < b.pid;
    });
    return out;
}

std::wstring resolveJar() {
    std::wstring dir = exeDir();
    std::vector<std::wstring> candidates;
    candidates.push_back(dir + L"\\aac-agent.jar");
    candidates.push_back(dir + L"\\..\\..\\..\\modules\\aac-agent\\build\\libs\\aac-agent.jar");
    // Also allow a jar placed next to the repository root build output.
    candidates.push_back(dir + L"\\..\\..\\modules\\aac-agent\\build\\libs\\aac-agent.jar");
    for (const std::wstring& c : candidates) {
        std::wstring full = fullPath(c);
        if (fileExists(full)) return full;
    }
    return L"";
}

std::wstring readAllText(const std::wstring& path, bool utf8) {
    FILE* f = _wfopen(path.c_str(), L"rb");
    if (f == nullptr) return L"";
    std::string raw;
    char buf[4096];
    size_t n;
    while ((n = fread(buf, 1, sizeof(buf), f)) > 0) raw.append(buf, n);
    fclose(f);
    if (raw.empty()) return L"";
    if (!utf8) {
        std::wstring w(raw.size(), L'\0');
        for (size_t i = 0; i < raw.size(); i++) w[i] = (unsigned char)raw[i];
        return w;
    }
    int len = MultiByteToWideChar(CP_UTF8, 0, raw.data(), (int)raw.size(), nullptr, 0);
    std::wstring w(len, L'\0');
    MultiByteToWideChar(CP_UTF8, 0, raw.data(), (int)raw.size(), &w[0], len);
    return w;
}

InjectOutcome injectInto(DWORD pid, const std::wstring& dllPath, const std::wstring& jarPath) {
    InjectOutcome outcome;
    InterlockedExchange(&g_injectStage, 0);
    std::wstring dir = exeDir();
    std::wstring logPath = dir + L"\\aac_inject.log";
    std::wstring cfgPath = dir + L"\\aac_inject.cfg";
    if (!fileExists(dllPath)) {
        outcome.text = L"找不到注入组件 aac_inject.dll：\r\n" + dllPath + L"\r\n请确认 AacInjector.exe 与 aac_inject.dll 在同一目录。";
        return outcome;
    }
    if (jarPath.empty() || !fileExists(jarPath)) {
        outcome.text = L"找不到 AAC agent 包 aac-agent.jar。\r\n已查找程序目录及仓库 modules\\aac-agent\\build\\libs\\ 目录；"
                       L"请先执行 gradle :aac-agent:shadowJar 或把 aac-agent.jar 放到本程序同目录。";
        return outcome;
    }
    std::string jarUtf8 = toUtf8(jarPath);
    FILE* cf = _wfopen(cfgPath.c_str(), L"wb");
    if (cf == nullptr) {
        outcome.text = L"无法写入配置文件：" + cfgPath;
        return outcome;
    }
    fwrite(jarUtf8.data(), 1, jarUtf8.size(), cf);
    fclose(cf);
    FILE* lf = _wfopen(logPath.c_str(), L"wb");
    if (lf != nullptr) fclose(lf);

    InterlockedExchange(&g_injectStage, 1);
    DWORD access = PROCESS_CREATE_THREAD | PROCESS_QUERY_INFORMATION | PROCESS_VM_OPERATION
                 | PROCESS_VM_WRITE | PROCESS_VM_READ | SYNCHRONIZE;
    HANDLE proc = OpenProcess(access, FALSE, pid);
    if (proc == nullptr) {
        outcome.text = format(L"无法打开目标进程 (PID %lu)，错误码 %lu。\r\n请确认游戏正在运行，并尝试右键“以管理员身份运行”本注入器。",
                              (unsigned long)pid, (unsigned long)GetLastError());
        return outcome;
    }
    SIZE_T bytes = (dllPath.size() + 1) * sizeof(wchar_t);
    LPVOID remote = VirtualAllocEx(proc, nullptr, bytes, MEM_COMMIT | MEM_RESERVE, PAGE_READWRITE);
    if (remote == nullptr || !WriteProcessMemory(proc, remote, dllPath.c_str(), bytes, nullptr)) {
        outcome.text = format(L"写入目标进程内存失败，错误码 %lu。", (unsigned long)GetLastError());
        if (remote != nullptr) VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
        CloseHandle(proc);
        return outcome;
    }
    InterlockedExchange(&g_injectStage, 2);
    HMODULE kernel32 = GetModuleHandleW(L"kernel32.dll");
    FARPROC loadLibrary = GetProcAddress(kernel32, "LoadLibraryW");
    HANDLE thread = CreateRemoteThread(proc, nullptr, 0,
        reinterpret_cast<LPTHREAD_START_ROUTINE>(loadLibrary), remote, 0, nullptr);
    if (thread == nullptr) {
        outcome.text = format(L"创建远程线程失败，错误码 %lu。", (unsigned long)GetLastError());
        VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
        CloseHandle(proc);
        return outcome;
    }
    DWORD wait = WaitForSingleObject(thread, 30000);
    DWORD waitError = wait == WAIT_FAILED ? GetLastError() : ERROR_SUCCESS;
    DWORD moduleBase = 0;
    BOOL gotExitCode = wait == WAIT_OBJECT_0 && GetExitCodeThread(thread, &moduleBase);
    CloseHandle(thread);
    // Keep the path alive if the remote loader thread timed out. The target
    // process will reclaim it when it exits.
    if (wait == WAIT_OBJECT_0) VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
    if (WaitForSingleObject(proc, 0) == WAIT_OBJECT_0) {
        CloseHandle(proc);
        outcome.text = format(L"目标进程 (PID %lu) 在加载组件时已退出。", (unsigned long)pid);
        return outcome;
    }
    if (wait != WAIT_OBJECT_0 || !gotExitCode || moduleBase == 0) {
        CloseHandle(proc);
        outcome.text = format(L"加载注入组件失败（等待=%lu，模块=0x%lx，错误码 %lu）。",
                              (unsigned long)wait, (unsigned long)moduleBase,
                              (unsigned long)(waitError != ERROR_SUCCESS ? waitError : GetLastError()));
        return outcome;
    }
    std::wstring logText;
    bool done = false;
    bool targetExited = false;
    for (int i = 0; i < 100; i++) {
        if (WaitForSingleObject(proc, 0) == WAIT_OBJECT_0) {
            targetExited = true;
            break;
        }
        Sleep(200);
        logText = readAllText(logPath, true);
        LONG nextStage = 2;
        if (logText.find(L"attached to VM") != std::wstring::npos || logText.find(L"capabilities") != std::wstring::npos) {
            nextStage = 3;
        }
        if (logText.find(L"nativeAttach") != std::wstring::npos || logText.find(L"target owners") != std::wstring::npos) {
            nextStage = 4;
        }
        if (logText.find(L"RetransformClasses") != std::wstring::npos) {
            nextStage = 5;
        }
        if (nextStage > g_injectStage) {
            InterlockedExchange(&g_injectStage, nextStage);
        }
        if (logText.find(L"result=OK") != std::wstring::npos ||
                logText.find(L"result=FAIL") != std::wstring::npos) {
            done = true;
            break;
        }
    }
    CloseHandle(proc);
    outcome.ok = done && logText.find(L"result=OK") != std::wstring::npos
            && logText.find(L"ERROR") == std::wstring::npos;
    if (outcome.ok) {
        outcome.text = format(L"注入成功（PID %lu）。请回到游戏，按 ~ 键打开功能菜单。", (unsigned long)pid);
    } else if (targetExited) {
        outcome.text = format(L"目标进程 (PID %lu) 在注入完成前已退出。", (unsigned long)pid);
    } else if (!done) {
        outcome.text = format(L"注入超时（PID %lu）。请确认已进入世界后重试；若仍失败请右键以管理员身份运行本程序。", (unsigned long)pid);
    } else {
        outcome.text = format(L"注入失败（PID %lu）。请确认游戏仍在运行并已进入世界；若提示拒绝访问，请右键以管理员身份运行本程序。", (unsigned long)pid);
    }
    return outcome;
}

// ----- UI -----

namespace gp = Gdiplus;

bool g_errorOverlay = false;

static gp::Color col(int argb) {
    return gp::Color((BYTE)((argb >> 24) & 255), (BYTE)((argb >> 16) & 255),
                     (BYTE)((argb >> 8) & 255), (BYTE)(argb & 255));
}

static int withAlpha(int argb, int alpha) {
    if (alpha < 0) alpha = 0;
    if (alpha > 255) alpha = 255;
    return (argb & 0x00FFFFFF) | ((alpha & 255) << 24);
}

static float clampf(float v, float lo, float hi) {
    return v < lo ? lo : (v > hi ? hi : v);
}

static float hash01(int i) {
    float v = sinf((float)i * 12.9898f + 78.233f) * 43758.5453f;
    return v - floorf(v);
}

// ----- Graphics primitives -----

static void addRound(gp::GraphicsPath& path, float x, float y, float w, float h, float r) {
    float d = r * 2.0f;
    if (w <= 0 || h <= 0) return;
    if (r <= 0.01f) {
        path.AddRectangle(gp::RectF(x, y, w, h));
        return;
    }
    if (d > w) d = w;
    if (d > h) d = h;
    path.AddArc(x, y, d, d, 180.0f, 90.0f);
    path.AddArc(x + w - d, y, d, d, 270.0f, 90.0f);
    path.AddArc(x + w - d, y + h - d, d, d, 0.0f, 90.0f);
    path.AddArc(x, y + h - d, d, d, 90.0f, 90.0f);
    path.CloseFigure();
}

static void fillRound(gp::Graphics& g, float x, float y, float w, float h, float r, int argb) {
    if (w <= 0 || h <= 0) return;
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::SolidBrush br(col(argb));
    g.FillPath(&br, &path);
}

static void strokeRound(gp::Graphics& g, float x, float y, float w, float h, float r,
                        float width, int argb) {
    if (w <= 0 || h <= 0) return;
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::Pen pen(col(argb), width);
    g.DrawPath(&pen, &path);
}

static void fillRoundGradient(gp::Graphics& g, float x, float y, float w, float h, float r,
                              int argb1, int argb2, bool diagonal) {
    if (w <= 0 || h <= 0) return;
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::PointF p2 = diagonal ? gp::PointF(x + w, y + h) : gp::PointF(x + w, y);
    gp::LinearGradientBrush br(gp::PointF(x, y), p2, col(argb1), col(argb2));
    br.SetWrapMode(gp::WrapModeTileFlipXY);
    g.FillPath(&br, &path);
}

static void fillRoundTriGradient(gp::Graphics& g, float x, float y, float w, float h, float r,
                                 int argb1, int argb2, int argb3, float x1, float y1, float x2, float y2,
                                 float midPos = 0.5f) {
    if (w <= 0 || h <= 0) return;
    if (fabsf(x2 - x1) < 0.001f && fabsf(y2 - y1) < 0.001f) x2 = x1 + 1.0f;
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::LinearGradientBrush br(gp::PointF(x1, y1), gp::PointF(x2, y2), col(argb1), col(argb3));
    br.SetWrapMode(gp::WrapModeTileFlipXY);
    gp::Color colors[3] = { col(argb1), col(argb2), col(argb3) };
    gp::REAL positions[3] = { 0.0f, midPos, 1.0f };
    br.SetInterpolationColors(colors, positions, 3);
    g.FillPath(&br, &path);
}

static void strokeRoundTriGradient(gp::Graphics& g, float x, float y, float w, float h, float r,
                                   float width, int argb1, int argb2, int argb3,
                                   bool diagonal = true, float midPos = 0.5f) {
    if (w <= 0 || h <= 0) return;
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::PointF p2 = diagonal ? gp::PointF(x + w, y + h) : gp::PointF(x + w, y);
    gp::LinearGradientBrush br(gp::PointF(x, y), p2, col(argb1), col(argb3));
    br.SetWrapMode(gp::WrapModeTileFlipXY);
    gp::Color colors[3] = { col(argb1), col(argb2), col(argb3) };
    gp::REAL positions[3] = { 0.0f, midPos, 1.0f };
    br.SetInterpolationColors(colors, positions, 3);
    gp::Pen pen(&br, width);
    g.DrawPath(&pen, &path);
}

static void fillPolyXGradient(gp::Graphics& g, const gp::PointF* pts, int n,
                              float x0, int c0, float x1, int c1) {
    if (n < 3) return;
    if (fabsf(x1 - x0) < 0.001f) x1 = x0 + 1.0f;
    gp::LinearGradientBrush br(gp::PointF(x0, 0.0f), gp::PointF(x1, 0.0f), col(c0), col(c1));
    br.SetWrapMode(gp::WrapModeTileFlipXY);
    g.FillPolygon(&br, pts, n);
}

static void strokePolyXGradient(gp::Graphics& g, const gp::PointF* pts, int n, bool closed,
                                float x0, int c0, float x1, int c1, float width) {
    if (n < 2) return;
    if (fabsf(x1 - x0) < 0.001f) x1 = x0 + 1.0f;
    gp::LinearGradientBrush br(gp::PointF(x0, 0.0f), gp::PointF(x1, 0.0f), col(c0), col(c1));
    br.SetWrapMode(gp::WrapModeTileFlipXY);
    gp::Pen pen(&br, width);
    pen.SetLineJoin(gp::LineJoinRound);
    if (closed) g.DrawPolygon(&pen, pts, n);
    else g.DrawLines(&pen, pts, n);
}

static void drawRadialAura(gp::Graphics& g, float cx, float cy, float radius, int centerArgb, int edgeArgb) {
    if (radius <= 1.0f) return;
    gp::GraphicsPath path;
    path.AddEllipse(cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
    gp::PathGradientBrush pgb(&path);
    pgb.SetCenterPoint(gp::PointF(cx, cy));
    pgb.SetCenterColor(col(centerArgb));
    gp::Color surround[1] = { col(edgeArgb) };
    INT count = 1;
    pgb.SetSurroundColors(surround, &count);
    g.FillPath(&pgb, &path);
}

static void drawEllipseAura(gp::Graphics& g, float cx, float cy, float rx, float ry,
                            int centerArgb, int edgeArgb) {
    if (rx <= 1.0f || ry <= 1.0f) return;
    gp::GraphicsPath path;
    path.AddEllipse(cx - rx, cy - ry, rx * 2.0f, ry * 2.0f);
    gp::PathGradientBrush pgb(&path);
    pgb.SetCenterPoint(gp::PointF(cx, cy));
    pgb.SetCenterColor(col(centerArgb));
    gp::Color surround[1] = { col(edgeArgb) };
    INT count = 1;
    pgb.SetSurroundColors(surround, &count);
    g.FillPath(&pgb, &path);
}

static bool hasCjk(wchar_t c) {
    return (unsigned)c >= 0x2E80u;
}

static gp::Font makeUiFont(float size, bool bold, const std::wstring& text) {
    bool cjk = false;
    for (wchar_t c : text) {
        if (hasCjk(c)) { cjk = true; break; }
    }
    if (!cjk && g_fontFamilyLatin != nullptr) {
        if (bold) {
            if (g_fontFamilyLatinSemi != nullptr) {
                return gp::Font(g_fontFamilyLatinSemi, size, gp::FontStyleRegular, gp::UnitPixel);
            }
            return gp::Font(g_fontFamilyLatin, size, gp::FontStyleBold, gp::UnitPixel);
        }
        return gp::Font(g_fontFamilyLatin, size, gp::FontStyleRegular, gp::UnitPixel);
    }
    return gp::Font(g_fontFamily, size, bold ? gp::FontStyleBold : gp::FontStyleRegular, gp::UnitPixel);
}

static void drawText(gp::Graphics& g, const std::wstring& text, float x, float y, float w, float h,
                     float size, int argb, bool bold, int align) {
    if (text.empty() || w <= 0 || h <= 0) return;
    gp::Font font = makeUiFont(size, bold, text);
    gp::StringFormat fmt;
    fmt.SetAlignment(align == 1 ? gp::StringAlignmentCenter : (align == 2 ? gp::StringAlignmentFar : gp::StringAlignmentNear));
    fmt.SetLineAlignment(gp::StringAlignmentCenter);
    fmt.SetTrimming(gp::StringTrimmingEllipsisCharacter);
    fmt.SetFormatFlags(gp::StringFormatFlagsNoWrap);
    gp::SolidBrush br(col(argb));
    g.DrawString(text.c_str(), (INT)text.size(), &font, gp::RectF(x, y, w, h), &fmt, &br);
}

static void drawText(gp::Graphics& g, const std::wstring& text, float x, float y, float w, float h,
                     float size, int argb, bool bold) {
    drawText(g, text, x, y, w, h, size, argb, bold, 0);
}

static void drawTextWrapped(gp::Graphics& g, const std::wstring& text, float x, float y, float w, float h,
                            float size, int argb, bool bold, int align) {
    if (text.empty() || w <= 0 || h <= 0) return;
    gp::Font font = makeUiFont(size, bold, text);
    gp::StringFormat fmt;
    fmt.SetAlignment(align == 1 ? gp::StringAlignmentCenter : (align == 2 ? gp::StringAlignmentFar : gp::StringAlignmentNear));
    fmt.SetLineAlignment(gp::StringAlignmentCenter);
    fmt.SetTrimming(gp::StringTrimmingEllipsisCharacter);
    gp::SolidBrush br(col(argb));
    g.DrawString(text.c_str(), (INT)text.size(), &font, gp::RectF(x, y, w, h), &fmt, &br);
}

static void drawCircle(gp::Graphics& g, float cx, float cy, float radius, int argb) {
    if (radius <= 0.0f) return;
    gp::SolidBrush br(col(argb));
    g.FillEllipse(&br, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
}

static void drawRing(gp::Graphics& g, float cx, float cy, float radius, float width, int argb) {
    if (radius <= 0.0f) return;
    gp::Pen pen(col(argb), width);
    g.DrawEllipse(&pen, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
}

static float measureTextWidth(gp::Graphics& g, const std::wstring& text, float size, bool bold) {
    if (text.empty()) return 0.0f;
    gp::Font font = makeUiFont(size, bold, text);
    gp::RectF box(0.0f, 0.0f, 2400.0f, 200.0f);
    gp::RectF out(0.0f, 0.0f, 0.0f, 0.0f);
    gp::StringFormat fmt;
    fmt.SetFormatFlags(gp::StringFormatFlagsNoWrap | gp::StringFormatFlagsMeasureTrailingSpaces);
    g.MeasureString(text.c_str(), (INT)text.size(), &font, box, &fmt, &out);
    return out.Width;
}

// ----- Text layout helpers (middle/end ellipsis and token-safe wrapping) -----

static std::wstring ellipsizeEnd(gp::Graphics& g, const std::wstring& text, float maxW, float size, bool bold) {
    if (text.empty() || measureTextWidth(g, text, size, bold) <= maxW) return text;
    const std::wstring ell = L"\u2026";
    if (maxW <= 0.0f) return L"";
    if (measureTextWidth(g, ell, size, bold) > maxW) return L"";
    std::wstring best = ell;
    for (size_t keep = 1; keep <= text.size(); keep++) {
        std::wstring cand = text.substr(0, keep) + ell;
        if (measureTextWidth(g, cand, size, bold) <= maxW) best = cand;
        else break;
    }
    return best;
}

static std::wstring ellipsizeMiddle(gp::Graphics& g, const std::wstring& text, float maxW, float size, bool bold) {
    if (text.empty() || measureTextWidth(g, text, size, bold) <= maxW) return text;
    const std::wstring ell = L"\u2026";
    if (maxW <= 0.0f) return L"";
    if (measureTextWidth(g, ell, size, bold) > maxW) return L"";
    std::wstring best = ell;
    for (size_t keep = 1; keep < text.size(); keep++) {
        size_t left = (keep + 1) / 2;
        size_t right = keep - left;
        std::wstring cand = text.substr(0, left) + ell + text.substr(text.size() - right);
        if (measureTextWidth(g, cand, size, bold) <= maxW) best = cand;
        else break;
    }
    return best;
}

static bool asciiWordChar(wchar_t c) {
    return c > 0x20 && c < 0x7F;
}

// Greedy line wrapping that keeps ASCII tokens (aac-agent.jar, PIDs, paths) intact where possible.
static std::vector<std::wstring> wrapTextLines(gp::Graphics& g, const std::wstring& text, float maxW,
                                               float size, bool bold, int maxLines) {
    std::vector<std::wstring> lines;
    std::wstring cur;
    auto flush = [&]() {
        while (!cur.empty() && cur.back() == L' ') cur.pop_back();
        if (!cur.empty()) { lines.push_back(cur); cur.clear(); }
    };
    auto addToken = [&](const std::wstring& tok) {
        if (tok.empty()) return;
        if (measureTextWidth(g, cur + tok, size, bold) <= maxW) {
            cur += tok;
            return;
        }
        if (!cur.empty()) {
            flush();
        }
        if (measureTextWidth(g, tok, size, bold) <= maxW) {
            cur = tok;
            return;
        }
        // A single token wider than the line: fall back to per-character splitting.
        for (wchar_t ch : tok) {
            std::wstring one(1, ch);
            if (!cur.empty() && measureTextWidth(g, cur + one, size, bold) > maxW) flush();
            cur += one;
        }
    };
    for (size_t i = 0; i < text.size();) {
        wchar_t c = text[i];
        if (c == L' ') { ++i; addToken(L" "); continue; }
        if (asciiWordChar(c)) {
            size_t j = i;
            while (j < text.size() && asciiWordChar(text[j]) && text[j] != L' ') ++j;
            addToken(text.substr(i, j - i));
            i = j;
        } else {
            addToken(std::wstring(1, c));
            ++i;
        }
    }
    flush();
    if (lines.empty()) lines.push_back(L"");
    if ((int)lines.size() > maxLines) {
        std::wstring tail = lines[maxLines - 1];
        for (size_t i = (size_t)maxLines; i < lines.size(); i++) tail += lines[i];
        lines.resize(maxLines);
        lines[maxLines - 1] = ellipsizeEnd(g, tail, maxW, size, bold);
    }
    return lines;
}

static float measureSpacedWidth(gp::Graphics& g, const std::wstring& text, float size, bool bold, float spacing,
                                bool forceCjk = false) {
    if (text.empty()) return 0.0f;
    gp::Font font = forceCjk
        ? gp::Font(g_fontFamily, size, bold ? gp::FontStyleBold : gp::FontStyleRegular, gp::UnitPixel)
        : makeUiFont(size, bold, text);
    gp::StringFormat measureFmt(gp::StringFormat::GenericTypographic());
    measureFmt.SetFormatFlags(gp::StringFormatFlagsNoWrap | gp::StringFormatFlagsMeasureTrailingSpaces);
    float total = 0.0f;
    for (size_t i = 0; i < text.size(); i++) {
        gp::RectF box(0.0f, 0.0f, 600.0f, 200.0f);
        gp::RectF out(0.0f, 0.0f, 0.0f, 0.0f);
        g.MeasureString(text.c_str() + i, 1, &font, box, &measureFmt, &out);
        total += out.Width;
        if (i + 1 < text.size()) total += spacing;
    }
    return total;
}

// Draws a single-line text with manual letter spacing starting at x; returns the total width.
static float drawSpacedTextAt(gp::Graphics& g, const std::wstring& text, float x, float y, float h,
                              float size, int argb, bool bold, float spacing, bool forceCjk = false) {
    if (text.empty()) return 0.0f;
    gp::Font font = forceCjk
        ? gp::Font(g_fontFamily, size, bold ? gp::FontStyleBold : gp::FontStyleRegular, gp::UnitPixel)
        : makeUiFont(size, bold, text);
    gp::StringFormat fmt(gp::StringFormat::GenericTypographic());
    fmt.SetFormatFlags(gp::StringFormatFlagsNoWrap);
    fmt.SetLineAlignment(gp::StringAlignmentCenter);
    gp::StringFormat measureFmt(gp::StringFormat::GenericTypographic());
    measureFmt.SetFormatFlags(gp::StringFormatFlagsNoWrap | gp::StringFormatFlagsMeasureTrailingSpaces);
    std::vector<float> widths(text.size(), 0.0f);
    float total = 0.0f;
    for (size_t i = 0; i < text.size(); i++) {
        gp::RectF box(0.0f, 0.0f, 600.0f, 200.0f);
        gp::RectF out(0.0f, 0.0f, 0.0f, 0.0f);
        g.MeasureString(text.c_str() + i, 1, &font, box, &measureFmt, &out);
        widths[i] = out.Width;
        total += widths[i] + spacing;
    }
    total -= spacing;
    float cur = x;
    gp::SolidBrush br(col(argb));
    for (size_t i = 0; i < text.size(); i++) {
        if (text[i] != L' ') {
            g.DrawString(text.c_str() + i, 1, &font, gp::RectF(cur, y, widths[i] + 8.0f, h), &fmt, &br);
        }
        cur += widths[i] + spacing;
    }
    return total;
}

// Draws a single-line text with manual letter spacing, horizontally centered on cx.
static void drawSpacedText(gp::Graphics& g, const std::wstring& text, float cx, float y, float h,
                           float size, int argb, bool bold, float spacing, bool forceCjk = false) {
    float total = measureSpacedWidth(g, text, size, bold, spacing, forceCjk);
    drawSpacedTextAt(g, text, cx - total * 0.5f, y, h, size, argb, bold, spacing, forceCjk);
}

// ----- Brand mark from reference/branding/logo-mark.svg & logo.svg -----

static void drawAacLogoMark(gp::Graphics& g, float x, float y, float size, bool withOuterGlow, float glowBoost) {
    float s = size / 64.0f;
    if (withOuterGlow) {
        float pulse = clampf(glowBoost, 0.0f, 1.0f);
        int a1 = (int)((0.10f + pulse * 0.08f) * 255.0f);
        drawRadialAura(g, x + size * 0.5f, y + size * 0.5f, size * 1.38f,
                       (a1 << 24) | 0x0067E8F9, 0x00070A14);
        int a2 = (int)((0.06f + pulse * 0.06f) * 255.0f);
        drawRadialAura(g, x + size * 0.62f, y + size * 0.64f, size * 1.10f,
                       (a2 << 24) | 0x00A78BFA, 0x00070A14);
    }

    float tx = x + 0.5f * s;
    float ty = y + 0.5f * s;
    float tw = 63.0f * s;
    float th = 63.0f * s;
    float tr = 14.6f * s;

    // Soft drop shadow beneath the tile.
    fillRound(g, tx + 1.0f * s, ty + 2.2f * s, tw, th, tr, 0x55000000);

    // Rounded midnight-blue tile surface (#17243A -> #0B1020 -> #16132A).
    fillRoundTriGradient(g, tx, ty, tw, th, tr,
                         0xFF1A2A44, 0xFF0B1020, 0xFF181430,
                         tx, ty, tx + tw, ty + th);

    // Inner aura + soft top sheen clipped to the tile.
    {
        gp::GraphicsPath clipPath;
        addRound(clipPath, tx, ty, tw, th, tr);
        gp::GraphicsState st = g.Save();
        g.SetClip(&clipPath, gp::CombineModeIntersect);
        drawRadialAura(g, x + 30.0f * s, y + 27.0f * s, 34.0f * s, 0x3067E8F9, 0x0010182A);
        drawRadialAura(g, x + 43.0f * s, y + 41.0f * s, 27.0f * s, 0x1EA78BFA, 0x0010182A);
        gp::LinearGradientBrush sheen(gp::PointF(x, y), gp::PointF(x, y + size * 0.52f),
                                      col(0x1CFFFFFF), col(0x00FFFFFF));
        g.FillRectangle(&sheen, x, y, size, size * 0.52f);
        g.Restore(st);
    }

    // Corner brackets only on very large marks to keep small tiles clean.
    if (size >= 120.0f) {
        gp::Pen brPen(col(0x38B5D1EE), 1.0f * s);
        brPen.SetStartCap(gp::LineCapRound);
        brPen.SetEndCap(gp::LineCapRound);
        brPen.SetLineJoin(gp::LineJoinRound);
        auto P = [&](float u, float v) { return gp::PointF(x + u * s, y + v * s); };
        gp::GraphicsPath bp;
        bp.AddLine(P(12.0f, 17.75f), P(12.0f, 14.75f));
        bp.AddArc(x + 12.0f * s, y + 12.0f * s, 5.5f * s, 5.5f * s, 180.0f, 90.0f);
        bp.AddLine(P(14.75f, 12.0f), P(17.5f, 12.0f));
        g.DrawPath(&brPen, &bp);
    }

    // Subtle cyan -> violet rim stroke.
    strokeRoundTriGradient(g, tx, ty, tw, th, tr,
                           (1.25f * s) > 1.0f ? (1.25f * s) : 1.0f,
                           0xA867E8F9, 0x2867E8F9, 0x8EA78BFA);

    // Inner diamond core translucent fill.
    gp::PointF diamond[4] = {
        gp::PointF(x + 32.0f * s, y + 26.0f * s),
        gp::PointF(x + 42.59f * s, y + 34.0f * s),
        gp::PointF(x + 32.0f * s, y + 44.0f * s),
        gp::PointF(x + 21.41f * s, y + 34.0f * s)
    };
    {
        gp::GraphicsPath corePath;
        corePath.AddPolygon(diamond, 4);
        gp::LinearGradientBrush coreBr(gp::PointF(x + 21.0f * s, y + 26.0f * s),
                                       gp::PointF(x + 43.0f * s, y + 44.0f * s),
                                       col(0x3867E8F9), col(0x0FA78BFA));
        g.FillPath(&coreBr, &corePath);
    }

    // Angular "A" and central diamond with brand 3-stop gradient.
    gp::LinearGradientBrush facetBr(gp::PointF(x + 14.0f * s, y + 47.0f * s),
                                    gp::PointF(x + 46.0f * s, y + 17.0f * s),
                                    col(0xFF34D399), col(0xFFA78BFA));
    facetBr.SetWrapMode(gp::WrapModeTileFlipXY);
    gp::Color facetColors[3] = { col(0xFF34D399), col(0xFF67E8F9), col(0xFFA78BFA) };
    gp::REAL facetPos[3] = { 0.0f, 0.52f, 1.0f };
    facetBr.SetInterpolationColors(facetColors, facetPos, 3);

    float strokeW = 3.1f * s;
    if (strokeW < 1.9f) strokeW = 1.9f;
    gp::Pen pen(&facetBr, strokeW);
    pen.SetStartCap(gp::LineCapRound);
    pen.SetEndCap(gp::LineCapRound);
    pen.SetLineJoin(gp::LineJoinRound);

    gp::GraphicsPath aPath;
    aPath.AddLine(gp::PointF(x + 14.0f * s, y + 48.0f * s), gp::PointF(x + 32.0f * s, y + 14.0f * s));
    aPath.AddLine(gp::PointF(x + 32.0f * s, y + 14.0f * s), gp::PointF(x + 50.0f * s, y + 48.0f * s));
    g.DrawPath(&pen, &aPath);

    gp::GraphicsPath dPath;
    dPath.AddPolygon(diamond, 4);
    g.DrawPath(&pen, &dPath);
}

// ----- Icons -----

static void drawRefreshIcon(gp::Graphics& g, float cx, float cy, float r, int argb, float strokeW = 1.35f) {
    gp::Pen pen(col(argb), strokeW);
    pen.SetStartCap(gp::LineCapRound);
    pen.SetEndCap(gp::LineCapRound);
    pen.SetLineJoin(gp::LineJoinRound);
    const float endDeg = -35.0f;
    g.DrawArc(&pen, cx - r, cy - r, r * 2.0f, r * 2.0f, 25.0f, 300.0f);
    float rad = endDeg * 3.14159265f / 180.0f;
    float ex = cx + cosf(rad) * r;
    float ey = cy + sinf(rad) * r;
    gp::GraphicsPath arrow;
    arrow.AddLine(gp::PointF(ex - r * 0.62f, ey - r * 0.10f), gp::PointF(ex, ey));
    arrow.AddLine(gp::PointF(ex, ey), gp::PointF(ex + r * 0.10f, ey - r * 0.62f));
    g.DrawPath(&pen, &arrow);
}

static void drawCheckIcon(gp::Graphics& g, float cx, float cy, float size, float strokeW, int argb) {
    gp::Pen pen(col(argb), strokeW);
    pen.SetStartCap(gp::LineCapRound);
    pen.SetEndCap(gp::LineCapRound);
    pen.SetLineJoin(gp::LineJoinRound);
    gp::GraphicsPath p;
    p.AddLine(gp::PointF(cx - size * 0.42f, cy + size * 0.02f),
              gp::PointF(cx - size * 0.12f, cy + size * 0.34f));
    p.AddLine(gp::PointF(cx - size * 0.12f, cy + size * 0.34f),
              gp::PointF(cx + size * 0.44f, cy - size * 0.30f));
    g.DrawPath(&pen, &p);
}

static void drawAlertBadge(gp::Graphics& g, float cx, float cy, float r, int bgArgb, int fgArgb,
                           float strokeW = 1.5f) {
    drawCircle(g, cx, cy, r, bgArgb);
    gp::Pen pen(col(fgArgb), strokeW);
    pen.SetStartCap(gp::LineCapRound);
    pen.SetEndCap(gp::LineCapRound);
    g.DrawLine(&pen, cx, cy - r * 0.46f, cx, cy + r * 0.10f);
    drawCircle(g, cx, cy + r * 0.44f, r * 0.13f, fgArgb);
}

static void drawBoltIcon(gp::Graphics& g, float cx, float cy, float size, int argb) {
    gp::SolidBrush br(col(argb));
    gp::PointF shape[7] = {
        gp::PointF(cx + size * 0.12f, cy - size * 0.50f),
        gp::PointF(cx - size * 0.34f, cy + size * 0.06f),
        gp::PointF(cx - size * 0.04f, cy + size * 0.06f),
        gp::PointF(cx - size * 0.14f, cy + size * 0.52f),
        gp::PointF(cx + size * 0.34f, cy - size * 0.08f),
        gp::PointF(cx + size * 0.04f, cy - size * 0.08f),
        gp::PointF(cx + size * 0.24f, cy - size * 0.50f)
    };
    g.FillPolygon(&br, shape, 7);
}

static void drawArrowRight(gp::Graphics& g, float cx, float cy, float size, float strokeW, int argb) {
    gp::Pen pen(col(argb), strokeW);
    pen.SetStartCap(gp::LineCapRound);
    pen.SetEndCap(gp::LineCapRound);
    pen.SetLineJoin(gp::LineJoinRound);
    float half = size * 0.5f;
    g.DrawLine(&pen, cx - half, cy, cx + half, cy);
    g.DrawLine(&pen, cx + half - size * 0.34f, cy - size * 0.34f, cx + half, cy);
    g.DrawLine(&pen, cx + half - size * 0.34f, cy + size * 0.34f, cx + half, cy);
}

static void drawSparkle(gp::Graphics& g, float cx, float cy, float r, int argb) {
    drawCircle(g, cx, cy, r * 1.4f, withAlpha(argb, 28));
    float k = 0.20f;
    gp::PointF pts[8] = {
        gp::PointF(cx, cy - r), gp::PointF(cx + r * k, cy - r * k),
        gp::PointF(cx + r, cy), gp::PointF(cx + r * k, cy + r * k),
        gp::PointF(cx, cy + r), gp::PointF(cx - r * k, cy + r * k),
        gp::PointF(cx - r, cy), gp::PointF(cx - r * k, cy - r * k)
    };
    gp::SolidBrush br(col(argb));
    g.FillPolygon(&br, pts, 8);
}

// ----- Scene: midnight sky, aurora, stars, layered mountains and pine silhouettes -----

static void drawAuroraBeam(gp::Graphics& g, float x1, float y1, float x2, float y2, float width, int argbCenter) {
    const float kW[4] = { 4.8f, 3.0f, 1.75f, 0.68f };
    const float kA[4] = { 0.05f, 0.12f, 0.28f, 0.58f };
    int baseA = (int)(((argbCenter >> 24) & 255) * 0.68f);
    for (int i = 0; i < 4; i++) {
        int a = (int)(baseA * kA[i] + 0.5f);
        int transparent = withAlpha(argbCenter, 0);
        gp::LinearGradientBrush br(gp::PointF(x1, y1), gp::PointF(x2, y2), col(transparent), col(transparent));
        gp::Color cs[4] = { col(transparent), col(withAlpha(argbCenter, a)),
                            col(withAlpha(argbCenter, (int)(a * 0.68f))), col(transparent) };
        gp::REAL ps[4] = { 0.0f, 0.28f, 0.70f, 1.0f };
        br.SetWrapMode(gp::WrapModeTileFlipXY);
        br.SetInterpolationColors(cs, ps, 4);
        gp::Pen pen(&br, width * kW[i]);
        pen.SetStartCap(gp::LineCapRound);
        pen.SetEndCap(gp::LineCapRound);
        g.DrawLine(&pen, x1, y1, x2, y2);
    }
}

static void drawAuroraRibbon(gp::Graphics& g, float x0, float y0, float c1x, float c1y,
                             float c2x, float c2y, float x1, float y1, float width, int argbCenter) {
    const float kW[3] = { 2.3f, 1.5f, 0.7f };
    const float kA[3] = { 0.20f, 0.36f, 0.64f };
    int baseA = (int)(((argbCenter >> 24) & 255) * 0.85f);
    for (int layer = 0; layer < 3; layer++) {
        gp::GraphicsPath path;
        path.AddBezier(x0, y0, c1x, c1y, c2x, c2y, x1, y1);
        int a = (int)(baseA * kA[layer] + 0.5f);
        int transparent = withAlpha(argbCenter, 0);
        gp::LinearGradientBrush br(gp::PointF(x0, 0.0f), gp::PointF(x1, 0.0f), col(transparent), col(transparent));
        gp::Color cs[5] = { col(transparent), col(withAlpha(argbCenter, (int)(a * 0.45f))),
                            col(withAlpha(argbCenter, a)), col(withAlpha(argbCenter, (int)(a * 0.45f))), col(transparent) };
        gp::REAL ps[5] = { 0.0f, 0.22f, 0.50f, 0.78f, 1.0f };
        br.SetWrapMode(gp::WrapModeTileFlipXY);
        br.SetInterpolationColors(cs, ps, 5);
        gp::Pen pen(&br, width * kW[layer]);
        pen.SetStartCap(gp::LineCapRound);
        pen.SetEndCap(gp::LineCapRound);
        g.DrawPath(&pen, &path);
    }
}

struct ScenePt {
    float x;
    float y;
};

static float ridgeYAt(const ScenePt* ridge, int n, float x) {
    if (x <= ridge[0].x) return ridge[0].y;
    for (int i = 0; i + 1 < n; i++) {
        if (x <= ridge[i + 1].x) {
            float t = (x - ridge[i].x) / (ridge[i + 1].x - ridge[i].x);
            return ridge[i].y + (ridge[i + 1].y - ridge[i].y) * t;
        }
    }
    return ridge[n - 1].y;
}

static void drawPine(gp::Graphics& g, float x, float baseY, float h, int argb) {
    gp::SolidBrush br(col(argb));
    float w = h * 0.44f;
    gp::PointF trunk[4] = {
        gp::PointF(x - w * 0.06f, baseY - h * 0.14f), gp::PointF(x + w * 0.06f, baseY - h * 0.14f),
        gp::PointF(x + w * 0.07f, baseY), gp::PointF(x - w * 0.07f, baseY)
    };
    g.FillPolygon(&br, trunk, 4);
    for (int k = 0; k < 3; k++) {
        float topY = baseY - h * (1.0f - k * 0.26f);
        float botY = baseY - h * (0.42f - k * 0.18f);
        float halfW = w * (0.48f + k * 0.26f);
        gp::PointF tri[3] = { gp::PointF(x, topY), gp::PointF(x + halfW, botY), gp::PointF(x - halfW, botY) };
        g.FillPolygon(&br, tri, 3);
    }
}

static void paintScene(gp::Graphics& g, float base, float fadeStart, float fadeEnd) {
    const float s = base / 205.0f;
    auto S = [s](float x, float y) { return gp::PointF(x, y * s); };

    // Sky gradient.
    {
        gp::LinearGradientBrush sky(gp::PointF(0.0f, 0.0f), gp::PointF(0.0f, base + 8.0f),
                                    col(0xFF0A1022), col(0xFF0B1020));
        sky.SetWrapMode(gp::WrapModeTileFlipXY);
        gp::Color sc[4] = { col(0xFF0A1022), col(0xFF0D1C33), col(0xFF10182A), col(0xFF0B1020) };
        gp::REAL sp[4] = { 0.0f, 0.40f, 0.72f, 1.0f };
        sky.SetInterpolationColors(sc, sp, 4);
        g.FillRectangle(&sky, 0.0f, 0.0f, 520.0f, base + 8.0f);
    }

    // Wide atmospheric glows: emerald left, cyan center, violet right (softened).
    drawEllipseAura(g, 58.0f, 112.0f * s, 195.0f, 160.0f * s, 0x581CBE9E, 0x001CBE9E);
    drawEllipseAura(g, 152.0f, 36.0f * s, 150.0f, 112.0f * s, 0x3A38BDF8, 0x0038BDF8);
    drawEllipseAura(g, 436.0f, 104.0f * s, 190.0f, 150.0f * s, 0x588B5CF6, 0x008B5CF6);
    drawEllipseAura(g, 372.0f, 22.0f * s, 150.0f, 100.0f * s, 0x343B82F6, 0x003B82F6);
    drawEllipseAura(g, 262.0f, 146.0f * s, 205.0f, 125.0f * s, 0x2E2DD4BF, 0x002DD4BF);
    drawEllipseAura(g, 250.0f, 52.0f * s, 170.0f, 96.0f * s, 0x1893C5FD, 0x0093C5FD);

    // Sweeping aurora ribbons.
    drawAuroraRibbon(g, 8.0f, 128.0f * s, 120.0f, 24.0f * s, 300.0f, 96.0f * s, 512.0f, 12.0f * s,
                     30.0f, 0x4634D399);
    drawAuroraRibbon(g, 120.0f, 8.0f * s, 240.0f, 74.0f * s, 366.0f, 4.0f * s, 506.0f, 98.0f * s,
                     22.0f, 0x3B67E8F9);

    // Diagonal aurora beams: left emerald/teal, right violet/indigo.
    struct Beam { float x1, y1, x2, y2, w; int c; };
    static const Beam kBeams[] = {
        { 12.0f, -10.0f, 106.0f, 150.0f, 46.0f, 0x6A2DD4BF },
        { 48.0f, -12.0f, 140.0f, 152.0f, 34.0f, 0x7A4FD1B5 },
        { 86.0f, -10.0f, 174.0f, 146.0f, 28.0f, 0x6634D399 },
        { 126.0f, -12.0f, 208.0f, 132.0f, 22.0f, 0x5267E8F9 },
        { 164.0f, -10.0f, 232.0f, 112.0f, 18.0f, 0x3D67E8F9 },
        { 242.0f, -14.0f, 224.0f, 94.0f, 20.0f, 0x2867E8F9 },
        { 520.0f, 30.0f, 396.0f, 152.0f, 44.0f, 0x66A78BFA },
        { 490.0f, 2.0f, 366.0f, 146.0f, 34.0f, 0x66818CF8 },
        { 456.0f, -8.0f, 338.0f, 136.0f, 28.0f, 0x547C3AED },
        { 420.0f, 12.0f, 312.0f, 130.0f, 24.0f, 0x4867E8F9 },
        { 382.0f, 8.0f, 288.0f, 114.0f, 20.0f, 0x3667E8F9 }
    };
    for (const Beam& b : kBeams) {
        drawAuroraBeam(g, b.x1, b.y1 * s, b.x2, b.y2 * s, b.w * (0.82f + 0.22f * s), b.c);
    }

    // Very subtle grain to soften gradient banding in the sky.
    for (int i = 0; i < 320; i++) {
        float gx = floorf(hash01(i * 11 + 101) * 520.0f);
        float gy = floorf(hash01(i * 11 + 203) * (base * 0.92f));
        int ga = 4 + (int)(hash01(i * 11 + 307) * 9.0f);
        gp::SolidBrush gb(col(withAlpha(i % 2 == 0 ? 0xDCEBFF : 0x081226, ga)));
        g.FillRectangle(&gb, gx, gy, 1.0f, 1.0f);
    }

    // Stars.
    for (int i = 0; i < 68; i++) {
        float x = hash01(i * 7 + 1) * 520.0f;
        float y = hash01(i * 7 + 3) * base * 0.66f;
        float r = 0.55f + hash01(i * 7 + 5) * 1.05f;
        int a = (int)((38 + hash01(i * 7 + 9) * 128.0f) * 0.82f);
        int pick = i % 5;
        int c = pick == 0 ? 0xA5F3FC : (pick == 1 ? 0xDDD6FE : 0xDCEBFF);
        drawCircle(g, x, y, r, withAlpha(c, a));
    }

    // Four-point sparkles.
    struct Spark { float x, y, r, a; };
    static const Spark kSparks[] = {
        { 92.0f, 26.0f, 3.2f, 200.0f }, { 166.0f, 11.0f, 2.0f, 170.0f },
        { 386.0f, 23.0f, 2.8f, 195.0f }, { 468.0f, 44.0f, 2.2f, 170.0f },
        { 63.0f, 72.0f, 1.9f, 160.0f }, { 447.0f, 79.0f, 2.4f, 175.0f },
        { 318.0f, 13.0f, 1.8f, 165.0f }, { 258.0f, 50.0f, 1.45f, 130.0f },
        { 34.0f, 42.0f, 1.4f, 125.0f }
    };
    for (const Spark& sp : kSparks) {
        drawSparkle(g, sp.x, sp.y * s, sp.r * (0.82f + 0.24f * s), withAlpha(0xE8F4FF, (int)sp.a));
    }

    // Mountain ridges (normalized to 520 x 205, vertically scaled by s).
    static const ScenePt kFarLeft[] = {
        { 0, 104 }, { 18, 92 }, { 34, 100 }, { 52, 82 }, { 68, 94 }, { 82, 86 }, { 98, 102 }, { 116, 96 },
        { 134, 112 }, { 152, 108 }, { 174, 126 }, { 196, 138 }, { 218, 132 }, { 242, 152 }, { 262, 166 },
        { 280, 186 }, { 292, 205 }
    };
    static const ScenePt kFarRight[] = {
        { 252, 205 }, { 260, 186 }, { 272, 168 }, { 290, 150 }, { 310, 130 }, { 332, 134 }, { 352, 116 },
        { 374, 120 }, { 394, 104 }, { 414, 110 }, { 432, 94 }, { 448, 102 }, { 466, 86 }, { 486, 108 },
        { 502, 98 }, { 520, 112 }
    };
    static const ScenePt kMidLeft[] = {
        { 0, 138 }, { 16, 126 }, { 36, 136 }, { 54, 120 }, { 72, 132 }, { 92, 124 }, { 112, 140 },
        { 132, 134 }, { 154, 148 }, { 178, 144 }, { 202, 160 }, { 228, 168 }, { 252, 184 }, { 270, 205 }
    };
    static const ScenePt kMidRight[] = {
        { 262, 205 }, { 274, 188 }, { 294, 174 }, { 314, 164 }, { 336, 150 }, { 358, 154 }, { 380, 142 },
        { 402, 146 }, { 424, 130 }, { 444, 138 }, { 464, 126 }, { 484, 140 }, { 504, 130 }, { 520, 142 }
    };
    static const ScenePt kNearLeft[] = {
        { 0, 166 }, { 24, 158 }, { 48, 164 }, { 74, 156 }, { 100, 168 }, { 128, 162 }, { 156, 174 },
        { 184, 180 }, { 212, 192 }, { 240, 198 }, { 268, 205 }
    };
    static const ScenePt kNearRight[] = {
        { 268, 205 }, { 290, 198 }, { 318, 190 }, { 346, 180 }, { 372, 176 }, { 398, 164 }, { 424, 170 },
        { 448, 158 }, { 472, 168 }, { 496, 160 }, { 520, 170 }
    };

    auto toPoints = [&](const ScenePt* p, int n) {
        std::vector<gp::PointF> out;
        out.reserve(n);
        for (int i = 0; i < n; i++) out.push_back(S(p[i].x, p[i].y));
        return out;
    };
    auto drawLayer = [&](const ScenePt* ridge, int n, float bottomNorm,
                         float x0, int c0, float x1, int c1,
                         float, int, float, int, float) {
        (void)bottomNorm;
        std::vector<gp::PointF> top = toPoints(ridge, n);
        std::vector<gp::PointF> poly = top;
        poly.push_back(S(ridge[n - 1].x, bottomNorm));
        poly.push_back(S(ridge[0].x, bottomNorm));
        fillPolyXGradient(g, poly.data(), (int)poly.size(), x0, c0, x1, c1);
        // Ridge highlights are intentionally omitted: keep the mountain silhouettes soft.
    };

    const int nFarL = (int)(sizeof(kFarLeft) / sizeof(kFarLeft[0]));
    const int nFarR = (int)(sizeof(kFarRight) / sizeof(kFarRight[0]));
    const int nMidL = (int)(sizeof(kMidLeft) / sizeof(kMidLeft[0]));
    const int nMidR = (int)(sizeof(kMidRight) / sizeof(kMidRight[0]));
    const int nNearL = (int)(sizeof(kNearLeft) / sizeof(kNearLeft[0]));
    const int nNearR = (int)(sizeof(kNearRight) / sizeof(kNearRight[0]));

    drawLayer(kFarLeft, nFarL, 205.0f, 0.0f, 0xC4245A75, 292.0f, 0x201B3354,
              0.0f, 0, 290.0f, 0, 1.05f);
    drawLayer(kFarRight, nFarR, 205.0f, 520.0f, 0xC63E357C, 252.0f, 0x20171E38,
              258.0f, 0, 520.0f, 0, 1.05f);
    drawLayer(kMidLeft, nMidL, 205.0f, 0.0f, 0xD6173F56, 286.0f, 0x00102236,
              0.0f, 0, 286.0f, 0, 0.9f);
    drawLayer(kMidRight, nMidR, 205.0f, 520.0f, 0xD62C2660, 268.0f, 0x0013142C,
              268.0f, 0, 520.0f, 0, 0.9f);

    // Sparse back row of pines for depth (kept quiet behind the subtitle).
    for (int i = 0; i < 8; i++) {
        float x = -2.0f + i * 17.0f + hash01(i * 5 + 2) * 4.0f;
        if (x > 140.0f) break;
        float baseN = ridgeYAt(kMidLeft, nMidL, x) + 2.0f;
        float h = 10.0f + hash01(i * 5 + 4) * 10.0f;
        gp::PointF bp = S(x, baseN);
        drawPine(g, bp.X, bp.Y + 2.0f * s, h * s, 0x99102A3F);
    }
    for (int i = 0; i < 8; i++) {
        float x = 522.0f - i * 17.0f - hash01(i * 5 + 32) * 4.0f;
        if (x < 390.0f) break;
        float baseN = ridgeYAt(kMidRight, nMidR, x) + 2.0f;
        float h = 10.0f + hash01(i * 5 + 36) * 10.0f;
        gp::PointF bp = S(x, baseN);
        drawPine(g, bp.X, bp.Y + 2.0f * s, h * s, 0x991E2146);
    }

    // Near silhouettes.
    drawLayer(kNearLeft, nNearL, 205.0f, 0.0f, 0xFF0B1728, 286.0f, 0xFF0A101D,
              0.0f, 0, 286.0f, 0, 0.8f);
    drawLayer(kNearRight, nNearR, 205.0f, 520.0f, 0xFF14152B, 266.0f, 0xFF0A101D,
              266.0f, 0, 520.0f, 0, 0.8f);

    // Foreground pine forest framing the left and right edges (softened, fewer shapes).
    for (int i = 0; i < 16; i++) {
        float x = -8.0f + i * 10.2f + hash01(i * 9 + 3) * 4.0f;
        if (x > 170.0f) break;
        float baseN = ridgeYAt(kNearLeft, nNearL, x) + 3.0f + hash01(i * 9 + 5) * 2.0f;
        float edge = 1.0f - clampf((x - 150.0f) / 150.0f, 0.0f, 1.0f) * 0.35f;
        float h = (15.0f + hash01(i * 9 + 7) * 15.0f) * edge;
        gp::PointF bp = S(x, baseN);
        drawPine(g, bp.X, bp.Y + 3.0f * s, h * s, 0xF2050B16);
    }
    for (int i = 0; i < 16; i++) {
        float x = 528.0f - i * 10.2f - hash01(i * 9 + 43) * 4.0f;
        if (x < 350.0f) break;
        float baseN = ridgeYAt(kNearRight, nNearR, x) + 3.0f + hash01(i * 9 + 45) * 2.0f;
        float edge = 1.0f - clampf((372.0f - x) / 150.0f, 0.0f, 1.0f) * 0.35f;
        float h = (15.0f + hash01(i * 9 + 47) * 15.0f) * edge;
        gp::PointF bp = S(x, baseN);
        drawPine(g, bp.X, bp.Y + 3.0f * s, h * s, 0xF2050B16);
    }

    // Fade the landscape into the midnight card body.
    {
        gp::LinearGradientBrush fade(gp::PointF(0.0f, fadeStart), gp::PointF(0.0f, fadeEnd),
                                     col(0x00090E1B), col(0xFF090E1B));
        fade.SetWrapMode(gp::WrapModeTileFlipXY);
        gp::Color fc[3] = { col(0x00090E1B), col(0x99090E1B), col(0xFF090E1B) };
        gp::REAL fp[3] = { 0.0f, 0.58f, 1.0f };
        fade.SetInterpolationColors(fc, fp, 3);
        g.FillRectangle(&fade, 0.0f, fadeStart, 520.0f, fadeEnd - fadeStart + 1.0f);
        gp::SolidBrush body(col(0xFF090E1B));
        g.FillRectangle(&body, 0.0f, fadeEnd, 520.0f, 578.0f - fadeEnd + 2.0f);
    }
}

// ----- Geometry constants -----

static const float kWinW = 520.0f, kWinH = 578.0f, kWinR = 18.0f;
static const float kCtrlY = 6.0f, kCtrlSize = 32.0f;
static const float kCloseX = kWinW - 12.0f - kCtrlSize;
static const float kMinX = kCloseX - kCtrlSize - 4.0f;
static const float kHeroDragBottom = 160.0f;

static const float kRefreshX = 396.0f, kRefreshY = 160.0f, kRefreshW = 98.0f, kRefreshH = 32.0f;

static const float kListX = 26.0f, kListY = 196.0f, kListW = 468.0f;
static const float kRowH = 60.0f, kRowGap = 8.0f, kRowStep = kRowH + kRowGap;
static const int kMaxVisibleRows = 4;
static const float kListH = kMaxVisibleRows * kRowH + (kMaxVisibleRows - 1) * kRowGap; // 264

static const float kStripX = 26.0f, kStripY = 468.0f, kStripW = 468.0f, kStripH = 32.0f;
static const float kRetryStripY = 452.0f, kRetryStripH = 48.0f;
static const float kBtnX = 26.0f, kBtnY = 508.0f, kBtnW = 468.0f, kBtnH = 48.0f;
static const float kBtnR = 12.0f;

enum HitAction {
    HIT_NONE = 0,
    HIT_MIN = 1,
    HIT_CLOSE = 2,
    HIT_REFRESH = 3,
    HIT_INJECT = 4,
    HIT_ROW = 5,
    HIT_HEADER = 6,
    HIT_DISMISS = 7,
    HIT_STRIP_DETAIL = 8
};

static bool inRect(float x, float y, float rx, float ry, float rw, float rh) {
    return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
}

static bool overlayActive() {
    return g_busy || g_successOverlayTicks > 0 || g_errorOverlay;
}

static bool retryMode() {
    return !overlayActive() && g_statusKind == 2;
}

static float currentRowW() {
    return kListW;
}

static float currentRowH() {
    return retryMode() ? 56.0f : kRowH;
}

static float currentRowStep() {
    return currentRowH() + kRowGap;
}

static float currentListH() {
    return kMaxVisibleRows * currentRowH() + (kMaxVisibleRows - 1) * kRowGap;
}

static float currentStripY() {
    return retryMode() ? kRetryStripY : kStripY;
}

static float currentStripH() {
    return retryMode() ? kRetryStripH : kStripH;
}

static int rowAt(float lx, float ly) {
    if (overlayActive()) return -1;
    float rowW = currentRowW();
    if (lx < kListX || lx > kListX + rowW) return -1;
    int visible = (int)g_clients.size() - g_listScroll;
    if (visible > kMaxVisibleRows) visible = kMaxVisibleRows;
    float rh = currentRowH();
    float step = currentRowStep();
    for (int i = 0; i < visible; i++) {
        float y = kListY + i * step;
        if (ly >= y && ly <= y + rh) return g_listScroll + i;
    }
    return -1;
}

static int actionAt(float lx, float ly) {
    if (inRect(lx, ly, kCloseX, kCtrlY, kCtrlSize, kCtrlSize)) return HIT_CLOSE;
    if (inRect(lx, ly, kMinX, kCtrlY, kCtrlSize, kCtrlSize)) return HIT_MIN;
    if (g_busy) {
        if (ly < 60.0f) return HIT_HEADER;
        return HIT_NONE;
    }
    if (g_successOverlayTicks > 0 || g_errorOverlay) {
        if (inRect(lx, ly, kBtnX, kBtnY, kBtnW, kBtnH)) return HIT_DISMISS;
        if (ly < 56.0f) return HIT_HEADER;
        if (g_successOverlayTicks > 0) return HIT_DISMISS;
        return HIT_NONE;
    }
    if (inRect(lx, ly, kRefreshX, kRefreshY, kRefreshW, kRefreshH)) return HIT_REFRESH;
    if (inRect(lx, ly, kBtnX, kBtnY, kBtnW, kBtnH)) return HIT_INJECT;
    if (retryMode() && inRect(lx, ly, kStripX, currentStripY(), kStripW, currentStripH())) return HIT_STRIP_DETAIL;
    if (rowAt(lx, ly) >= 0) return HIT_ROW;
    if (ly < kHeroDragBottom) return HIT_HEADER;
    return HIT_NONE;
}

static int selectedIndex() {
    for (size_t i = 0; i < g_clients.size(); i++) {
        if ((int)g_clients[i].pid == g_selectedPid) return (int)i;
    }
    return -1;
}

static void ensureSelectedVisible() {
    int idx = selectedIndex();
    if (idx < 0) return;
    if (idx < g_listScroll) g_listScroll = idx;
    if (idx >= g_listScroll + kMaxVisibleRows) g_listScroll = idx - (kMaxVisibleRows - 1);
    int maxScroll = (int)g_clients.size() > kMaxVisibleRows ? (int)g_clients.size() - kMaxVisibleRows : 0;
    if (g_listScroll > maxScroll) g_listScroll = maxScroll;
    if (g_listScroll < 0) g_listScroll = 0;
}

static std::wstring infoStatusText() {
    size_t n = g_clients.size();
    if (n == 0) return L"正在扫描运行中的客户端…";
    return L"检测到 " + std::to_wstring(n) + L" 个运行中的客户端";
}

static std::wstring sanitizeStatus(std::wstring s) {
    for (size_t i = 0; i < s.size(); i++) {
        if (s[i] == L'\r' || s[i] == L'\n' || s[i] == L'\t') s[i] = L' ';
    }
    while (!s.empty() && s.back() == L' ') s.pop_back();
    if (s.empty()) s = L"注入失败，请重试";
    return s;
}

static std::wstring formatUiError(const std::wstring& raw) {
    std::wstring clean = sanitizeStatus(raw);
    if (clean.find(L"错误码 5") != std::wstring::npos ||
        clean.find(L"拒绝访问") != std::wstring::npos ||
        clean.find(L"无法打开目标进程") != std::wstring::npos) {
        return L"权限不足：请确认游戏正在运行，并右键“以管理员身份运行”本注入器";
    }
    if (clean.find(L"aac_inject.dll") != std::wstring::npos) {
        return L"缺少注入组件 aac_inject.dll，请确认与本程序在同一目录";
    }
    if (clean.find(L"aac-agent.jar") != std::wstring::npos) {
        return L"未找到 aac-agent.jar，请将其置于本程序目录或先完成构建";
    }
    if (clean.find(L"注入超时") != std::wstring::npos) {
        return L"注入超时，请确认已进入世界后重试（或以管理员身份运行）";
    }
    return clean;
}

static std::wstring formatShortCause(const std::wstring& raw) {
    std::wstring clean = sanitizeStatus(raw);
    if (clean.find(L"错误码 5") != std::wstring::npos ||
        clean.find(L"拒绝访问") != std::wstring::npos ||
        clean.find(L"无法打开目标进程") != std::wstring::npos) {
        return L"权限不足，请右键以管理员身份运行本注入器";
    }
    if (clean.find(L"aac_inject.dll") != std::wstring::npos) {
        return L"缺少 aac_inject.dll，请与本程序放在同一目录";
    }
    if (clean.find(L"aac-agent.jar") != std::wstring::npos) {
        return L"未找到 aac-agent.jar，请放到程序目录或先完成构建";
    }
    if (clean.find(L"注入超时") != std::wstring::npos) {
        return L"注入超时，请确认已进入世界后重试";
    }
    return clean;
}

static bool clientInjectedByPid(DWORD pid) {
    for (const ClientInfo& c : g_clients) {
        if (c.pid == pid) return c.status == L"已注入";
    }
    return false;
}

static std::wstring stageLabel(LONG stage) {
    switch (stage) {
        case 0: return L"正在准备注入环境…";
        case 1: return L"正在连接目标游戏进程…";
        case 2: return L"正在加载注入组件…";
        case 3: return L"正在初始化 JVMTI 环境…";
        case 4: return L"正在加载 AAC Agent…";
        case 5: return L"正在应用字节码补丁…";
        default: return L"正在完成注入…";
    }
}

static float stageTargetProgress(LONG stage) {
    switch (stage) {
        case 0: return 0.14f;
        case 1: return 0.30f;
        case 2: return 0.50f;
        case 3: return 0.68f;
        case 4: return 0.84f;
        case 5: return 0.94f;
        default: return 0.96f;
    }
}

static void scanClients(bool force) {
    (void)force;
    std::vector<ClientInfo> next = scanClientsData();
    g_clients = next;
    if (g_selectedPid != 0) {
        bool found = false;
        for (const ClientInfo& c : g_clients) if ((int)c.pid == g_selectedPid) found = true;
        if (!found) g_selectedPid = 0;
    }
    if (g_selectedPid == 0 && !g_clients.empty()) {
        g_selectedPid = (int)g_clients[0].pid;
    }
    int maxScroll = (int)g_clients.size() > kMaxVisibleRows ? (int)g_clients.size() - kMaxVisibleRows : 0;
    if (g_listScroll > maxScroll) g_listScroll = maxScroll;
    if (g_listScroll < 0) g_listScroll = 0;
    if (g_statusKind == 0) g_statusText = infoStatusText();
}

static DWORD WINAPI injectWorker(LPVOID param) {
    InjectJob* job = (InjectJob*)param;
    InjectOutcome* outcome = new InjectOutcome(injectInto(job->pid, job->dll, job->jar));
    PostMessageW(job->hwnd, WM_APP_INJECT_DONE, outcome->ok ? 1 : 0, (LPARAM)outcome);
    delete job;
    return 0;
}

struct FindWindowData {
    DWORD pid = 0;
    HWND best = nullptr;
    LONG bestArea = 0;
};

static BOOL CALLBACK findWindowProc(HWND hwnd, LPARAM lparam) {
    FindWindowData* data = (FindWindowData*)lparam;
    DWORD wpid = 0;
    GetWindowThreadProcessId(hwnd, &wpid);
    if (wpid == data->pid && IsWindowVisible(hwnd)) {
        RECT r;
        if (GetWindowRect(hwnd, &r)) {
            LONG area = (r.right - r.left) * (r.bottom - r.top);
            if (area > data->bestArea) {
                data->bestArea = area;
                data->best = hwnd;
            }
        }
    }
    return TRUE;
}

static void focusGameWindow(DWORD pid) {
    FindWindowData data;
    data.pid = pid;
    EnumWindows(findWindowProc, (LPARAM)&data);
    if (data.best != nullptr) {
        SetForegroundWindow(data.best);
    }
}

static void startInject(HWND hwnd) {
    if (g_busy) return;
    int idx = selectedIndex();
    if (idx < 0 || idx >= (int)g_clients.size()) {
        g_statusKind = 2;
        g_statusText = L"请先在列表中选中要注入的游戏客户端";
        InvalidateRect(hwnd, nullptr, FALSE);
        return;
    }
    DWORD pid = g_clients[idx].pid;
    std::wstring dir = exeDir();
    std::wstring dll = dir + L"\\aac_inject.dll";
    std::wstring jar = resolveJar();
    g_busy = true;
    g_successOverlayTicks = 0;
    g_errorOverlay = false;
    g_attemptFailed = false;
    g_attemptFailedPid = 0;
    g_attemptFailedName.clear();
    g_attemptShortCause.clear();
    g_phase = 0;
    g_visualProgress = 0.10f;
    InterlockedExchange(&g_injectStage, 0);
    g_activeTargetPid = pid;
    g_activeTargetName = g_clients[idx].name;
    g_statusKind = 0;
    g_statusText = format(L"正在注入 PID %lu …", (unsigned long)pid);
    SetTimer(hwnd, kTimer, kTimerIntervalMs, nullptr);
    InjectJob* job = new InjectJob();
    job->hwnd = hwnd;
    job->pid = pid;
    job->dll = dll;
    job->jar = jar;
    HANDLE thread = CreateThread(nullptr, 0, injectWorker, job, 0, nullptr);
    if (thread == nullptr) {
        delete job;
        g_busy = false;
        g_statusKind = 2;
        g_statusText = L"无法启动注入线程，请重试";
        g_attemptFailed = true;
        g_attemptFailedPid = pid;
        g_attemptFailedName = g_activeTargetName;
        g_attemptShortCause = g_statusText;
        g_errorOverlay = true;
        SetTimer(hwnd, kTimer, kErrorTimerIntervalMs, nullptr);
    } else {
        CloseHandle(thread);
    }
    InvalidateRect(hwnd, nullptr, FALSE);
}

static void dismissOverlay(HWND hwnd) {
    if (g_busy) return;
    bool changed = false;
    if (g_successOverlayTicks > 0) {
        g_successOverlayTicks = 0;
        changed = true;
    }
    if (g_errorOverlay) {
        g_errorOverlay = false;
        changed = true;
        scanClients(false);
    }
    if (changed) {
        SetTimer(hwnd, kTimer, kIdleTimerIntervalMs, nullptr);
        InvalidateRect(hwnd, nullptr, FALSE);
    }
}

// ----- Client cube badges -----

struct BadgeStyle {
    int top1, top2;
    int left1, left2;
    int right1, right2;
    int accent;
    int kind; // 0 grass, 1 forge, 2 optifine, 3 lunar, 4 cheatbreaker
};

static BadgeStyle badgeStyleFor(const std::wstring& name) {
    BadgeStyle b;
    if (name.find(L"CheatBreaker") != std::wstring::npos) {
        b = { (int)0xFFFFE0A3, (int)0xFFFB923C, (int)0xFFC2410C, (int)0xFF7C2D12, (int)0xFFD4501F, (int)0xFF9A3412, (int)0xFFFDE68A, 4 };
    } else if (name.find(L"Lunar") != std::wstring::npos) {
        b = { (int)0xFFE4DBFF, (int)0xFFA78BFA, (int)0xFF6238D6, (int)0xFF3B1F8F, (int)0xFF7450E8, (int)0xFF4B2FB0, (int)0xFFDDD6FE, 3 };
    } else if (name.find(L"Forge") != std::wstring::npos) {
        b = { (int)0xFFC7D8FF, (int)0xFF6D8DFB, (int)0xFF3F52B5, (int)0xFF232C68, (int)0xFF34459C, (int)0xFF1E2858, (int)0xFFF59E0B, 1 };
    } else if (name.find(L"OptiFine") != std::wstring::npos) {
        b = { (int)0xFF9FF8EC, (int)0xFF2DD4BF, (int)0xFF0E7C77, (int)0xFF064E4C, (int)0xFF0F8E88, (int)0xFF0A5F5D, (int)0xFFCCFBF1, 2 };
    } else {
        b = { (int)0xFFA8F07A, (int)0xFF4FC56B, (int)0xFF935F3E, (int)0xFF62391F, (int)0xFF7E4E32, (int)0xFF56311B, (int)0xFF86EFAC, 0 };
    }
    return b;
}

static gp::PointF quadPoint(const gp::PointF q[4], float u, float v) {
    float ax = q[0].X + (q[1].X - q[0].X) * u;
    float ay = q[0].Y + (q[1].Y - q[0].Y) * u;
    float bx = q[3].X + (q[2].X - q[3].X) * u;
    float by = q[3].Y + (q[2].Y - q[3].Y) * u;
    return gp::PointF(ax + (bx - ax) * v, ay + (by - ay) * v);
}

static void fillFacePatch(gp::Graphics& g, const gp::PointF q[4], float u0, float v0,
                          float u1, float v1, int argb) {
    gp::PointF pts[4] = {
        quadPoint(q, u0, v0), quadPoint(q, u1, v0),
        quadPoint(q, u1, v1), quadPoint(q, u0, v1)
    };
    gp::SolidBrush br(col(argb));
    g.FillPolygon(&br, pts, 4);
}

static void drawClientBadge(gp::Graphics& g, float cx, float cy, float s,
                            const std::wstring& name, bool selected) {
    BadgeStyle st = badgeStyleFor(name);

    // Soft ground shadow only; keep outer glow off rows.
    drawEllipseAura(g, cx, cy + s * 1.06f, s * 1.02f, s * 0.30f, 0x55000000, 0x00000000);
    (void)selected;

    float topY = cy - s * 0.92f;
    float shoulderY = cy - s * 0.40f;
    float midY = cy + s * 0.10f;
    float sideY = cy + s * 0.48f;
    float botY = cy + s * 1.0f;
    float halfW = s * 0.86f;

    // Face quads in consistent UV order: top = [L, T, R, B], left/right = [TL, TR, BR, BL].
    gp::PointF topQ[4] = { {cx - halfW, shoulderY}, {cx, topY}, {cx + halfW, shoulderY}, {cx, midY} };
    gp::PointF leftQ[4] = { {cx - halfW, shoulderY}, {cx, midY}, {cx, botY}, {cx - halfW, sideY} };
    gp::PointF rightQ[4] = { {cx, midY}, {cx + halfW, shoulderY}, {cx + halfW, sideY}, {cx, botY} };

    gp::LinearGradientBrush topBr(gp::PointF(cx - halfW, topY), gp::PointF(cx + halfW, topY),
                                  col(st.top1), col(st.top2));
    topBr.SetWrapMode(gp::WrapModeTileFlipXY);
    g.FillPolygon(&topBr, topQ, 4);
    gp::LinearGradientBrush leftBr(gp::PointF(cx - halfW, shoulderY), gp::PointF(cx, botY),
                                   col(st.left1), col(st.left2));
    leftBr.SetWrapMode(gp::WrapModeTileFlipXY);
    g.FillPolygon(&leftBr, leftQ, 4);
    gp::LinearGradientBrush rightBr(gp::PointF(cx, midY), gp::PointF(cx + halfW, sideY),
                                    col(st.right1), col(st.right2));
    rightBr.SetWrapMode(gp::WrapModeTileFlipXY);
    g.FillPolygon(&rightBr, rightQ, 4);

    // Pixel texture per client family.
    if (st.kind == 0) {
        fillFacePatch(g, topQ, 0.14f, 0.22f, 0.42f, 0.52f, 0x3A8CF27F);
        fillFacePatch(g, topQ, 0.56f, 0.46f, 0.82f, 0.76f, 0x2E46B35F);
        fillFacePatch(g, topQ, 0.32f, 0.08f, 0.46f, 0.20f, 0x2EFFFFFF);
        fillFacePatch(g, leftQ, 0.02f, 0.00f, 0.30f, 0.18f, 0xD266D162);
        fillFacePatch(g, leftQ, 0.28f, 0.00f, 0.52f, 0.13f, 0xCC57C457);
        fillFacePatch(g, leftQ, 0.54f, 0.00f, 0.86f, 0.17f, 0xD264CE5F);
        fillFacePatch(g, leftQ, 0.20f, 0.58f, 0.44f, 0.74f, 0x3078482D);
        fillFacePatch(g, rightQ, 0.02f, 0.00f, 0.30f, 0.15f, 0xC25BBF52);
        fillFacePatch(g, rightQ, 0.40f, 0.00f, 0.72f, 0.18f, 0xCC54B94D);
        fillFacePatch(g, rightQ, 0.62f, 0.52f, 0.86f, 0.70f, 0x305F3822);
    } else if (st.kind == 1) {
        fillFacePatch(g, topQ, 0.16f, 0.18f, 0.40f, 0.44f, 0x40E6EFFF);
        fillFacePatch(g, topQ, 0.48f, 0.34f, 0.86f, 0.72f, 0x28FFFFFF);
        fillFacePatch(g, leftQ, 0.02f, 0.42f, 0.98f, 0.60f, 0xCCF59E0B);
        fillFacePatch(g, rightQ, 0.02f, 0.42f, 0.98f, 0.60f, 0xCCD97706);
        fillFacePatch(g, leftQ, 0.20f, 0.14f, 0.36f, 0.30f, 0x30FFFFFF);
        fillFacePatch(g, rightQ, 0.68f, 0.66f, 0.86f, 0.82f, 0x30000000);
    } else if (st.kind == 2) {
        fillFacePatch(g, topQ, 0.34f, 0.16f, 0.60f, 0.48f, 0x66FFFFFF);
        fillFacePatch(g, topQ, 0.52f, 0.58f, 0.86f, 0.86f, 0x2EFFFFFF);
        fillFacePatch(g, leftQ, 0.22f, 0.24f, 0.48f, 0.42f, 0x30FFFFFF);
        fillFacePatch(g, rightQ, 0.52f, 0.46f, 0.78f, 0.64f, 0x30000000);
        // Central diamond glint on the top face.
        gp::PointF d[4] = {
            quadPoint(topQ, 0.50f, 0.10f), quadPoint(topQ, 0.68f, 0.48f),
            quadPoint(topQ, 0.50f, 0.88f), quadPoint(topQ, 0.32f, 0.48f)
        };
        gp::Pen dp(col(0x88EFFFFB), 1.0f);
        g.DrawPolygon(&dp, d, 4);
    } else if (st.kind == 3) {
        fillFacePatch(g, topQ, 0.18f, 0.18f, 0.42f, 0.46f, 0x44FFFFFF);
        fillFacePatch(g, topQ, 0.56f, 0.46f, 0.84f, 0.74f, 0x26000000);
        fillFacePatch(g, leftQ, 0.15f, 0.32f, 0.60f, 0.58f, 0x24000000);
        // Crescent moon on the right face.
        gp::PointF mp = quadPoint(rightQ, 0.50f, 0.46f);
        drawCircle(g, mp.X, mp.Y, s * 0.25f, 0xE8F5F3FF);
        drawCircle(g, mp.X + s * 0.10f, mp.Y - s * 0.04f, s * 0.22f, st.right1);
        drawCircle(g, mp.X - s * 0.26f, mp.Y - s * 0.18f, 1.0f, 0xB0FFFFFF);
        drawCircle(g, mp.X - s * 0.12f, mp.Y + s * 0.26f, 0.8f, 0x80FFFFFF);
    } else {
        fillFacePatch(g, topQ, 0.16f, 0.18f, 0.40f, 0.44f, 0x44FFF2CC);
        fillFacePatch(g, topQ, 0.54f, 0.48f, 0.82f, 0.76f, 0x2E000000);
        fillFacePatch(g, leftQ, 0.10f, 0.30f, 0.42f, 0.52f, 0x28FFE0B2);
        // Lightning bolt on the right face.
        gp::PointF bp = quadPoint(rightQ, 0.50f, 0.48f);
        float bs = s * 0.44f;
        gp::PointF bolt[7] = {
            gp::PointF(bp.X + bs * 0.12f, bp.Y - bs * 0.50f),
            gp::PointF(bp.X - bs * 0.34f, bp.Y + bs * 0.06f),
            gp::PointF(bp.X - bs * 0.04f, bp.Y + bs * 0.06f),
            gp::PointF(bp.X - bs * 0.14f, bp.Y + bs * 0.52f),
            gp::PointF(bp.X + bs * 0.34f, bp.Y - bs * 0.08f),
            gp::PointF(bp.X + bs * 0.04f, bp.Y - bs * 0.08f),
            gp::PointF(bp.X + bs * 0.24f, bp.Y - bs * 0.50f)
        };
        gp::SolidBrush boltBr(col(0xF2FFFBEB));
        g.FillPolygon(&boltBr, bolt, 7);
    }

    // Crisp edges and top rim light.
    gp::Pen edge(col(0x66050A14), 1.0f);
    edge.SetLineJoin(gp::LineJoinRound);
    g.DrawPolygon(&edge, topQ, 4);
    g.DrawPolygon(&edge, leftQ, 4);
    g.DrawPolygon(&edge, rightQ, 4);
    gp::Pen rim(col(0x44FFFFFF), 0.9f);
    rim.SetLineJoin(gp::LineJoinRound);
    gp::PointF rimPts[3] = { topQ[0], topQ[1], topQ[2] };
    g.DrawLines(&rim, rimPts, 3);
    g.DrawLine(&rim, leftQ[0].X, leftQ[0].Y, leftQ[1].X, leftQ[1].Y);
    g.DrawLine(&rim, rightQ[0].X, rightQ[0].Y, rightQ[1].X, rightQ[1].Y);
}

static void drawEmptyStackIcon(gp::Graphics& g, float cx, float cy) {
    drawEllipseAura(g, cx, cy, 56.0f, 42.0f, 0x1467E8F9, 0x0067E8F9);
    struct Plane { float yOff, w, h; int fill, line; float lw; };
    const Plane planes[3] = {
        { 11.0f, 46.0f, 21.0f, (int)0x10182A40, (int)0x55338BA8, 1.2f },
        { 0.0f, 48.0f, 22.0f, (int)0x24182A40, (int)0xAA3AA5C0, 1.4f },
        { -11.0f, 48.0f, 22.0f, (int)0xE6153345, (int)0xFF67E8F9, 1.7f }
    };
    for (int i = 0; i < 3; i++) {
        const Plane& p = planes[i];
        float y = cy + p.yOff;
        gp::PointF pts[4] = {
            gp::PointF(cx, y - p.h * 0.5f), gp::PointF(cx + p.w * 0.5f, y),
            gp::PointF(cx, y + p.h * 0.5f), gp::PointF(cx - p.w * 0.5f, y)
        };
        if (i == 2) {
            gp::LinearGradientBrush br(pts[3], pts[1], col(0xFF173C4C), col(0xFF0F2132));
            g.FillPolygon(&br, pts, 4);
        } else {
            gp::SolidBrush br(col(p.fill));
            g.FillPolygon(&br, pts, 4);
        }
        gp::Pen pen(col(p.line), p.lw);
        pen.SetLineJoin(gp::LineJoinRound);
        g.DrawPolygon(&pen, pts, 4);
    }
    // Small inner facet on the top plane.
    float ty = cy - 11.0f;
    gp::PointF inner[4] = {
        gp::PointF(cx, ty - 5.6f), gp::PointF(cx + 11.0f, ty),
        gp::PointF(cx, ty + 5.6f), gp::PointF(cx - 11.0f, ty)
    };
    gp::Pen ip(col(0xAA9FF3FF), 1.0f);
    g.DrawPolygon(&ip, inner, 4);
    drawCircle(g, cx, ty, 1.8f, 0xFFB6F5FF);
}

// ----- Component painting -----

static void paintBase(gp::Graphics& g) {
    fillRoundTriGradient(g, 0.0f, 0.0f, kWinW, kWinH, 0.0f,
                         0xFF0B1020, 0xFF090F1C, 0xFF080C17,
                         0.0f, 0.0f, 0.0f, kWinH, 0.5f);
}

static void paintTopBar(gp::Graphics& g) {
    bool minHover = (g_hoverAction == HIT_MIN);
    bool minPress = (g_pressedAction == HIT_MIN && minHover);
    if (minHover) {
        fillRound(g, kMinX, kCtrlY, kCtrlSize, kCtrlSize, 8.0f, minPress ? 0x40152036 : 0x24FFFFFF);
        strokeRound(g, kMinX, kCtrlY, kCtrlSize, kCtrlSize, 8.0f, 1.0f, 0x33FFFFFF);
    }
    bool closeHover = (g_hoverAction == HIT_CLOSE);
    bool closePress = (g_pressedAction == HIT_CLOSE && closeHover);
    if (closeHover) {
        fillRound(g, kCloseX, kCtrlY, kCtrlSize, kCtrlSize, 8.0f, closePress ? 0x88C8324A : 0x44E03E4E);
        strokeRound(g, kCloseX, kCtrlY, kCtrlSize, kCtrlSize, 8.0f, 1.0f, 0x80F87171);
    }
    float minOff = minPress ? 1.0f : 0.0f;
    float closeOff = closePress ? 1.0f : 0.0f;

    float minCx = kMinX + kCtrlSize * 0.5f;
    float minCy = kCtrlY + kCtrlSize * 0.5f + minOff;
    gp::Pen minPen(col(minHover ? 0xFFFFFFFF : 0xFFD3E1F3), 1.6f);
    minPen.SetStartCap(gp::LineCapRound);
    minPen.SetEndCap(gp::LineCapRound);
    g.DrawLine(&minPen, minCx - 5.5f, minCy, minCx + 5.5f, minCy);

    float closeCx = kCloseX + kCtrlSize * 0.5f;
    float closeCy = kCtrlY + kCtrlSize * 0.5f + closeOff;
    gp::Pen closePen(col(closeHover ? 0xFFFFFFFF : 0xFFD3E1F3), 1.6f);
    closePen.SetStartCap(gp::LineCapRound);
    closePen.SetEndCap(gp::LineCapRound);
    g.DrawLine(&closePen, closeCx - 4.6f, closeCy - 4.6f, closeCx + 4.6f, closeCy + 4.6f);
    g.DrawLine(&closePen, closeCx + 4.6f, closeCy - 4.6f, closeCx - 4.6f, closeCy + 4.6f);
}

static void paintHeroBrand(gp::Graphics& g) {
    const float markSize = 60.0f;
    const float markY = 30.0f;
    const float wordSize = 46.0f;
    const float wordY = markY - 1.3f;
    const float spacing = 1.2f;
    const float gap = 14.0f;
    float wordW = measureSpacedWidth(g, L"AAC", wordSize, true, spacing, true);
    float total = markSize + gap + wordW;
    float startX = kWinW * 0.5f - total * 0.5f + 1.3f;
    float markX = startX;
    float wordX = startX + markSize + gap;

    drawAacLogoMark(g, markX, markY, markSize, true, 0.35f);
    drawSpacedTextAt(g, L"AAC", wordX, wordY, markSize, wordSize, 0xFFF8FBFF, true, spacing, true);

    // Subtitle centered at y=123 (13 px, slight tracking to match the mockup width).
    const std::wstring sub = L"Aether Assist Client  \u00b7  Minecraft 1.8.9";
    drawSpacedText(g, sub, kWinW * 0.5f, 113.5f, 16.0f, 13.0f, 0xFFD8E6F8, false, 0.33f);
}

static void paintSectionHeader(gp::Graphics& g) {
    // Title + running count pill (center y=176).
    const float cy = 176.0f;
    const std::wstring title = L"选择客户端";
    const float titleX = kListX;
    drawText(g, title, titleX, cy - 11.0f, 200.0f, 22.0f, 16.0f, 0xFFF2F7FF, true);
    float tw = measureTextWidth(g, title, 16.0f, true);
    std::wstring count = std::to_wstring(g_clients.size());
    float cw = measureTextWidth(g, count, 11.0f, true);
    float pillW = 26.0f;
    if (cw + 14.0f > pillW) pillW = cw + 14.0f;
    float pillH = 20.0f;
    float pillX = titleX + tw + 7.0f;
    float pillY = cy - pillH * 0.5f;
    fillRound(g, pillX, pillY, pillW, pillH, 10.0f, 0xFF1A2940);
    strokeRound(g, pillX, pillY, pillW, pillH, 10.0f, 1.0f, 0xFF2B3C58);
    drawText(g, count, pillX, pillY, pillW, pillH, 11.0f, 0xFFD3E2F8, true, 1);

    // Refresh control (14 px icon + 12 px label + 11 px F5 keycap, right aligned to x=494).
    bool hover = (g_hoverAction == HIT_REFRESH);
    bool press = (g_pressedAction == HIT_REFRESH && hover);
    float yoff = press ? 1.0f : 0.0f;
    if (hover) {
        fillRound(g, kRefreshX, kRefreshY, kRefreshW, kRefreshH, 8.0f,
                  press ? 0xFF111C2F : 0xFF16243B);
        strokeRound(g, kRefreshX, kRefreshY, kRefreshW, kRefreshH, 8.0f, 1.0f, 0xFF354961);
    }
    float keyW = 32.0f, keyH = 20.0f;
    float keyX = kRefreshX + kRefreshW - keyW;
    float keyY = cy - keyH * 0.5f;
    const std::wstring refreshLabel = L"刷新";
    float labelW = measureTextWidth(g, refreshLabel, 12.0f, false);
    float labelX = keyX - 10.0f - labelW;
    float iconCx = labelX - 9.0f - 7.0f;
    float rcy = cy + yoff;
    drawRefreshIcon(g, iconCx, rcy, 7.0f, hover ? 0xFF67E8F9 : 0xFFAABCD4, 1.5f);
    drawText(g, refreshLabel, labelX, cy - 8.0f + yoff, labelW + 6.0f, 16.0f, 12.0f,
             hover ? 0xFFFFFFFF : 0xFFD3E2F8, false);
    fillRound(g, keyX, keyY + yoff, keyW, keyH, 5.0f, 0xFF10182A);
    strokeRound(g, keyX, keyY + yoff, keyW, keyH, 5.0f, 1.0f, hover ? 0xFF506E8C : 0xFF354761);
    drawText(g, L"F5", keyX, keyY + yoff, keyW, keyH, 11.0f, hover ? 0xFFE6F1FF : 0xFFC6D8EF, true, 1);
}

static void drawStatusPill(gp::Graphics& g, float x, float y, float w, float h,
                           const std::wstring& text, int style, bool showCheck, bool emphasize) {
    (void)emphasize;
    float cy = y + h * 0.5f;
    int contentColor = 0xFFAABCD4;
    if (style == 1) {
        // Selected (quiet flat teal pill).
        fillRound(g, x, y, w, h, h * 0.5f, 0xFF153C45);
        contentColor = 0xFF74EBD0;
    } else if (style == 2) {
        // Injected (quiet flat emerald pill).
        fillRound(g, x, y, w, h, h * 0.5f, 0xFF102B23);
        contentColor = 0xFF74EBD0;
    } else {
        fillRound(g, x, y, w, h, h * 0.5f, 0xFF172237);
        contentColor = 0xFFAABCD4;
    }

    float tsize = 12.0f;
    bool bold = style != 0;
    float tw = measureTextWidth(g, text, tsize, bold);
    float iconW = 12.0f;
    float gap = 5.0f;
    float group = iconW + gap + tw;
    float startX = x + (w - group) * 0.5f;
    float icx = startX + iconW * 0.5f;
    if (showCheck) {
        drawCheckIcon(g, icx, cy, 11.0f, 1.9f, contentColor);
    } else {
        gp::Pen ring(col(contentColor), 1.4f);
        g.DrawEllipse(&ring, icx - 5.0f, cy - 5.0f, 10.0f, 10.0f);
        drawCircle(g, icx, cy, 1.5f, withAlpha(contentColor, 120));
    }
    drawText(g, text, startX + iconW + gap - 1.0f, y, tw + 8.0f, h, tsize, contentColor, bold);
}

static int pillStyleFor(bool selected, bool injected) {
    if (injected) return 2;
    if (selected) return 1;
    return 0;
}

static void paintEmptyState(gp::Graphics& g) {
    float x = kListX, y = kListY, w = kListW, h = kListH;
    fillRound(g, x, y, w, h, 12.0f, 0xFF10182A);
    strokeRound(g, x, y, w, h, 12.0f, 1.0f, 0xFF26344C);

    const float cx = x + w * 0.5f;
    drawEmptyStackIcon(g, cx, y + 90.0f);
    drawText(g, L"未检测到游戏客户端", x + 24.0f, y + 134.0f, w - 48.0f, 24.0f,
             17.0f, 0xFFF2F7FF, true, 1);
    drawText(g, L"请先启动 Minecraft / Lunar / CheatBreaker", x + 24.0f, y + 170.0f, w - 48.0f, 18.0f,
             13.0f, 0xFFC2D1E5, false, 1);
    drawText(g, L"进入世界后将自动出现在此列表", x + 24.0f, y + 192.0f, w - 48.0f, 18.0f,
             13.0f, 0xFFC2D1E5, false, 1);
}

static void paintClientList(gp::Graphics& g) {
    if (g_clients.empty()) {
        paintEmptyState(g);
        return;
    }
    float rowW = currentRowW();
    float rowH = currentRowH();
    float step = currentRowStep();
    bool hasScroll = (int)g_clients.size() > kMaxVisibleRows;
    int visible = (int)g_clients.size() - g_listScroll;
    if (visible > kMaxVisibleRows) visible = kMaxVisibleRows;
    const float pillW = 78.0f, pillH = 26.0f;

    for (int i = 0; i < visible; i++) {
        int idx = g_listScroll + i;
        const ClientInfo& c = g_clients[idx];
        float y = kListY + i * step;
        bool selected = ((int)c.pid == g_selectedPid);
        bool hovered = (g_hoverRow == idx && !overlayActive());

        if (selected) {
            // Quiet selection: flat fill + one 1 px teal rim, no rail/halo.
            fillRound(g, kListX, y, rowW, rowH, 12.0f, 0xFF142839);
            strokeRound(g, kListX, y, rowW, rowH, 12.0f, 1.0f, 0xFF55D8D2);
            if (g_keyboardNav) {
                strokeRound(g, kListX + 2.0f, y + 2.0f, rowW - 4.0f, rowH - 4.0f, 10.0f, 2.0f, 0xFF67E8F9);
            }
        } else {
            fillRound(g, kListX, y, rowW, rowH, 12.0f, hovered ? 0xFF172338 : 0xFF10182A);
            strokeRound(g, kListX, y, rowW, rowH, 12.0f, 1.0f, hovered ? 0xFF354961 : 0xFF26344C);
        }

        // Isometric client cube badge (30 px wide, centered at x=57).
        drawClientBadge(g, kListX + 31.0f, y + rowH * 0.5f, 17.5f, c.name, selected);

        // Name + PID / running state.
        float pillX = kListX + rowW - pillW - 14.0f;
        float pillY = y + (rowH - pillH) * 0.5f;
        float textX = kListX + 60.0f; // glyph origin lands at x=88
        float maxNameW = pillX - 14.0f - textX;
        if (maxNameW < 40.0f) maxNameW = 40.0f;
        std::wstring visibleName = ellipsizeMiddle(g, c.name, maxNameW, 15.0f, true);
        if (hovered && visibleName != c.name) g_paintTooltip = c.name;
        float nameY = y + (rowH >= 59.0f ? 9.0f : 8.0f);
        drawText(g, visibleName, textX, nameY, maxNameW, 20.0f, 15.0f, 0xFFF2F7FF, true);
        wchar_t sub[128];
        swprintf(sub, 128, L"PID %lu  \u00b7  运行中", (unsigned long)c.pid);
        float metaY = y + (rowH >= 59.0f ? 33.0f : 32.0f);
        drawText(g, sub, textX, metaY, pillX - 14.0f - textX, 16.0f, 12.0f, 0xFFAABCD4, false);

        // State pill. Selection and latest failed attempt are kept separate from
        // the scanned injection state, so a failed retry never reads as success.
        bool injected = (c.status == L"已注入");
        std::wstring pillText;
        bool showCheck = true;
        if (injected) pillText = L"已注入";
        else if (selected) pillText = L"已选择";
        else { pillText = L"未注入"; showCheck = false; }
        int style = pillStyleFor(selected, injected);
        drawStatusPill(g, pillX, pillY, pillW, pillH, pillText, style, showCheck, false);
    }

    // Neutral slim scrollbar aligned to the list's right padding when over four clients.
    if (hasScroll) {
        float trackX = kListX + kListW - 8.5f, trackW = 3.0f;
        float trackY = kListY + 1.0f;
        float trackH = currentListH() - 2.0f;
        fillRound(g, trackX, trackY, trackW, trackH, 2.0f, 0xFF1B293F);
        int total = (int)g_clients.size();
        float thumbH = trackH * (float)kMaxVisibleRows / (float)total;
        if (thumbH < 34.0f) thumbH = 34.0f;
        int maxScroll = total - kMaxVisibleRows;
        float ratio = maxScroll > 0 ? (float)g_listScroll / (float)maxScroll : 0.0f;
        float thumbY = trackY + (trackH - thumbH) * ratio;
        fillRound(g, trackX, thumbY, trackW, thumbH, 2.0f, 0xFF748DAF);
    }
}

static void paintStatusStrip(gp::Graphics& g) {
    int sel = selectedIndex();

    // Empty state: show the single refresh cadence hint, no duplicate waiting strip.
    if (g_clients.empty()) {
        const std::wstring hint = L"每 1.5 秒自动刷新  \u00b7  也可按 F5";
        drawText(g, hint, kStripX, kStripY + 8.0f, kStripW, 16.0f, 13.0f, 0xFFAABCD4, false, 1);
        return;
    }

    if (g_statusKind == 2) {
        // Inline retry/error strip: 48 px at y=452, two 16 px lines with 8 px padding.
        const float x = kStripX, y = kRetryStripY, w = kStripW, h = kRetryStripH;
        bool hover = (g_hoverAction == HIT_STRIP_DETAIL);
        fillRound(g, x, y, w, h, 10.0f, 0xFF261722);
        strokeRound(g, x, y, w, h, 10.0f, 1.0f, hover ? 0xFF8A3A4D : 0xFF5A2633);
        drawAlertBadge(g, x + 31.0f, y + h * 0.5f, 9.0f, 0xFF4A1D2A, 0xFFFB7185, 1.7f);

        DWORD tpid = g_attemptFailedPid;
        std::wstring tname = g_attemptFailedName;
        if (tname.empty()) {
            if (sel >= 0 && sel < (int)g_clients.size()) {
                tname = g_clients[sel].name;
                tpid = g_clients[sel].pid;
            } else {
                tname = L"未知目标";
            }
        }
        bool priorValid = (tpid != 0) && clientInjectedByPid(tpid);
        std::wstring tag = priorValid ? L"先前已注入仍有效" : L"本次注入失败";
        int tagColor = priorValid ? 0xFF74EBD0 : 0xFFFB9BAB;
        float tagSize = 12.0f;
        float tagW = measureTextWidth(g, tag, tagSize, false);
        float tagX = x + w - 14.0f - tagW;
        float textX = x + 60.0f;

        // Line 1 (y+8..y+24): target identity + right-aligned state tag.
        std::wstring suffix = L"  \u00b7  PID " + std::to_wstring((unsigned long)tpid);
        float suffixW = measureTextWidth(g, suffix, 12.0f, false);
        float nameMaxW = tagX - 12.0f - textX - suffixW;
        if (nameMaxW < 40.0f) nameMaxW = 40.0f;
        std::wstring visName = ellipsizeMiddle(g, tname, nameMaxW, 13.0f, true);
        if (hover && visName != tname) g_paintTooltip = tname;
        float visNameW = measureTextWidth(g, visName, 13.0f, true);
        drawText(g, visName, textX, y + 8.0f, nameMaxW, 16.0f, 13.0f, 0xFFFFD6DC, true);
        drawText(g, suffix, textX + visNameW, y + 8.0f, suffixW + 6.0f, 16.0f, 12.0f, 0xFFE6B9C2, false);
        drawText(g, tag, tagX, y + 8.0f, tagW + 6.0f, 16.0f, tagSize, tagColor, false);

        // Line 2 (y+24..y+40): short cause, keeping aac-agent.jar as one unit.
        std::wstring prefix = priorValid ? L"本次重试失败：" : L"";
        float prefixW = measureTextWidth(g, prefix, 12.0f, false);
        float causeX = textX;
        if (!prefix.empty()) {
            drawText(g, prefix, causeX, y + 24.0f, prefixW + 6.0f, 16.0f, 12.0f, 0xFFFB9BAB, false);
            causeX += prefixW;
        }
        std::wstring cause = g_attemptShortCause;
        if (cause.empty()) cause = g_statusText;
        if (cause.empty()) cause = L"注入失败，请重试";
        float causeMaxW = x + w - 14.0f - causeX;
        std::wstring visCause = ellipsizeEnd(g, cause, causeMaxW, 12.0f, false);
        drawText(g, visCause, causeX, y + 24.0f, causeMaxW, 16.0f, 12.0f, 0xFFFFD6DC, false);
        return;
    }

    const float x = kStripX, y = kStripY, w = kStripW, h = kStripH;
    const float cy = y + h * 0.5f;

    if (g_statusKind == 1) {
        fillRound(g, x, y, w, h, 9.0f, 0xFF0E241D);
        strokeRound(g, x, y, w, h, 9.0f, 1.0f, 0xFF1F6E4F);
        drawCheckIcon(g, x + 31.0f, cy, 12.0f, 1.9f, 0xFF74EBD0);
        drawText(g, L"注入成功 \u00b7 已切回游戏，按 ~ 打开功能菜单",
                 x + 60.0f, y, w - 60.0f - 88.0f, h, 12.0f, 0xFF74EBD0, true);
        if (sel >= 0 && sel < (int)g_clients.size()) {
            std::wstring pid = L"PID " + std::to_wstring((unsigned long)g_clients[sel].pid);
            drawText(g, pid, x + w - 88.0f, y, 74.0f, h, 12.0f, 0xFF6FC9A2, false, 2);
        }
    } else {
        fillRound(g, x, y, w, h, 9.0f, 0xFF10182A);
        strokeRound(g, x, y, w, h, 9.0f, 1.0f, 0xFF26344C);
        if (sel >= 0 && sel < (int)g_clients.size()) {
            const ClientInfo& c = g_clients[sel];
            bool injected = (c.status == L"已注入");
            drawCircle(g, x + 31.0f, cy, 2.8f, 0xFF67E8F9);
            const std::wstring hint = injected ? L"已注入 \u00b7 可重新注入" : L"双击或按 Enter 注入";
            float hintW = measureTextWidth(g, hint, 12.0f, false);
            drawText(g, hint, x + w - 14.0f - hintW - 8.0f, y + 8.0f, hintW + 8.0f, 16.0f,
                     12.0f, 0xFFAABCD4, false, 2);
            float textX = x + 60.0f;
            std::wstring suffix = L" \u00b7 PID " + std::to_wstring((unsigned long)c.pid);
            float suffixW = measureTextWidth(g, suffix, 12.0f, false);
            float maxNameW = (x + w - 14.0f - hintW - 8.0f) - 12.0f - textX - suffixW;
            if (maxNameW < 40.0f) maxNameW = 40.0f;
            std::wstring visName = ellipsizeMiddle(g, c.name, maxNameW, 13.0f, true);
            float visNameW = measureTextWidth(g, visName, 13.0f, true);
            drawText(g, visName, textX, y + 7.0f, maxNameW, 18.0f, 13.0f, 0xFFF2F7FF, true);
            drawText(g, suffix, textX + visNameW, y + 7.0f, suffixW + 6.0f, 18.0f, 12.0f, 0xFFAABCD4, false);
        } else {
            drawText(g, L"请选择一个客户端", x + 60.0f, y, w - 74.0f, h, 12.0f, 0xFFAABCD4, false);
        }
    }
}

static void paintCta(gp::Graphics& g, const std::wstring& label, bool enabled, bool hover, bool press) {
    const float x = kBtnX, y = kBtnY, w = kBtnW, h = kBtnH, r = kBtnR;
    float yoff = (enabled && press) ? 1.0f : 0.0f;
    if (enabled) {
        int c1 = press ? 0xFF2BC08C : (hover ? 0xFF4BE5B0 : 0xFF34D399);
        int c2 = press ? 0xFF55D6E8 : (hover ? 0xFF8AEEFF : 0xFF67E8F9);
        int c3 = press ? 0xFF9478E6 : (hover ? 0xFFB9A6FF : 0xFFA78BFA);
        fillRoundTriGradient(g, x, y + yoff, w, h, r, c1, c2, c3, x, y + yoff, x + w, y + yoff, 0.5f);
        strokeRound(g, x + 0.5f, y + yoff + 0.5f, w - 1.0f, h - 1.0f, r - 0.5f, 1.0f,
                    hover ? 0x55FFFFFF : 0x30FFFFFF);
    } else {
        fillRound(g, x, y, w, h, r, 0xFF121C2D);
        strokeRound(g, x, y, w, h, r, 1.0f, 0xFF26344C);
    }

    int ink = enabled ? 0xFF071729 : 0xFF8B9FB9;
    float tsize = 15.0f;
    float tw = measureTextWidth(g, label, tsize, true);
    float arrowW = enabled ? 15.0f : 0.0f;
    float arrowGap = enabled ? 12.0f : 0.0f;
    float total = tw + arrowGap + arrowW;
    float startX = x + (w - total) * 0.5f - 1.3f;
    float cy = y + h * 0.5f + yoff;
    drawText(g, label, startX, y + yoff + 1.2f, tw + 8.0f, h, tsize, ink, true);
    if (enabled) {
        drawArrowRight(g, startX + tw + arrowGap + arrowW * 0.5f, cy, arrowW, 2.0f, ink);
    }
}

static void paintTooltip(gp::Graphics& g) {
    if (g_paintTooltip.empty()) return;
    float tw = measureTextWidth(g, g_paintTooltip, 12.0f, false);
    float boxW = tw + 20.0f, boxH = 24.0f;
    float x = g_mouseX + 12.0f;
    float y = g_mouseY + 16.0f;
    if (x + boxW > kWinW - 8.0f) x = kWinW - 8.0f - boxW;
    if (x < 8.0f) x = 8.0f;
    if (y + boxH > kWinH - 8.0f) y = g_mouseY - boxH - 10.0f;
    if (y < 8.0f) y = 8.0f;
    fillRound(g, x, y, boxW, boxH, 6.0f, 0xF00B1220);
    strokeRound(g, x, y, boxW, boxH, 6.0f, 1.0f, 0xFF354961);
    drawText(g, g_paintTooltip, x + 10.0f, y, boxW - 20.0f, boxH, 12.0f, 0xFFF2F7FF, false);
}

static void paintMainView(gp::Graphics& g) {
    g_paintTooltip.clear();
    paintScene(g, 178.0f, 104.0f, 162.0f);
    paintHeroBrand(g);
    paintSectionHeader(g);
    paintClientList(g);
    paintStatusStrip(g);

    int sel = selectedIndex();
    bool canInject = !g_clients.empty() && sel >= 0;
    std::wstring label = L"注入所选客户端";
    if (g_clients.empty()) label = L"等待检测到客户端";
    else if (sel < 0) label = L"请先选择客户端";
    else if (g_statusKind == 2) label = L"重试注入";
    else if (g_clients[sel].status == L"已注入") label = L"重新注入所选客户端";
    bool hover = canInject && g_hoverAction == HIT_INJECT;
    bool press = hover && g_pressedAction == HIT_INJECT;
    paintCta(g, label, canInject, hover, press);
    paintTooltip(g);
}

// ----- Focused overlay states: injecting / success / error -----

static void paintProgressBar(gp::Graphics& g, float x, float y, float w, float h, int pct) {
    fillRound(g, x, y, w, h, h * 0.5f, 0xFF23334B);
    if (pct <= 0) return;
    float fillW = pct >= 100 ? w : w * (float)pct / 100.0f;
    if (fillW <= 0.5f) return;
    fillRoundTriGradient(g, x, y, fillW, h, h * 0.5f,
                         0xFF34D399, 0xFF67E8F9, 0xFFA78BFA, x, y, x + w, y, 0.5f);

    // A soft travelling sheen makes ongoing progress feel active while keeping
    // its fill width tied exactly to the displayed percentage.
    if (pct < 100 && fillW > 24.0f) {
        const float sheenW = 44.0f;
        float travel = fmodf((float)g_phase * 1.35f, w + sheenW) - sheenW;
        gp::GraphicsPath clip;
        addRound(clip, x, y, fillW, h, h * 0.5f);
        gp::GraphicsState state = g.Save();
        g.SetClip(&clip, gp::CombineModeIntersect);
        gp::LinearGradientBrush sheen(gp::PointF(x + travel, y), gp::PointF(x + travel + sheenW, y),
                                      col(0x00FFFFFF), col(0x42FFFFFF));
        sheen.SetWrapMode(gp::WrapModeTileFlipX);
        g.FillRectangle(&sheen, x + travel, y, sheenW, h);
        g.Restore(state);
    }
}

static void drawOverlayBackdrop(gp::Graphics& g) {
    paintScene(g, 372.0f, 230.0f, 344.0f);
}

static void drawOverlayWordmark(gp::Graphics& g) {
    const float cx = kWinW * 0.5f;
    drawSpacedText(g, L"AAC", cx, 218.3f, 30.0f, 25.0f, 0xFFF8FBFF, true, 1.2f, true);
    const std::wstring sub = L"Aether Assist Client  \u00b7  Minecraft 1.8.9";
    drawSpacedText(g, sub, kWinW * 0.5f, 256.5f, 16.0f, 13.0f, 0xFFD8E6F8, false, 0.33f);
}

static void paintBusyOverlay(gp::Graphics& g) {
    const float cx = kWinW * 0.5f;
    float pulse = 0.5f + 0.5f * sinf((float)g_phase * 0.13f);

    // Logo mark centered in the sky (86 px medallion scale, center y=157).
    const float markSize = 86.0f;
    drawAacLogoMark(g, cx - markSize * 0.5f, 114.0f, markSize, true, 0.4f + pulse * 0.3f);
    drawOverlayWordmark(g);

    // Headline + target (identity appears once).
    drawText(g, L"正在注入…", 40.0f, 353.0f, kWinW - 80.0f, 30.0f, 22.0f, 0xFFF2F7FF, true, 1);
    if (!g_activeTargetName.empty()) {
        std::wstring target = g_activeTargetName + L"  \u00b7  PID " + std::to_wstring((unsigned long)g_activeTargetPid);
        drawText(g, target, 50.0f, 392.0f, kWinW - 100.0f, 20.0f, 14.0f, 0xFFC4D5EA, false, 1);
    }

    // One progress meaning: fill width follows the printed percentage.
    const float barX = 70.0f, barW = 380.0f;
    float progress = clampf(g_visualProgress, 0.0f, 1.0f);
    int pct = (int)(progress * 100.0f + 0.5f);
    if (pct < 0) pct = 0;
    if (pct > 100) pct = 100;

    // Stage on the left, fixed-width percentage on the right (12 px gap, 56 px reserve).
    drawText(g, stageLabel(g_injectStage), barX - 3.5f, 440.0f, barW - 56.0f - 12.0f, 18.0f,
             13.0f, 0xFFC5D6EB, false);
    drawText(g, std::to_wstring(pct) + L"%", barX + barW - 56.0f + 4.0f, 439.0f, 56.0f, 20.0f,
             16.0f, 0xFF67E8F9, true, 2);
    paintProgressBar(g, barX, 467.0f, barW, 6.0f, pct);

    drawText(g, L"请勿关闭游戏或本窗口  \u00b7  AAC Injector", 40.0f, 511.0f, kWinW - 80.0f, 16.0f,
             12.0f, 0xFFAABCD4, false, 1);
}

static void paintSuccessOverlay(gp::Graphics& g) {
    const float cx = kWinW * 0.5f;
    float pulse = 0.5f + 0.5f * sinf((float)g_phase * 0.16f);

    // 86 px medallion at center y=157 with a single rim and <= 8% halo.
    int haloA = 0x0C + (int)(pulse * 0x08);
    drawEllipseAura(g, cx, 157.0f, 64.0f, 64.0f, withAlpha(0x34D399, haloA), 0x0034D399);
    drawCircle(g, cx, 157.0f, 43.0f, 0xFF0B1927);
    drawCircle(g, cx, 157.0f, 34.0f, 0xFF11333A);
    drawRing(g, cx, 157.0f, 42.2f, 2.0f, 0xFF6AF2CE);
    drawCheckIcon(g, cx, 157.0f, 34.0f, 4.6f, 0xFF6AF2CE);

    drawOverlayWordmark(g);

    drawText(g, L"注入成功", 40.0f, 353.0f, kWinW - 80.0f, 30.0f, 22.0f, 0xFFF2F7FF, true, 1);
    if (!g_activeTargetName.empty()) {
        std::wstring tag = g_activeTargetName + L"  \u00b7  PID " + std::to_wstring((unsigned long)g_activeTargetPid);
        drawText(g, tag, 50.0f, 392.0f, kWinW - 100.0f, 20.0f, 14.0f, 0xFFC4D5EA, false, 1);
    }
    drawText(g, L"已切回游戏窗口 \u00b7 按 ~ 键打开功能菜单", 30.0f, 427.0f, kWinW - 60.0f, 18.0f,
             13.0f, 0xFF74EBD0, false, 1);
    drawText(g, L"点击任意位置或按 Esc 返回客户端列表", 30.0f, 468.0f, kWinW - 60.0f, 16.0f,
             12.0f, 0xFFAABCD4, false, 1);

    bool hover = (g_hoverAction == HIT_DISMISS);
    bool press = (g_pressedAction == HIT_DISMISS && hover);
    paintCta(g, L"完成", true, hover, press);
}

static void paintErrorOverlay(gp::Graphics& g) {
    const float cx = kWinW * 0.5f;
    float pulse = 0.5f + 0.5f * sinf((float)g_phase * 0.14f);

    // Same medallion template as success, with red exclamation and <= 8% halo.
    int haloA = 0x0C + (int)(pulse * 0x08);
    drawEllipseAura(g, cx, 157.0f, 64.0f, 64.0f, withAlpha(0xFB7185, haloA), 0x00FB7185);
    drawCircle(g, cx, 157.0f, 43.0f, 0xFF1B1118);
    drawCircle(g, cx, 157.0f, 34.0f, 0xFF2B1723);
    drawRing(g, cx, 157.0f, 42.2f, 2.0f, 0xFFFB7185);
    {
        gp::Pen ex(col(0xFFFF9BAC), 4.4f);
        ex.SetStartCap(gp::LineCapRound);
        ex.SetEndCap(gp::LineCapRound);
        g.DrawLine(&ex, cx, 157.0f - 15.5f, cx, 157.0f + 3.5f);
        drawCircle(g, cx, 157.0f + 15.0f, 2.9f, 0xFFFF9BAC);
    }

    drawOverlayWordmark(g);

    drawText(g, L"注入失败", 40.0f, 353.0f, kWinW - 80.0f, 30.0f, 22.0f, 0xFFF2F7FF, true, 1);
    if (!g_activeTargetName.empty()) {
        std::wstring tag = g_activeTargetName + L"  \u00b7  PID " + std::to_wstring((unsigned long)g_activeTargetPid);
        drawText(g, tag, 50.0f, 392.0f, kWinW - 100.0f, 20.0f, 14.0f, 0xFFC4D5EA, false, 1);
    }
    std::wstring msg = g_statusText.empty() ? L"注入失败，请重试" : g_statusText;
    std::vector<std::wstring> lines = wrapTextLines(g, msg, 420.0f, 13.0f, false, 2);
    float startY = 422.0f + (2.0f - (float)lines.size()) * 9.0f;
    for (size_t i = 0; i < lines.size(); i++) {
        drawText(g, lines[i], 50.0f, startY + (float)i * 18.0f, 420.0f, 18.0f,
                 13.0f, 0xFFFFD6DC, false, 1);
    }
    drawText(g, L"按 Esc / Enter 或点击下方按钮返回列表", 30.0f, 468.0f, kWinW - 60.0f, 16.0f,
             12.0f, 0xFFAABCD4, false, 1);

    bool hover = (g_hoverAction == HIT_DISMISS);
    bool press = (g_pressedAction == HIT_DISMISS && hover);
    paintCta(g, L"返回列表", true, hover, press);
}

static void paintOverlay(gp::Graphics& g) {
    drawOverlayBackdrop(g);
    if (g_busy) paintBusyOverlay(g);
    else if (g_successOverlayTicks > 0) paintSuccessOverlay(g);
    else if (g_errorOverlay) paintErrorOverlay(g);
}

static void paintWindow(HWND hwnd, HDC hdc) {
    RECT rc;
    GetClientRect(hwnd, &rc);
    int W = rc.right - rc.left;
    int H = rc.bottom - rc.top;
    if (W <= 0 || H <= 0) return;
    HDC mem = CreateCompatibleDC(hdc);
    HBITMAP bmp = CreateCompatibleBitmap(hdc, W, H);
    HGDIOBJ old = SelectObject(mem, bmp);
    {
        gp::Graphics g(mem);
        g.SetSmoothingMode(gp::SmoothingModeAntiAlias);
        g.SetTextRenderingHint(gp::TextRenderingHintAntiAliasGridFit);
        g.SetPixelOffsetMode(gp::PixelOffsetModeHalf);

        gp::SolidBrush bg(col(0xFF090E1B));
        g.FillRectangle(&bg, 0, 0, W, H);
        g.ScaleTransform(g_scale, g_scale);

        // Clip to the rounded card silhouette so scene art never bleeds to square corners.
        gp::GraphicsPath cardClip;
        addRound(cardClip, 0.0f, 0.0f, kWinW, kWinH, kWinR);
        gp::GraphicsState clipState = g.Save();
        g.SetClip(&cardClip, gp::CombineModeIntersect);

        paintBase(g);
        if (overlayActive()) {
            paintOverlay(g);
        } else {
            paintMainView(g);
        }
        paintTopBar(g);

        // Muted outer rim (keeps the full-width gradient reserved for the CTA).
        strokeRoundTriGradient(g, 0.5f, 0.5f, kWinW - 1.0f, kWinH - 1.0f, kWinR - 0.5f, 1.0f,
                               0xB33C858B, 0xFF2B3E58, 0xB36B5A9E);
        strokeRound(g, 1.5f, 1.5f, kWinW - 3.0f, kWinH - 3.0f, kWinR - 1.0f, 1.0f, 0x0DFFFFFF);
        g.Restore(clipState);
    }
    BitBlt(hdc, 0, 0, W, H, mem, 0, 0, SRCCOPY);
    SelectObject(mem, old);
    DeleteObject(bmp);
    DeleteDC(mem);
}

// ----- Input handling -----

static void onMouseMove(HWND hwnd, LPARAM lparam) {
    float lx = (float)(short)LOWORD(lparam) / g_scale;
    float ly = (float)(short)HIWORD(lparam) / g_scale;
    g_mouseX = lx;
    g_mouseY = ly;
    int action = actionAt(lx, ly);
    int row = rowAt(lx, ly);
    if (action != g_hoverAction || row != g_hoverRow) {
        g_hoverAction = action;
        g_hoverRow = row;
        InvalidateRect(hwnd, nullptr, FALSE);
    } else if (row >= 0 || action == HIT_STRIP_DETAIL) {
        InvalidateRect(hwnd, nullptr, FALSE);
    }
    TRACKMOUSEEVENT tme;
    tme.cbSize = sizeof(tme);
    tme.dwFlags = TME_LEAVE;
    tme.hwndTrack = hwnd;
    tme.dwHoverTime = 0;
    TrackMouseEvent(&tme);
}

static void onMouseDown(HWND hwnd, LPARAM lparam) {
    float lx = (float)(short)LOWORD(lparam) / g_scale;
    float ly = (float)(short)HIWORD(lparam) / g_scale;
    g_mouseX = lx;
    g_mouseY = ly;
    int action = actionAt(lx, ly);

    if (action == HIT_DISMISS) {
        if (inRect(lx, ly, kBtnX, kBtnY, kBtnW, kBtnH)) {
            g_pressedAction = HIT_DISMISS;
            SetCapture(hwnd);
            InvalidateRect(hwnd, nullptr, FALSE);
        } else {
            dismissOverlay(hwnd);
        }
        return;
    }

    if (action != HIT_HEADER) g_keyboardNav = false;

    if (action == HIT_CLOSE || action == HIT_MIN || action == HIT_REFRESH || action == HIT_INJECT ||
        action == HIT_STRIP_DETAIL) {
        if (action == HIT_INJECT && (overlayActive() || selectedIndex() < 0)) return;
        g_pressedAction = action;
        SetCapture(hwnd);
        InvalidateRect(hwnd, nullptr, FALSE);
    } else if (action == HIT_ROW) {
        int row = rowAt(lx, ly);
        if (row >= 0 && row < (int)g_clients.size()) {
            g_selectedPid = (int)g_clients[row].pid;
            if (!g_busy) {
                g_statusKind = 0;
                g_statusText = infoStatusText();
                g_attemptFailed = false;
                g_attemptFailedPid = 0;
                g_attemptFailedName.clear();
                g_attemptShortCause.clear();
            }
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    } else if (action == HIT_HEADER) {
        ReleaseCapture();
        SendMessageW(hwnd, WM_NCLBUTTONDOWN, HTCAPTION, 0);
    }
}

static void onMouseUp(HWND hwnd, LPARAM lparam) {
    if (g_pressedAction == 0) return;
    int pressed = g_pressedAction;
    g_pressedAction = 0;
    ReleaseCapture();
    float lx = (float)(short)LOWORD(lparam) / g_scale;
    float ly = (float)(short)HIWORD(lparam) / g_scale;
    g_mouseX = lx;
    g_mouseY = ly;
    int action = actionAt(lx, ly);
    InvalidateRect(hwnd, nullptr, FALSE);
    if (action != pressed) return;

    if (action == HIT_CLOSE) {
        PostMessageW(hwnd, WM_CLOSE, 0, 0);
    } else if (action == HIT_MIN) {
        ShowWindow(hwnd, SW_MINIMIZE);
    } else if (action == HIT_REFRESH) {
        if (!overlayActive()) {
            scanClients(true);
            g_statusKind = 0;
            g_statusText = infoStatusText();
            g_attemptFailed = false;
            g_attemptFailedPid = 0;
            g_attemptFailedName.clear();
            g_attemptShortCause.clear();
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    } else if (action == HIT_INJECT) {
        startInject(hwnd);
    } else if (action == HIT_STRIP_DETAIL) {
        if (!overlayActive() && g_statusKind == 2) {
            if (g_attemptFailedPid != 0) {
                g_activeTargetPid = g_attemptFailedPid;
                g_activeTargetName = g_attemptFailedName;
            }
            g_errorOverlay = true;
            g_hoverAction = HIT_NONE;
            g_hoverRow = -1;
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    } else if (action == HIT_DISMISS) {
        dismissOverlay(hwnd);
    }
}

static LRESULT CALLBACK wndProc(HWND hwnd, UINT msg, WPARAM wparam, LPARAM lparam) {
    switch (msg) {
        case WM_CREATE: {
            g_statusText = infoStatusText();
            SetTimer(hwnd, kTimer, kIdleTimerIntervalMs, nullptr);
            scanClients(true);
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        case WM_ERASEBKGND:
            return 1;
        case WM_PAINT: {
            PAINTSTRUCT ps;
            HDC hdc = BeginPaint(hwnd, &ps);
            paintWindow(hwnd, hdc);
            EndPaint(hwnd, &ps);
            return 0;
        }
        case WM_MOUSEMOVE:
            onMouseMove(hwnd, lparam);
            return 0;
        case WM_MOUSELEAVE:
            if (g_hoverRow != -1 || g_hoverAction != 0 || g_mouseX >= 0.0f) {
                g_hoverRow = -1;
                g_hoverAction = 0;
                g_mouseX = -1.0f;
                g_mouseY = -1.0f;
                g_paintTooltip.clear();
                InvalidateRect(hwnd, nullptr, FALSE);
            }
            return 0;
        case WM_LBUTTONDOWN:
            onMouseDown(hwnd, lparam);
            return 0;
        case WM_LBUTTONUP:
            onMouseUp(hwnd, lparam);
            return 0;
        case WM_CAPTURECHANGED:
            if (g_pressedAction != 0) {
                g_pressedAction = 0;
                InvalidateRect(hwnd, nullptr, FALSE);
            }
            return 0;
        case WM_LBUTTONDBLCLK: {
            if (overlayActive()) return 0;
            float lx = (float)(short)LOWORD(lparam) / g_scale;
            float ly = (float)(short)HIWORD(lparam) / g_scale;
            int row = rowAt(lx, ly);
            if (row >= 0 && row < (int)g_clients.size()) {
                g_selectedPid = (int)g_clients[row].pid;
                g_keyboardNav = false;
                startInject(hwnd);
            }
            return 0;
        }
        case WM_MOUSEWHEEL: {
            if (overlayActive()) return 0;
            int delta = (short)HIWORD(wparam);
            int maxScroll = (int)g_clients.size() > kMaxVisibleRows ? (int)g_clients.size() - kMaxVisibleRows : 0;
            int before = g_listScroll;
            g_listScroll -= delta / 120;
            if (g_listScroll < 0) g_listScroll = 0;
            if (g_listScroll > maxScroll) g_listScroll = maxScroll;
            if (before != g_listScroll) InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        case WM_KEYDOWN:
            if (wparam == VK_ESCAPE) {
                if (!g_busy && (g_successOverlayTicks > 0 || g_errorOverlay)) {
                    dismissOverlay(hwnd);
                }
            } else if (wparam == VK_F5) {
                if (!overlayActive()) {
                    scanClients(true);
                    g_statusKind = 0;
                    g_statusText = infoStatusText();
                    g_attemptFailed = false;
                    g_attemptFailedPid = 0;
                    g_attemptFailedName.clear();
                    g_attemptShortCause.clear();
                    InvalidateRect(hwnd, nullptr, FALSE);
                }
            } else if (wparam == VK_RETURN) {
                if (g_successOverlayTicks > 0 || g_errorOverlay) {
                    dismissOverlay(hwnd);
                } else if (!overlayActive()) {
                    startInject(hwnd);
                }
            } else if (wparam == VK_UP || wparam == VK_DOWN) {
                if (!overlayActive() && !g_clients.empty()) {
                    int idx = selectedIndex();
                    if (idx < 0) idx = 0;
                    else if (wparam == VK_UP && idx > 0) idx--;
                    else if (wparam == VK_DOWN && idx + 1 < (int)g_clients.size()) idx++;
                    g_selectedPid = (int)g_clients[idx].pid;
                    ensureSelectedVisible();
                    g_keyboardNav = true;
                    g_statusKind = 0;
                    g_statusText = infoStatusText();
                    g_attemptFailed = false;
                    g_attemptFailedPid = 0;
                    g_attemptFailedName.clear();
                    g_attemptShortCause.clear();
                    InvalidateRect(hwnd, nullptr, FALSE);
                }
            }
            return 0;
        case WM_SETFOCUS:
            g_keyboardNav = true;
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        case WM_KILLFOCUS:
            g_pressedAction = 0;
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        case WM_SETCURSOR: {
            POINT p;
            GetCursorPos(&p);
            ScreenToClient(hwnd, &p);
            float lx = p.x / g_scale;
            float ly = p.y / g_scale;
            int action = actionAt(lx, ly);
            bool hand = false;
            if (action == HIT_MIN || action == HIT_CLOSE) {
                hand = true;
            } else if (!g_busy) {
                if (g_successOverlayTicks > 0 || g_errorOverlay) {
                    hand = (action == HIT_DISMISS);
                } else {
                    hand = (action == HIT_REFRESH ||
                            (action == HIT_INJECT && !g_clients.empty() && selectedIndex() >= 0) ||
                            action == HIT_ROW || action == HIT_STRIP_DETAIL);
                }
            }
            if (hand) {
                SetCursor(LoadCursorW(nullptr, IDC_HAND));
                return TRUE;
            }
            break;
        }
        case WM_TIMER:
            if (wparam == kTimer) {
                g_timerTicks++;
                g_phase++;
                if (g_phase > 1000000) g_phase = 0;
                if (g_busy) {
                    float target = stageTargetProgress(g_injectStage);
                    if (g_visualProgress < target) {
                        g_visualProgress += (target - g_visualProgress) * 0.14f + 0.002f;
                        if (g_visualProgress > target) g_visualProgress = target;
                    } else if (g_visualProgress < 0.96f) {
                        g_visualProgress += 0.0008f;
                    }
                    InvalidateRect(hwnd, nullptr, FALSE);
                } else if (g_successOverlayTicks > 0) {
                    g_successOverlayTicks--;
                    if (g_successOverlayTicks <= 0) {
                        g_successOverlayTicks = 0;
                        SetTimer(hwnd, kTimer, kIdleTimerIntervalMs, nullptr);
                        InvalidateRect(hwnd, nullptr, FALSE);
                    } else {
                        InvalidateRect(hwnd, nullptr, FALSE);
                    }
                } else if (g_errorOverlay) {
                    InvalidateRect(hwnd, nullptr, FALSE);
                } else {
                    scanClients(false);
                }
            }
            return 0;
        case WM_APP_INJECT_DONE: {
            InjectOutcome* outcome = (InjectOutcome*)lparam;
            g_busy = false;
            DWORD targetPid = g_activeTargetPid != 0 ? g_activeTargetPid : (DWORD)g_selectedPid;
            if (outcome != nullptr) {
                if (outcome->ok) {
                    g_statusKind = 1;
                    g_statusText = L"注入成功 \u00b7 回到游戏按 ~ 打开功能菜单";
                    g_attemptFailed = false;
                    g_attemptFailedPid = 0;
                    g_attemptFailedName.clear();
                    g_attemptShortCause.clear();
                    g_visualProgress = 1.0f;
                    g_successOverlayTicks = kSuccessOverlayDuration;
                    g_errorOverlay = false;
                } else {
                    g_statusKind = 2;
                    g_statusText = formatUiError(outcome->text);
                    g_attemptFailed = true;
                    g_attemptFailedPid = targetPid;
                    g_attemptFailedName = g_activeTargetName;
                    if (g_attemptFailedName.empty()) {
                        for (const ClientInfo& c : g_clients) {
                            if (c.pid == targetPid) { g_attemptFailedName = c.name; break; }
                        }
                    }
                    g_attemptShortCause = formatShortCause(outcome->text);
                    g_successOverlayTicks = 0;
                    g_errorOverlay = true;
                }
                SetTimer(hwnd, kTimer, g_statusKind == 1 ? kTimerIntervalMs : kErrorTimerIntervalMs, nullptr);
                delete outcome;
            }
            scanClients(true);
            InvalidateRect(hwnd, nullptr, FALSE);
            if (g_statusKind == 1) focusGameWindow(targetPid);
            return 0;
        }
        case WM_DESTROY:
            KillTimer(hwnd, kTimer);
            PostQuitMessage(0);
            return 0;
    }
    return DefWindowProcW(hwnd, msg, wparam, lparam);
}

bool writeListFile(const std::wstring& path) {
    std::vector<ClientInfo> clients = scanClientsData();
    std::string out = "name\tpid\tstatus\tdetail\n";
    for (const ClientInfo& c : clients) {
        out += toUtf8(c.name) + "\t" + std::to_string(c.pid) + "\t" + toUtf8(c.status) + "\t" + toUtf8(c.detail) + "\n";
    }
    FILE* f = _wfopen(path.c_str(), L"wb");
    if (f == nullptr) return false;
    fwrite(out.data(), 1, out.size(), f);
    fclose(f);
    return true;
}

}  // namespace

int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, LPWSTR, int show) {
    int argc = 0;
    LPWSTR* argv = CommandLineToArgvW(GetCommandLineW(), &argc);
    DWORD cliPid = 0;
    std::wstring cliResult;
    for (int i = 1; i + 1 < argc; i++) {
        if (std::wstring(argv[i]) == L"--list-out") {
            bool ok = writeListFile(argv[i + 1]);
            LocalFree(argv);
            return ok ? 0 : 1;
        }
        if (std::wstring(argv[i]) == L"--inject") cliPid = (DWORD)_wtoi(argv[i + 1]);
        if (std::wstring(argv[i]) == L"--result-out") cliResult = argv[i + 1];
    }
    if (cliPid != 0) {
        std::wstring jar = resolveJar();
        InjectOutcome outcome = injectInto(cliPid, exeDir() + L"\\aac_inject.dll", jar);
        if (!cliResult.empty()) {
            std::string text = std::string(outcome.ok ? "OK\n" : "FAIL\n") + toUtf8(outcome.text) + "\n";
            FILE* f = _wfopen(cliResult.c_str(), L"wb");
            if (f != nullptr) { fwrite(text.data(), 1, text.size(), f); fclose(f); }
        }
        LocalFree(argv);
        return outcome.ok ? 0 : 1;
    }
    if (argv != nullptr) LocalFree(argv);

    SetProcessDPIAware();
    HDC screenDc = GetDC(nullptr);
    int dpi = GetDeviceCaps(screenDc, LOGPIXELSX);
    ReleaseDC(nullptr, screenDc);
    if (dpi <= 0) dpi = 96;
    g_scale = clampf(dpi / 96.0f, 1.0f, 2.5f);

    // Keep the compact window inside the available work area (e.g. 150% DPI on small displays).
    RECT work;
    work.left = 0; work.top = 0; work.right = GetSystemMetrics(SM_CXSCREEN); work.bottom = GetSystemMetrics(SM_CYSCREEN);
    SystemParametersInfoW(SPI_GETWORKAREA, 0, &work, 0);
    float workW = (float)(work.right - work.left);
    float workH = (float)(work.bottom - work.top);
    float fitScale = std::min((workW - 32.0f) / kWinW, (workH - 32.0f) / kWinH);
    if (fitScale > 0.5f && fitScale < g_scale) g_scale = fitScale;

    Gdiplus::GdiplusStartupInput gdiInput;
    if (Gdiplus::GdiplusStartup(&g_gdiplusToken, &gdiInput, nullptr) != Gdiplus::Ok) {
        return 1;
    }
    g_fontFamily = new Gdiplus::FontFamily(L"Microsoft YaHei UI");
    if (!g_fontFamily->IsAvailable()) {
        delete g_fontFamily;
        g_fontFamily = new Gdiplus::FontFamily(L"Segoe UI");
    }
    if (!g_fontFamily->IsAvailable()) {
        delete g_fontFamily;
        g_fontFamily = Gdiplus::FontFamily::GenericSansSerif()->Clone();
    }
    g_fontFamilyLatin = new Gdiplus::FontFamily(L"Segoe UI");
    if (!g_fontFamilyLatin->IsAvailable()) {
        delete g_fontFamilyLatin;
        g_fontFamilyLatin = nullptr;
    }
    g_fontFamilyLatinSemi = new Gdiplus::FontFamily(L"Segoe UI Semibold");
    if (!g_fontFamilyLatinSemi->IsAvailable()) {
        delete g_fontFamilyLatinSemi;
        g_fontFamilyLatinSemi = nullptr;
    }

    WNDCLASSEXW wc;
    memset(&wc, 0, sizeof(wc));
    wc.cbSize = sizeof(wc);
    wc.lpfnWndProc = wndProc;
    wc.hInstance = instance;
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.hbrBackground = nullptr;
    wc.lpszClassName = L"AacInjectorWindow";
    wc.style = CS_HREDRAW | CS_VREDRAW | CS_DBLCLKS;
    RegisterClassExW(&wc);

    int W = (int)(kWinW * g_scale + 0.5f);
    int H = (int)(kWinH * g_scale + 0.5f);
    int sx = work.left + (int)((workW - W) * 0.5f);
    int sy = work.top + (int)((workH - H) * 0.5f);
    if (sx < work.left) sx = work.left;
    if (sy < work.top) sy = work.top;
    HWND hwnd = CreateWindowExW(0, wc.lpszClassName, kAppTitle, WS_POPUP | WS_MINIMIZEBOX | WS_SYSMENU,
            sx, sy, W, H, nullptr, nullptr, instance, nullptr);
    if (hwnd == nullptr) {
        delete g_fontFamily;
        delete g_fontFamilyLatin;
        delete g_fontFamilyLatinSemi;
        Gdiplus::GdiplusShutdown(g_gdiplusToken);
        return 1;
    }
    int rgnDiam = (int)(kWinR * 2.0f * g_scale + 0.5f);
    HRGN rgn = CreateRoundRectRgn(0, 0, W + 1, H + 1, rgnDiam, rgnDiam);
    SetWindowRgn(hwnd, rgn, TRUE);
    ShowWindow(hwnd, show);
    UpdateWindow(hwnd);

    MSG msg;
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }
    delete g_fontFamily;
    g_fontFamily = nullptr;
    delete g_fontFamilyLatin;
    g_fontFamilyLatin = nullptr;
    delete g_fontFamilyLatinSemi;
    g_fontFamilyLatinSemi = nullptr;
    Gdiplus::GdiplusShutdown(g_gdiplusToken);
    return 0;
}
