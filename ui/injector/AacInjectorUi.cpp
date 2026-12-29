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

const wchar_t* kAppTitle = L"AAC \u6ce8\u5165\u5668 - Minecraft 1.8.9";
const UINT WM_APP_INJECT_DONE = WM_APP + 1;
const UINT_PTR kTimer = 1;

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
int g_phase = 0;
int g_timerTicks = 0;
int g_statusKind = 0; // 0 info, 1 success, 2 error
std::wstring g_statusText;
float g_scale = 1.0f;
ULONG_PTR g_gdiplusToken = 0;
Gdiplus::FontFamily* g_fontFamily = nullptr;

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

std::wstring signatureOf(const std::vector<ClientInfo>& clients) {
    std::wstring sig;
    for (const ClientInfo& c : clients) {
        sig += std::to_wstring(c.pid) + L"|" + c.name + L"|" + c.status + L"|" + c.detail + L"\n";
    }
    return sig;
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

std::wstring logTail(const std::wstring& text, size_t maxChars) {
    if (text.size() <= maxChars) return text;
    return L"..." + text.substr(text.size() - maxChars);
}

InjectOutcome injectInto(DWORD pid, const std::wstring& dllPath, const std::wstring& jarPath) {
    InjectOutcome outcome;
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
    DWORD moduleBase = 0;
    GetExitCodeThread(thread, &moduleBase);
    CloseHandle(thread);
    VirtualFreeEx(proc, remote, 0, MEM_RELEASE);
    CloseHandle(proc);
    if (wait != WAIT_OBJECT_0 || moduleBase == 0) {
        outcome.text = format(L"加载注入组件失败（等待=%lu，模块=0x%lx，错误码 %lu）。",
                              (unsigned long)wait, (unsigned long)moduleBase, (unsigned long)GetLastError());
        return outcome;
    }
    std::wstring logText;
    bool done = false;
    for (int i = 0; i < 100; i++) {
        Sleep(200);
        logText = readAllText(logPath, true);
        if (logText.find(L"done") != std::wstring::npos) {
            done = true;
            break;
        }
    }
    outcome.ok = done && logText.find(L"ERROR") == std::wstring::npos;
    if (outcome.ok) {
        outcome.text = format(L"注入成功（PID %lu）。请回到游戏，按 Home 键打开功能菜单。", (unsigned long)pid);
    } else if (!done) {
        outcome.text = format(L"注入超时（PID %lu）。请确认已进入世界后重试；若仍失败请右键以管理员身份运行本程序。", (unsigned long)pid);
    } else {
        outcome.text = format(L"注入失败（PID %lu）。请确认游戏仍在运行并已进入世界；若提示拒绝访问，请右键以管理员身份运行本程序。", (unsigned long)pid);
    }
    return outcome;
}

// ----- UI -----

namespace gp = Gdiplus;

static gp::Color col(int argb) {
    return gp::Color((BYTE)((argb >> 24) & 255), (BYTE)((argb >> 16) & 255),
                     (BYTE)((argb >> 8) & 255), (BYTE)(argb & 255));
}

static float clampf(float v, float lo, float hi) {
    return v < lo ? lo : (v > hi ? hi : v);
}

static void addRound(gp::GraphicsPath& path, float x, float y, float w, float h, float r) {
    float d = r * 2.0f;
    if (w <= 0 || h <= 0) return;
    if (r <= 0.01f) {
        path.AddRectangle(gp::RectF(x, y, w, h));
        return;
    }
    if (d > w) d = w;
    if (d > h) d = h;
    r = d / 2.0f;
    path.AddArc(x, y, d, d, 180.0f, 90.0f);
    path.AddArc(x + w - d, y, d, d, 270.0f, 90.0f);
    path.AddArc(x + w - d, y + h - d, d, d, 0.0f, 90.0f);
    path.AddArc(x, y + h - d, d, d, 90.0f, 90.0f);
    path.CloseFigure();
}

static void fillRound(gp::Graphics& g, float x, float y, float w, float h, float r, int argb) {
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::SolidBrush br(col(argb));
    g.FillPath(&br, &path);
}

static void strokeRound(gp::Graphics& g, float x, float y, float w, float h, float r,
                        float width, int argb) {
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::Pen pen(col(argb), width);
    g.DrawPath(&pen, &path);
}

static void fillRoundGradient(gp::Graphics& g, float x, float y, float w, float h, float r,
                              int argb1, int argb2, bool diagonal) {
    gp::GraphicsPath path;
    addRound(path, x, y, w, h, r);
    gp::LinearGradientBrush br(gp::PointF(x, y),
            diagonal ? gp::PointF(x + w, y + h) : gp::PointF(x + w, y), col(argb1), col(argb2));
    g.FillPath(&br, &path);
}

static void drawText(gp::Graphics& g, const std::wstring& text, float x, float y, float w, float h,
                     float size, int argb, bool bold, int align) {
    if (text.empty() || w <= 0) return;
    gp::Font font(g_fontFamily, size, bold ? gp::FontStyleBold : gp::FontStyleRegular, gp::UnitPixel);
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

static void drawCircle(gp::Graphics& g, float cx, float cy, float radius, int argb) {
    gp::SolidBrush br(col(argb));
    g.FillEllipse(&br, cx - radius, cy - radius, radius * 2.0f, radius * 2.0f);
}

// Layout (logical 820x540 window).
static const float kWinW = 820.0f, kWinH = 540.0f;
static const float kHeaderH = 68.0f;
static const float kListX = 24.0f, kListY = 112.0f, kListW = 772.0f, kListH = 294.0f;
static const float kRowX = 36.0f, kRowW = 748.0f, kRowH = 58.0f, kRowStep = 68.0f, kRowsY = 124.0f;
static const float kBtnX = 24.0f, kBtnY = 426.0f, kBtnW = 772.0f, kBtnH = 48.0f;
static const float kRefreshX = 698.0f, kRefreshY = 78.0f, kRefreshW = 98.0f, kRefreshH = 28.0f;
static const float kCloseX = 764.0f, kCloseY = 14.0f, kCloseW = 32.0f, kCloseH = 32.0f;
static const float kMinX = 724.0f, kMinY = 14.0f, kMinW = 32.0f, kMinH = 32.0f;

enum HitAction {
    HIT_NONE = 0,
    HIT_MIN = 1,
    HIT_CLOSE = 2,
    HIT_REFRESH = 3,
    HIT_INJECT = 4,
    HIT_ROW = 5,
    HIT_HEADER = 6
};

static bool inRect(float x, float y, float rx, float ry, float rw, float rh) {
    return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
}

static int rowAt(float lx, float ly) {
    if (g_busy || lx < kRowX || lx > kRowX + kRowW) return -1;
    int visible = (int)g_clients.size() - g_listScroll;
    if (visible > 4) visible = 4;
    for (int i = 0; i < visible; i++) {
        float y = kRowsY + i * kRowStep;
        if (ly >= y && ly <= y + kRowH) return g_listScroll + i;
    }
    return -1;
}

static int actionAt(float lx, float ly) {
    if (inRect(lx, ly, kCloseX, kCloseY, kCloseW, kCloseH)) return HIT_CLOSE;
    if (inRect(lx, ly, kMinX, kMinY, kMinW, kMinH)) return HIT_MIN;
    if (inRect(lx, ly, kRefreshX, kRefreshY, kRefreshW, kRefreshH)) return HIT_REFRESH;
    if (inRect(lx, ly, kBtnX, kBtnY, kBtnW, kBtnH)) return HIT_INJECT;
    if (rowAt(lx, ly) >= 0) return HIT_ROW;
    if (ly < kHeaderH) return HIT_HEADER;
    return HIT_NONE;
}

static int selectedIndex() {
    for (size_t i = 0; i < g_clients.size(); i++) {
        if ((int)g_clients[i].pid == g_selectedPid) return (int)i;
    }
    return -1;
}

static std::wstring infoStatusText() {
    size_t n = g_clients.size();
    if (n == 0) return L"\u672a\u68c0\u6d4b\u5230\u6b63\u5728\u8fd0\u884c\u7684\u6e38\u620f\u5ba2\u6237\u7aef";
    return L"\u68c0\u6d4b\u5230 " + std::to_wstring(n) + L" \u4e2a\u6b63\u5728\u8fd0\u884c\u7684\u6e38\u620f\u5ba2\u6237\u7aef";
}

static std::wstring sanitizeStatus(std::wstring s) {
    for (size_t i = 0; i < s.size(); i++) {
        if (s[i] == L'\r' || s[i] == L'\n' || s[i] == L'\t') s[i] = L' ';
    }
    while (!s.empty() && s.back() == L' ') s.pop_back();
    if (s.empty()) s = L"\u6ce8\u5165\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5";
    return s;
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
    int maxScroll = (int)g_clients.size() > 4 ? (int)g_clients.size() - 4 : 0;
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
        g_statusText = L"\u8bf7\u5148\u5728\u5217\u8868\u4e2d\u9009\u4e2d\u8981\u6ce8\u5165\u7684\u6e38\u620f\u5ba2\u6237\u7aef";
        InvalidateRect(hwnd, nullptr, FALSE);
        return;
    }
    DWORD pid = g_clients[idx].pid;
    std::wstring dir = exeDir();
    std::wstring dll = dir + L"\\aac_inject.dll";
    std::wstring jar = resolveJar();
    g_busy = true;
    g_phase = 0;
    g_statusKind = 0;
    g_statusText = format(L"\u6b63\u5728\u6ce8\u5165 PID %lu \u2026", (unsigned long)pid);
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
        g_statusText = L"\u65e0\u6cd5\u542f\u52a8\u6ce8\u5165\u7ebf\u7a0b";
    } else {
        CloseHandle(thread);
    }
    InvalidateRect(hwnd, nullptr, FALSE);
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
        gp::SolidBrush bg(col(0xFF09090B));
        g.FillRectangle(&bg, 0, 0, W, H);
        g.ScaleTransform(g_scale, g_scale);
        g.SetClip(gp::RectF(0, 0, kWinW, kWinH));

        // Ambient background glow and outer border.
        {
            gp::GraphicsPath glow;
            addRound(glow, -40, -90, 520, 300, 150);
            gp::LinearGradientBrush gl(gp::PointF(0, -90), gp::PointF(0, 210),
                    col(0x228B5CF6), col(0x0009090B));
            g.FillPath(&gl, &glow);
        }
        strokeRound(g, 0.5f, 0.5f, kWinW - 1.0f, kWinH - 1.0f, 14.0f, 1.0f, 0xFF27272A);

        // Header brand.
        fillRoundGradient(g, 24, 16, 40, 40, 10, 0xFF8B5CF6, 0xFF6366F1, true);
        drawText(g, L"A", 24, 16, 40, 40, 22, 0xFFFFFFFF, true, 1);
        drawText(g, L"AAC INJECTOR", 76, 13, 420, 26, 16, 0xFFFAFAFA, true);
        drawText(g, L"Aether Assist Client  \u00b7  Minecraft 1.8.9", 77, 36, 420, 18, 9.5f, 0xFFA1A1AA, false);

        // Window controls.
        if (g_hoverAction == HIT_MIN) fillRound(g, kMinX, kMinY, kMinW, kMinH, 8, 0xFF18181B);
        if (g_hoverAction == HIT_CLOSE) fillRound(g, kCloseX, kCloseY, kCloseW, kCloseH, 8, 0xFF7F1D1D);
        {
            gp::Pen pen(col(g_hoverAction == HIT_CLOSE ? 0xFFFAFAFA : 0xFFA1A1AA), 1.6f);
            pen.SetStartCap(gp::LineCapRound);
            pen.SetEndCap(gp::LineCapRound);
            g.DrawLine(&pen, kMinX + 10, kMinY + 16, kMinX + 22, kMinY + 16);
            g.DrawLine(&pen, kCloseX + 10, kCloseY + 10, kCloseX + 22, kCloseY + 22);
            g.DrawLine(&pen, kCloseX + 22, kCloseY + 10, kCloseX + 10, kCloseY + 22);
        }

        // Status row.
        int dotColor = g_statusKind == 1 ? 0xFF22C55E : (g_statusKind == 2 ? 0xFFEF4444 : 0xFF8B5CF6);
        drawCircle(g, 29, 92, 4, dotColor);
        int statusColor = g_statusKind == 1 ? 0xFF4ADE80 : (g_statusKind == 2 ? 0xFFF87171 : 0xFFD4D4D8);
        drawText(g, g_statusText.empty() ? infoStatusText() : g_statusText, 40, 78, 645, 28, 10.5f, statusColor, g_statusKind != 0);

        // Refresh button.
        bool refreshHover = g_hoverAction == HIT_REFRESH;
        fillRound(g, kRefreshX, kRefreshY, kRefreshW, kRefreshH, 8, refreshHover ? 0xFF1F2028 : 0xFF18181B);
        strokeRound(g, kRefreshX, kRefreshY, kRefreshW, kRefreshH, 8, 1, refreshHover ? 0xFF3F3F46 : 0xFF27272A);
        drawText(g, L"\u5237\u65b0\u5217\u8868", kRefreshX, kRefreshY, kRefreshW, kRefreshH, 10, 0xFFFAFAFA, false, 1);

        // Client list panel.
        fillRound(g, kListX, kListY, kListW, kListH, 12, 0xFF0D0F13);
        strokeRound(g, kListX, kListY, kListW, kListH, 12, 1, 0xFF1F2129);
        if (g_clients.empty()) {
            fillRound(g, kWinW / 2 - 28, kListY + 58, 56, 56, 16, 0xFF18181B);
            strokeRound(g, kWinW / 2 - 28, kListY + 58, 56, 56, 16, 1, 0xFF27272A);
            drawText(g, L"MC", kWinW / 2 - 28, kListY + 58, 56, 56, 16, 0xFF8B5CF6, true, 1);
            drawText(g, L"\u672a\u68c0\u6d4b\u5230\u6b63\u5728\u8fd0\u884c\u7684\u6e38\u620f\u5ba2\u6237\u7aef",
                     kListX + 20, kListY + 132, kListW - 40, 26, 13, 0xFFFAFAFA, true, 1);
            drawText(g, L"\u8bf7\u5148\u6253\u5f00 Minecraft / Lunar / CheatBreaker \u5e76\u8fdb\u5165\u4e16\u754c",
                     kListX + 20, kListY + 160, kListW - 40, 22, 9.5f, 0xFFA1A1AA, false, 1);
        } else {
            int visible = (int)g_clients.size() - g_listScroll;
            if (visible > 4) visible = 4;
            for (int i = 0; i < visible; i++) {
                int idx = g_listScroll + i;
                const ClientInfo& c = g_clients[idx];
                float y = kRowsY + i * kRowStep;
                bool selected = (int)c.pid == g_selectedPid;
                bool hovered = g_hoverRow == idx && !g_busy;
                if (selected) {
                    strokeRound(g, kRowX - 2, y - 2, kRowW + 4, kRowH + 4, 12, 3.5f, 0x338B5CF6);
                }
                fillRound(g, kRowX, y, kRowW, kRowH, 10, selected ? 0xFF1C192B : (hovered ? 0xFF1A1C22 : 0xFF18181B));
                strokeRound(g, kRowX, y, kRowW, kRowH, 10, selected ? 1.6f : 1.0f,
                            selected ? 0xFF8B5CF6 : (hovered ? 0xFF3F3F46 : 0xFF27272A));

                // Client glyph tile.
                int c1 = 0xFF3B82F6, c2 = 0xFF22C55E;
                wchar_t letter = L'M';
                if (c.name.find(L"CheatBreaker") != std::wstring::npos) {
                    c1 = 0xFFEF4444; c2 = 0xFFF97316; letter = L'C';
                } else if (c.name.find(L"Lunar") != std::wstring::npos) {
                    c1 = 0xFF8B5CF6; c2 = 0xFF6366F1; letter = L'L';
                } else if (c.name.find(L"Forge") != std::wstring::npos) {
                    c1 = 0xFF0EA5E9; c2 = 0xFF6366F1; letter = L'F';
                } else if (c.name.find(L"OptiFine") != std::wstring::npos) {
                    c1 = 0xFF10B981; c2 = 0xFF22C55E; letter = L'O';
                }
                fillRoundGradient(g, kRowX + 14, y + 9, 40, 40, 9, c1, c2, true);
                wchar_t text[2] = {letter, 0};
                drawText(g, text, kRowX + 14, y + 9, 40, 40, 16, 0xFFFFFFFF, true, 1);

                drawText(g, c.name, kRowX + 68, y + 10, kRowW - 240, 21, 12.5f, 0xFFFAFAFA, true);
                wchar_t sub[160];
                swprintf(sub, 160, L"PID %lu  \u00b7  \u8fd0\u884c\u4e2d", (unsigned long)c.pid);
                drawText(g, sub, kRowX + 68, y + 31, kRowW - 240, 17, 9.2f, 0xFFA1A1AA, false);

                bool injected = (c.status == L"\u5df2\u6ce8\u5165");
                float pillW = 72.0f, pillH = 24.0f;
                float px = kRowX + kRowW - pillW - 14;
                float py = y + (kRowH - pillH) / 2.0f;
                fillRound(g, px, py, pillW, pillH, 12, injected ? 0xFF10231A : 0xFF1C1C22);
                strokeRound(g, px, py, pillW, pillH, 12, 1, injected ? 0xFF1F7A4D : 0xFF3F3F46);
                if (injected) drawCircle(g, px + 14, py + pillH / 2.0f, 3.2f, 0xFF4ADE80);
                drawText(g, c.status, px + (injected ? 18 : 0), py, pillW - (injected ? 24 : 0), pillH, 9.6f,
                         injected ? 0xFF4ADE80 : 0xFFA1A1AA, injected, injected ? 0 : 1);
            }
            if ((int)g_clients.size() > 4) {
                drawText(g, L"\u6eda\u8f6e\u67e5\u770b\u66f4\u591a", kListX + kListW - 110, kListY + kListH - 18,
                         100, 14, 8.5f, 0xFF52525B, false, 2);
            }
        }

        // Primary action button.
        bool canInject = selectedIndex() >= 0 && !g_busy;
        bool btnHover = canInject && g_hoverAction == HIT_INJECT;
        if (g_busy) {
            fillRound(g, kBtnX, kBtnY, kBtnW, kBtnH, 10, 0xFF18181B);
            strokeRound(g, kBtnX, kBtnY, kBtnW, kBtnH, 10, 1, 0xFF27272A);
            fillRoundGradient(g, kBtnX + 1, kBtnY + 1, (kBtnW - 2) * ((g_phase % 60) + 1) / 60.0f, kBtnH - 2, 9,
                              0xFF8B5CF6, 0xFF6366F1, true);
            drawText(g, L"\u6b63\u5728\u6ce8\u5165\u2026", kBtnX, kBtnY, kBtnW, kBtnH, 12.5f, 0xFFFFFFFF, true, 1);
        } else if (canInject) {
            if (btnHover) strokeRound(g, kBtnX - 3, kBtnY - 3, kBtnW + 6, kBtnH + 6, 13, 4, 0x338B5CF6);
            fillRoundGradient(g, kBtnX, kBtnY, kBtnW, kBtnH, 10,
                              btnHover ? 0xFF9D75F8 : 0xFF8B5CF6,
                              btnHover ? 0xFF7B7FF6 : 0xFF6366F1, true);
            drawText(g, L"\u6ce8\u5165\u6240\u9009\u5ba2\u6237\u7aef", kBtnX, kBtnY, kBtnW, kBtnH, 12.5f, 0xFFFFFFFF, true, 1);
        } else {
            fillRound(g, kBtnX, kBtnY, kBtnW, kBtnH, 10, 0xFF15161A);
            strokeRound(g, kBtnX, kBtnY, kBtnW, kBtnH, 10, 1, 0xFF27272A);
            drawText(g, L"\u6ce8\u5165\u6240\u9009\u5ba2\u6237\u7aef", kBtnX, kBtnY, kBtnW, kBtnH, 12.5f, 0xFF52525B, true, 1);
        }

        // Footer hint.
        drawText(g, L"\u6309 Home \u952e\u6253\u5f00\u6e38\u620f\u5185\u529f\u80fd\u83dc\u5355  \u00b7  \u652f\u6301 1.8.9 Vanilla / Forge / Lunar / CheatBreaker",
                 24, 486, kWinW - 48, 24, 9.2f, 0xFF71717A, false, 1);
    }
    BitBlt(hdc, 0, 0, W, H, mem, 0, 0, SRCCOPY);
    SelectObject(mem, old);
    DeleteObject(bmp);
    DeleteDC(mem);
}

