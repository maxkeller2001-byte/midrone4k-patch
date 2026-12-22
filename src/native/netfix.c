// Binds sockets that talk to 192.168.42.x (Mi Drone remote / drone / camera)
// to the USB tethering interface, so the kernel sends them out over USB even
// though the phone's tethering subnet is no longer 192.168.42.0/24.
// Works by redirecting connect/sendto/sendmsg in the GOT of every loaded library.
#include <jni.h>
#include <link.h>
#include <elf.h>
#include <string.h>
#include <stdint.h>
#include <errno.h>
#include <unistd.h>
#include <net/if.h>
#include <netinet/in.h>
#include <sys/mman.h>
#include <sys/socket.h>
#include <android/log.h>

#define TAG "NetFix"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

static int g_logged_bind = 0;
static int g_patched = 0;
static int g_failed = 0;

static int is_target(const struct sockaddr *sa, socklen_t len) {
    uint32_t a;
    if (!sa) return 0;
    if (sa->sa_family == AF_INET && len >= sizeof(struct sockaddr_in)) {
        a = ntohl(((const struct sockaddr_in *)sa)->sin_addr.s_addr);
    } else if (sa->sa_family == AF_INET6 && len >= sizeof(struct sockaddr_in6)) {
        const uint8_t *b = ((const struct sockaddr_in6 *)sa)->sin6_addr.s6_addr;
        static const uint8_t pre[12] = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xff, 0xff};
        if (memcmp(b, pre, 12) != 0) return 0;
        a = ((uint32_t)b[12] << 24) | ((uint32_t)b[13] << 16) | ((uint32_t)b[14] << 8) | b[15];
    } else {
        return 0;
    }
    return (a & 0xffffff00u) == 0xC0A82A00u; /* 192.168.42.0/24 */
}

static void bind_dev(int fd) {
    static const char *names[] = {"rndis0", "usb0", "ncm0", "rndis1", "usb1", "ncm1"};
    int saved = errno;
    for (unsigned i = 0; i < sizeof(names) / sizeof(names[0]); i++) {
        if (if_nametoindex(names[i]) != 0) {
            int r = setsockopt(fd, SOL_SOCKET, SO_BINDTODEVICE, names[i], strlen(names[i]) + 1);
            if (g_logged_bind < 5) {
                g_logged_bind++;
                LOGI("bind fd %d to %s: %s", fd, names[i], r == 0 ? "ok" : strerror(errno));
            }
            errno = saved;
            return;
        }
    }
    if (g_logged_bind < 5) {
        g_logged_bind++;
        LOGI("no usb tethering interface found");
    }
    errno = saved;
}

static int hook_connect(int fd, const struct sockaddr *addr, socklen_t len) {
    if (is_target(addr, len)) bind_dev(fd);
    return connect(fd, addr, len);
}

static ssize_t hook_sendto(int fd, const void *buf, size_t n, int flags,
                           const struct sockaddr *addr, socklen_t len) {
    if (is_target(addr, len)) bind_dev(fd);
    return sendto(fd, buf, n, flags, addr, len);
}

static ssize_t hook_sendmsg(int fd, const struct msghdr *msg, int flags) {
    if (msg && msg->msg_name && is_target((const struct sockaddr *)msg->msg_name, msg->msg_namelen))
        bind_dev(fd);
    return sendmsg(fd, msg, flags);
}

static void *replacement(const char *name) {
    if (strcmp(name, "connect") == 0) return (void *)hook_connect;
    if (strcmp(name, "sendto") == 0) return (void *)hook_sendto;
    if (strcmp(name, "sendmsg") == 0) return (void *)hook_sendmsg;
    return NULL;
}

static void patch_table(uintptr_t base, const Elf64_Rela *rela, size_t count,
                        const Elf64_Sym *sym, const char *str, const char *lib) {
    long page = sysconf(_SC_PAGESIZE);
    for (size_t i = 0; i < count; i++) {
        uint32_t type = ELF64_R_TYPE(rela[i].r_info);
        if (type != R_AARCH64_JUMP_SLOT && type != R_AARCH64_GLOB_DAT) continue;
        uint32_t idx = ELF64_R_SYM(rela[i].r_info);
        if (idx == 0) continue;
        void *rep = replacement(str + sym[idx].st_name);
        if (!rep) continue;
        void **slot = (void **)(base + rela[i].r_offset);
        if (*slot == rep) continue;
        uintptr_t start = (uintptr_t)slot & ~((uintptr_t)page - 1);
        if (mprotect((void *)start, page, PROT_READ | PROT_WRITE) != 0) {
            if (g_failed < 10) {
                g_failed++;
                LOGI("cannot patch %s in %s: %s", str + sym[idx].st_name, lib, strerror(errno));
            }
            continue;
        }
        *slot = rep;
        mprotect((void *)start, page, PROT_READ);
        g_patched++;
        LOGI("patched %s in %s", str + sym[idx].st_name, lib);
    }
}

static int cb(struct dl_phdr_info *info, size_t size, void *data) {
    (void)size;
    (void)data;
    const char *name = info->dlpi_name ? info->dlpi_name : "";
    if (strstr(name, "libnetfix") || strstr(name, "linker") || strstr(name, "/libc.so") ||
        strstr(name, "vdso"))
        return 0;
    uintptr_t base = info->dlpi_addr;
    const Elf64_Dyn *dyn = NULL;
    for (int i = 0; i < info->dlpi_phnum; i++) {
        if (info->dlpi_phdr[i].p_type == PT_DYNAMIC) {
            dyn = (const Elf64_Dyn *)(base + info->dlpi_phdr[i].p_vaddr);
            break;
        }
    }
    if (!dyn) return 0;
    const Elf64_Sym *sym = NULL;
    const char *str = NULL;
    const Elf64_Rela *jmprel = NULL, *rela = NULL;
    size_t jmpsz = 0, relasz = 0;
    for (; dyn->d_tag != DT_NULL; dyn++) {
        switch (dyn->d_tag) {
            case DT_SYMTAB: sym = (const Elf64_Sym *)(base + dyn->d_un.d_ptr); break;
            case DT_STRTAB: str = (const char *)(base + dyn->d_un.d_ptr); break;
            case DT_JMPREL: jmprel = (const Elf64_Rela *)(base + dyn->d_un.d_ptr); break;
            case DT_PLTRELSZ: jmpsz = dyn->d_un.d_val; break;
            case DT_RELA: rela = (const Elf64_Rela *)(base + dyn->d_un.d_ptr); break;
            case DT_RELASZ: relasz = dyn->d_un.d_val; break;
            default: break;
        }
    }
    if (!sym || !str) return 0;
    if (jmprel) patch_table(base, jmprel, jmpsz / sizeof(Elf64_Rela), sym, str, name);
    if (rela) patch_table(base, rela, relasz / sizeof(Elf64_Rela), sym, str, name);
    return 0;
}

JNIEXPORT jint JNICALL Java_com_fimi_fix_NetFix_patch(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    dl_iterate_phdr(cb, NULL);
    return g_patched;
}