static void onMouseMove(HWND hwnd, LPARAM lparam) {
    float lx = (float)(short)LOWORD(lparam) / g_scale;
    float ly = (float)(short)HIWORD(lparam) / g_scale;
    int action = actionAt(lx, ly);
    int row = rowAt(lx, ly);
    if (action != g_hoverAction || row != g_hoverRow) {
        g_hoverAction = action;
        g_hoverRow = row;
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
    int action = actionAt(lx, ly);
    if (action == HIT_CLOSE) {
        PostMessageW(hwnd, WM_CLOSE, 0, 0);
    } else if (action == HIT_MIN) {
        ShowWindow(hwnd, SW_MINIMIZE);
    } else if (action == HIT_REFRESH) {
        if (!g_busy) {
            scanClients(true);
            g_statusKind = 0;
            g_statusText = infoStatusText();
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    } else if (action == HIT_INJECT) {
        startInject(hwnd);
    } else if (action == HIT_ROW) {
        int row = rowAt(lx, ly);
        if (row >= 0 && row < (int)g_clients.size()) {
            g_selectedPid = (int)g_clients[row].pid;
            if (!g_busy) {
                g_statusKind = 0;
                g_statusText = infoStatusText();
            }
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    } else if (action == HIT_HEADER) {
        ReleaseCapture();
        SendMessageW(hwnd, WM_NCLBUTTONDOWN, HTCAPTION, 0);
    }
}

static LRESULT CALLBACK wndProc(HWND hwnd, UINT msg, WPARAM wparam, LPARAM lparam) {
    switch (msg) {
        case WM_CREATE: {
            g_statusText = infoStatusText();
            SetTimer(hwnd, kTimer, 50, nullptr);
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
            if (g_hoverRow != -1 || g_hoverAction != 0) {
                g_hoverRow = -1;
                g_hoverAction = 0;
                InvalidateRect(hwnd, nullptr, FALSE);
            }
            return 0;
        case WM_LBUTTONDOWN:
            onMouseDown(hwnd, lparam);
            return 0;
        case WM_LBUTTONDBLCLK: {
            float lx = (float)(short)LOWORD(lparam) / g_scale;
            float ly = (float)(short)HIWORD(lparam) / g_scale;
            int row = rowAt(lx, ly);
            if (row >= 0 && row < (int)g_clients.size()) {
                g_selectedPid = (int)g_clients[row].pid;
                startInject(hwnd);
            }
            return 0;
        }
        case WM_MOUSEWHEEL: {
            int delta = (short)HIWORD(wparam);
            int maxScroll = (int)g_clients.size() > 4 ? (int)g_clients.size() - 4 : 0;
            int before = g_listScroll;
            g_listScroll -= delta / 120;
            if (g_listScroll < 0) g_listScroll = 0;
            if (g_listScroll > maxScroll) g_listScroll = maxScroll;
            if (before != g_listScroll) InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        case WM_KEYDOWN:
            if (wparam == VK_F5) {
                if (!g_busy) {
                    scanClients(true);
                    g_statusKind = 0;
                    g_statusText = infoStatusText();
                    InvalidateRect(hwnd, nullptr, FALSE);
                }
            } else if (wparam == VK_RETURN) {
                startInject(hwnd);
            }
            return 0;
        case WM_SETCURSOR: {
            POINT p;
            GetCursorPos(&p);
            ScreenToClient(hwnd, &p);
            float lx = p.x / g_scale;
            float ly = p.y / g_scale;
            int action = actionAt(lx, ly);
            if (action == HIT_MIN || action == HIT_CLOSE || action == HIT_REFRESH ||
                    (action == HIT_INJECT && selectedIndex() >= 0 && !g_busy) || action == HIT_ROW) {
                SetCursor(LoadCursorW(nullptr, IDC_HAND));
                return TRUE;
            }
            break;
        }
        case WM_TIMER:
            if (wparam == kTimer) {
                g_timerTicks++;
                if (g_busy) {
                    g_phase++;
                    InvalidateRect(hwnd, nullptr, FALSE);
                } else if (g_timerTicks % 30 == 0) {
                    int before = g_selectedPid;
                    scanClients(false);
                    if (before != g_selectedPid) InvalidateRect(hwnd, nullptr, FALSE);
                    else InvalidateRect(hwnd, nullptr, FALSE);
                }
            }
            return 0;
        case WM_APP_INJECT_DONE: {
            InjectOutcome* outcome = (InjectOutcome*)lparam;
            g_busy = false;
            DWORD targetPid = (DWORD)g_selectedPid;
            if (outcome != nullptr) {
                if (outcome->ok) {
                    g_statusKind = 1;
                    g_statusText = L"\u6ce8\u5165\u6210\u529f \u00b7 \u56de\u5230\u6e38\u620f\u6309 Home \u6253\u5f00\u529f\u80fd\u83dc\u5355";
                } else {
                    g_statusKind = 2;
                    g_statusText = sanitizeStatus(outcome->text);
                }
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

    Gdiplus::GdiplusStartupInput gdiInput;
    if (Gdiplus::GdiplusStartup(&g_gdiplusToken, &gdiInput, nullptr) != Gdiplus::Ok) {
        return 1;
    }
    g_fontFamily = new Gdiplus::FontFamily(L"Microsoft YaHei UI");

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
    int sx = (GetSystemMetrics(SM_CXSCREEN) - W) / 2;
    int sy = (GetSystemMetrics(SM_CYSCREEN) - H) / 2;
    if (sx < 0) sx = 0;
    if (sy < 0) sy = 0;
    HWND hwnd = CreateWindowExW(0, wc.lpszClassName, kAppTitle, WS_POPUP | WS_MINIMIZEBOX | WS_SYSMENU,
            sx, sy, W, H, nullptr, nullptr, instance, nullptr);
    if (hwnd == nullptr) {
        delete g_fontFamily;
        Gdiplus::GdiplusShutdown(g_gdiplusToken);
        return 1;
    }
    HRGN rgn = CreateRoundRectRgn(0, 0, W + 1, H + 1, (int)(16 * g_scale), (int)(16 * g_scale));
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
    Gdiplus::GdiplusShutdown(g_gdiplusToken);
    return 0;
}
