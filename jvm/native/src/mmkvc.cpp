#include "mmkvc.h"

#include "MMKV.h"

#include <atomic>
#include <cstddef>
#include <cstdlib>
#include <cstring>
#include <exception>
#include <limits>
#include <new>
#include <stdexcept>
#include <string>
#include <utility>
#include <vector>

namespace {

using Logger = MMKVCLogger;

std::atomic<Logger> g_logger{nullptr};
thread_local std::string g_last_error;

void set_last_error(const char *message) noexcept {
    try {
        g_last_error = message != nullptr ? message : "unknown native error";
    } catch (...) {
        // There is no safer reporting channel if even recording the error fails.
    }
}

void clear_last_error() noexcept {
    try {
        g_last_error.clear();
    } catch (...) {
        // std::string::clear() is noexcept in supported standard libraries.
    }
}

template <typename Result, typename Function>
Result guarded(const Result fallback, Function &&function) noexcept {
    try {
        Result result = std::forward<Function>(function)();
        clear_last_error();
        return result;
    } catch (const std::exception &error) {
        set_last_error(error.what());
    } catch (...) {
        set_last_error("unknown C++ exception");
    }
    return fallback;
}

template <typename Function>
void guarded_void(Function &&function) noexcept {
    try {
        std::forward<Function>(function)();
        clear_last_error();
    } catch (const std::exception &error) {
        set_last_error(error.what());
    } catch (...) {
        set_last_error("unknown C++ exception");
    }
}

MMKV *kv_from_handle(void *handle) noexcept {
    return static_cast<MMKV *>(handle);
}

MMKV &require_kv(void *handle) {
    MMKV *kv = kv_from_handle(handle);
    if (kv == nullptr) {
        throw std::invalid_argument("MMKV handle is null");
    }
    return *kv;
}

const char *require_string(const char *value, const char *name) {
    if (value == nullptr) {
        throw std::invalid_argument(std::string{name} + " is null");
    }
    return value;
}

MMKVPath_t to_mmkv_path(const char *value, const char *name) {
    return string2MMKVPath_t(std::string{require_string(value, name)});
}

char *copy_string(const std::string &source) {
    const size_t length = source.size() + 1;
    auto *buffer = static_cast<char *>(std::malloc(length));
    if (buffer == nullptr) {
        throw std::bad_alloc{};
    }
    std::memcpy(buffer, source.c_str(), length);
    return buffer;
}

void free_string_list_contents(MMKVCStringList *list) noexcept {
    if (list == nullptr) {
        return;
    }
    if (list->items != nullptr) {
        for (uint64_t index = 0; index < list->size; ++index) {
            std::free(list->items[index]);
        }
        std::free(list->items);
    }
    std::free(list);
}

MMKVCStringList *copy_string_list(const std::vector<std::string> &strings) {
    auto *result = static_cast<MMKVCStringList *>(std::calloc(1, sizeof(MMKVCStringList)));
    if (result == nullptr) {
        throw std::bad_alloc{};
    }

    result->size = static_cast<uint64_t>(strings.size());
    if (strings.empty()) {
        return result;
    }

    result->items = static_cast<char **>(std::calloc(strings.size(), sizeof(char *)));
    if (result->items == nullptr) {
        std::free(result);
        throw std::bad_alloc{};
    }

    try {
        for (size_t index = 0; index < strings.size(); ++index) {
            result->items[index] = copy_string(strings[index]);
        }
    } catch (...) {
        free_string_list_contents(result);
        throw;
    }
    return result;
}

size_t checked_size(const uint64_t size) {
    if (size > static_cast<uint64_t>((std::numeric_limits<size_t>::max)())) {
        throw std::length_error("native buffer size exceeds size_t");
    }
    return static_cast<size_t>(size);
}

MMKVConfig build_mmkv_config(const int32_t mode,
                             const std::string *crypt,
                             const bool aes256,
                             const MMKVPath_t *root_path,
                             const uint64_t expected_capacity,
                             const int32_t enable_key_expire,
                             const uint32_t expired_in_seconds,
                             const bool enable_compare_before_set,
                             const int32_t recover,
                             const uint32_t item_size_limit,
                             const bool rotate_iv_on_first_write) {
    MMKVConfig config;
    config.mode = static_cast<MMKVMode>(mode);
#ifndef MMKV_DISABLE_CRYPT
    config.aes256 = aes256;
    config.cryptKey = crypt;
#else
    (void) aes256;
    (void) crypt;
#endif
    config.rootPath = root_path;
    config.expectedCapacity = checked_size(expected_capacity);
    if (enable_key_expire == 0) {
        config.enableKeyExpire = false;
    } else if (enable_key_expire > 0) {
        config.enableKeyExpire = true;
    }
    config.expiredInSeconds = expired_in_seconds;
    config.enableCompareBeforeSet = enable_compare_before_set;
    if (recover >= 0) {
        if (recover != static_cast<int32_t>(OnErrorDiscard) &&
            recover != static_cast<int32_t>(OnErrorRecover)) {
            throw std::invalid_argument("unsupported MMKVRecoverStrategic value");
        }
        config.recover = static_cast<MMKVRecoverStrategic>(recover);
    }
    config.itemSizeLimit = item_size_limit;
    config.rotateIVOnFirstWrite = rotate_iv_on_first_write;
    return config;
}

class KotlinMMKVHandler final : public mmkv::MMKVHandler {
public:
    void mmkvLog(const MMKVLogLevel level,
                 const char *file,
                 int,
                 const char *,
                 MMKVLog_t message) override {
        const Logger logger = g_logger.load(std::memory_order_acquire);
        if (logger != nullptr) {
            logger(static_cast<int32_t>(level), file != nullptr ? file : "", message.c_str());
        }
    }
};

KotlinMMKVHandler g_handler;

} // namespace

MMKVC_API void mmkv_initialize(const char *path, const int32_t level, const Logger logger) {
    guarded_void([&] {
        const MMKVPath_t root_path = to_mmkv_path(path, "path");
        g_logger.store(logger, std::memory_order_release);
        try {
            MMKV::initializeMMKV(
                root_path,
                static_cast<MMKVLogLevel>(level),
                logger != nullptr ? &g_handler : nullptr
            );
        } catch (...) {
            // The upcall stub is owned by the JVM Arena. Do not retain it if
            // Kotlin closes that Arena after a failed initialization.
            g_logger.store(nullptr, std::memory_order_release);
            try {
                MMKV::unRegisterHandler();
            } catch (...) {
                // Preserve the original initialization exception.
            }
            throw;
        }
    });
}

MMKVC_API void *mmkv_defaultMMKV(const int32_t mode, const char *cryptKey) {
    return guarded<void *>(nullptr, [&]() -> void * {
        std::string crypt_storage;
        const std::string *crypt = nullptr;
        if (cryptKey != nullptr && cryptKey[0] != '\0') {
            crypt_storage = cryptKey;
            crypt = &crypt_storage;
        }
        MMKV *kv = MMKV::defaultMMKV(static_cast<MMKVMode>(mode), crypt);
        if (kv == nullptr) {
            throw std::runtime_error("MMKV::defaultMMKV returned null");
        }
        return kv;
    });
}

MMKVC_API void *mmkv_defaultMMKVWithConfig(const int32_t mode,
                                           const char *cryptKey,
                                           const bool aes256,
                                           const uint64_t expectedCapacity,
                                           const int32_t enableKeyExpire,
                                           const uint32_t expiredInSeconds,
                                           const bool enableCompareBeforeSet,
                                           const int32_t recover,
                                           const uint32_t itemSizeLimit,
                                           const bool rotateIVOnFirstWrite) {
    return guarded<void *>(nullptr, [&]() -> void * {
        std::string crypt_storage;
        const std::string *crypt = nullptr;
        if (cryptKey != nullptr && cryptKey[0] != '\0') {
            crypt_storage = cryptKey;
            crypt = &crypt_storage;
        }
        const MMKVConfig config = build_mmkv_config(
            mode,
            crypt,
            aes256,
            nullptr,
            expectedCapacity,
            enableKeyExpire,
            expiredInSeconds,
            enableCompareBeforeSet,
            recover,
            itemSizeLimit,
            rotateIVOnFirstWrite
        );
        MMKV *kv = MMKV::defaultMMKV(config);
        if (kv == nullptr) {
            throw std::runtime_error("MMKV::defaultMMKV returned null");
        }
        return kv;
    });
}

MMKVC_API void *mmkv_mmkvWithID(const char *id,
                                const int32_t mode,
                                const char *cryptKey,
                                const char *path) {
    return guarded<void *>(nullptr, [&]() -> void * {
        const std::string mmap_id{require_string(id, "id")};

        std::string crypt_storage;
        const std::string *crypt = nullptr;
        if (cryptKey != nullptr && cryptKey[0] != '\0') {
            crypt_storage = cryptKey;
            crypt = &crypt_storage;
        }

        MMKVPath_t path_storage;
        const MMKVPath_t *root_path = nullptr;
        if (path != nullptr && path[0] != '\0') {
            path_storage = to_mmkv_path(path, "path");
            root_path = &path_storage;
        }

        MMKV *kv = MMKV::mmkvWithID(mmap_id, static_cast<MMKVMode>(mode), crypt, root_path);
        if (kv == nullptr) {
            throw std::runtime_error("MMKV::mmkvWithID returned null");
        }
        return kv;
    });
}

MMKVC_API void *mmkv_mmkvWithIDConfig(const char *id,
                                      const int32_t mode,
                                      const char *cryptKey,
                                      const bool aes256,
                                      const char *path,
                                      const uint64_t expectedCapacity,
                                      const int32_t enableKeyExpire,
                                      const uint32_t expiredInSeconds,
                                      const bool enableCompareBeforeSet,
                                      const int32_t recover,
                                      const uint32_t itemSizeLimit,
                                      const bool rotateIVOnFirstWrite) {
    return guarded<void *>(nullptr, [&]() -> void * {
        const std::string mmap_id{require_string(id, "id")};

        std::string crypt_storage;
        const std::string *crypt = nullptr;
        if (cryptKey != nullptr && cryptKey[0] != '\0') {
            crypt_storage = cryptKey;
            crypt = &crypt_storage;
        }

        MMKVPath_t path_storage;
        const MMKVPath_t *root_path = nullptr;
        if (path != nullptr && path[0] != '\0') {
            path_storage = to_mmkv_path(path, "path");
            root_path = &path_storage;
        }

        const MMKVConfig config = build_mmkv_config(
            mode,
            crypt,
            aes256,
            root_path,
            expectedCapacity,
            enableKeyExpire,
            expiredInSeconds,
            enableCompareBeforeSet,
            recover,
            itemSizeLimit,
            rotateIVOnFirstWrite
        );
        MMKV *kv = MMKV::mmkvWithID(mmap_id, config);
        if (kv == nullptr) {
            throw std::runtime_error("MMKV::mmkvWithID returned null");
        }
        return kv;
    });
}

MMKVC_API int32_t getInt(void *handle, const char *key, const int32_t defaultValue) {
    return guarded<int32_t>(defaultValue, [&] {
        return require_kv(handle).getInt32(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setInt(void *handle, const char *key, const int32_t value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setIntExpire(void *handle,
                            const char *key,
                            const int32_t value,
                            const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API char *getString(void *handle, const char *key, const char *defaultValue) {
    return guarded<char *>(nullptr, [&] {
        std::string result;
        if (!require_kv(handle).getString(require_string(key, "key"), result)) {
            result = defaultValue != nullptr ? defaultValue : "";
        }
        return copy_string(result);
    });
}

MMKVC_API bool setString(void *handle, const char *key, const char *value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(
            std::string{require_string(value, "value")},
            require_string(key, "key")
        );
    });
}

MMKVC_API float getFloat(void *handle, const char *key, const float defaultValue) {
    return guarded<float>(defaultValue, [&] {
        return require_kv(handle).getFloat(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setFloat(void *handle, const char *key, const float value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setFloatExpire(void *handle,
                              const char *key,
                              const float value,
                              const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API int64_t getLong(void *handle, const char *key, const int64_t defaultValue) {
    return guarded<int64_t>(defaultValue, [&] {
        return require_kv(handle).getInt64(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setLong(void *handle, const char *key, const int64_t value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setLongExpire(void *handle,
                             const char *key,
                             const int64_t value,
                             const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API double getDouble(void *handle, const char *key, const double defaultValue) {
    return guarded<double>(defaultValue, [&] {
        return require_kv(handle).getDouble(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setDouble(void *handle, const char *key, const double value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setDoubleExpire(void *handle,
                               const char *key,
                               const double value,
                               const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API bool getBoolean(void *handle, const char *key, const bool defaultValue) {
    return guarded<bool>(defaultValue, [&] {
        return require_kv(handle).getBool(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setBoolean(void *handle, const char *key, const bool value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setBooleanExpire(void *handle,
                                const char *key,
                                const bool value,
                                const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API uint8_t *getByteArray(void *handle, const char *key, uint64_t *size) {
    return guarded<uint8_t *>(nullptr, [&]() -> uint8_t * {
        if (size == nullptr) {
            throw std::invalid_argument("size is null");
        }
        *size = 0;

        mmkv::MMBuffer buffer;
        if (!require_kv(handle).getBytes(require_string(key, "key"), buffer)) {
            return nullptr;
        }

        *size = static_cast<uint64_t>(buffer.length());
        const size_t allocation_size = buffer.length() == 0 ? 1 : buffer.length();
        auto *data = static_cast<uint8_t *>(std::malloc(allocation_size));
        if (data == nullptr) {
            throw std::bad_alloc{};
        }
        if (buffer.length() != 0) {
            std::memcpy(data, buffer.getPtr(), buffer.length());
        }
        return data;
    });
}

MMKVC_API bool setByteArray(void *handle,
                            const char *key,
                            const uint8_t *value,
                            const uint64_t size) {
    return guarded<bool>(false, [&] {
        const size_t native_size = checked_size(size);
        if (value == nullptr && native_size != 0) {
            throw std::invalid_argument("value is null for a non-empty byte array");
        }
        uint8_t empty_value = 0;
        void *bytes = native_size == 0
            ? static_cast<void *>(&empty_value)
            : const_cast<uint8_t *>(value);
        const mmkv::MMBuffer buffer{bytes, native_size, mmkv::MMBufferNoCopy};
        return require_kv(handle).set(buffer, require_string(key, "key"));
    });
}

MMKVC_API bool setByteArrayExpire(void *handle,
                                  const char *key,
                                  const uint8_t *value,
                                  const uint64_t size,
                                  const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        const size_t native_size = checked_size(size);
        if (value == nullptr && native_size != 0) {
            throw std::invalid_argument("value is null for a non-empty byte array");
        }
        uint8_t empty_value = 0;
        void *bytes = native_size == 0
            ? static_cast<void *>(&empty_value)
            : const_cast<uint8_t *>(value);
        const mmkv::MMBuffer buffer{bytes, native_size, mmkv::MMBufferNoCopy};
        return require_kv(handle).set(buffer, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API uint32_t getUInt(void *handle, const char *key, const uint32_t defaultValue) {
    return guarded<uint32_t>(defaultValue, [&] {
        return require_kv(handle).getUInt32(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setUInt(void *handle, const char *key, const uint32_t value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setUIntExpire(void *handle,
                             const char *key,
                             const uint32_t value,
                             const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API uint64_t getULong(void *handle, const char *key, const uint64_t defaultValue) {
    return guarded<uint64_t>(defaultValue, [&] {
        return require_kv(handle).getUInt64(require_string(key, "key"), defaultValue);
    });
}

MMKVC_API bool setULong(void *handle, const char *key, const uint64_t value) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"));
    });
}

MMKVC_API bool setULongExpire(void *handle,
                              const char *key,
                              const uint64_t value,
                              const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).set(value, require_string(key, "key"), expireDuration);
    });
}

MMKVC_API MMKVCStringList *getStringSet(void *handle, const char *key) {
    return guarded<MMKVCStringList *>(nullptr, [&]() -> MMKVCStringList * {
        std::vector<std::string> values;
        if (!require_kv(handle).getVector(require_string(key, "key"), values)) {
            return nullptr;
        }
        return copy_string_list(values);
    });
}

MMKVC_API bool setStringSet(void *handle,
                            const char *key,
                            const char **value,
                            const uint64_t size) {
    return guarded<bool>(false, [&] {
        MMKV &kv = require_kv(handle);
        const char *native_key = require_string(key, "key");
        if (value == nullptr) {
            if (size != 0) {
                throw std::invalid_argument("value is null for a non-empty string array");
            }
            if (kv.isReadOnly()) {
                return false;
            }
            kv.removeValueForKey(native_key);
            return true;
        }

        const size_t native_size = checked_size(size);
        std::vector<std::string> values;
        values.reserve(native_size);
        for (size_t index = 0; index < native_size; ++index) {
            if (value[index] != nullptr) {
                values.emplace_back(value[index]);
            }
        }
        return kv.set(values, native_key);
    });
}

MMKVC_API bool setStringSetExpire(void *handle,
                                  const char *key,
                                  const char **value,
                                  const uint64_t size,
                                  const uint32_t expireDuration) {
    return guarded<bool>(false, [&] {
        MMKV &kv = require_kv(handle);
        const char *native_key = require_string(key, "key");
        if (value == nullptr) {
            if (size != 0) {
                throw std::invalid_argument("value is null for a non-empty string array");
            }
            if (kv.isReadOnly()) {
                return false;
            }
            kv.removeValueForKey(native_key);
            return true;
        }

        const size_t native_size = checked_size(size);
        std::vector<std::string> values;
        values.reserve(native_size);
        for (size_t index = 0; index < native_size; ++index) {
            if (value[index] != nullptr) {
                values.emplace_back(value[index]);
            }
        }
        return kv.set(values, native_key, expireDuration);
    });
}

MMKVC_API void mmkv_removeValueForKey(void *handle, const char *key) {
    guarded_void([&] {
        require_kv(handle).removeValueForKey(require_string(key, "key"));
    });
}

MMKVC_API void mmkv_removeValuesForKeys(void *handle, const char **keys, const uint64_t size) {
    guarded_void([&] {
        const size_t native_size = checked_size(size);
        if (keys == nullptr && native_size != 0) {
            throw std::invalid_argument("keys is null for a non-empty key array");
        }

        std::vector<std::string> values;
        values.reserve(native_size);
        for (size_t index = 0; index < native_size; ++index) {
            if (keys[index] != nullptr) {
                values.emplace_back(keys[index]);
            }
        }
        require_kv(handle).removeValuesForKeys(values);
    });
}

MMKVC_API uint64_t mmkv_actualSize(void *handle) {
    return guarded<uint64_t>(0, [&] {
        return static_cast<uint64_t>(require_kv(handle).actualSize());
    });
}

MMKVC_API uint64_t mmkv_count(void *handle) {
    return guarded<uint64_t>(0, [&] {
        return static_cast<uint64_t>(require_kv(handle).count());
    });
}

MMKVC_API uint64_t mmkv_countNonExpiredKeys(void *handle) {
    return guarded<uint64_t>(0, [&] {
        return static_cast<uint64_t>(require_kv(handle).count(true));
    });
}

MMKVC_API uint64_t mmkv_totalSize(void *handle) {
    return guarded<uint64_t>(0, [&] {
        return static_cast<uint64_t>(require_kv(handle).totalSize());
    });
}

MMKVC_API void mmkv_clearMemoryCache(void *handle) {
    guarded_void([&] {
        require_kv(handle).clearMemoryCache();
    });
}

MMKVC_API void mmkv_clearAll(void *handle) {
    guarded_void([&] {
        require_kv(handle).clearAll();
    });
}

MMKVC_API void mmkv_close(void *handle) {
    guarded_void([&] {
        require_kv(handle).close();
    });
}

MMKVC_API void mmkv_close_handle(void **handle) {
    guarded_void([&] {
        if (handle == nullptr || *handle == nullptr) {
            return;
        }
        MMKV *kv = kv_from_handle(*handle);
        *handle = nullptr;
        kv->close();
    });
}

MMKVC_API MMKVCStringList *mmkv_allKeys(void *handle) {
    return guarded<MMKVCStringList *>(nullptr, [&] {
        return copy_string_list(require_kv(handle).allKeys());
    });
}

MMKVC_API MMKVCStringList *mmkv_allNonExpiredKeys(void *handle) {
    return guarded<MMKVCStringList *>(nullptr, [&] {
        return copy_string_list(require_kv(handle).allKeys(true));
    });
}

MMKVC_API bool mmkv_containsKey(void *handle, const char *key) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).containsKey(require_string(key, "key"));
    });
}

MMKVC_API bool mmkv_enableAutoKeyExpire(void *handle, const uint32_t expiredInSeconds) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).enableAutoKeyExpire(expiredInSeconds);
    });
}

MMKVC_API bool mmkv_disableAutoKeyExpire(void *handle) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).disableAutoKeyExpire();
    });
}

MMKVC_API uint32_t mmkv_getExpireTimeForKey(void *handle, const char *key) {
    return guarded<uint32_t>(0, [&] {
        return require_kv(handle).getExpireTimeForKey(require_string(key, "key"));
    });
}

MMKVC_API bool mmkv_isReadOnly(void *handle) {
    return guarded<bool>(false, [&] {
        return require_kv(handle).isReadOnly();
    });
}

MMKVC_API void mmkv_checkReSetCryptKey(void *handle, const char *cryptKey) {
    guarded_void([&] {
        MMKV &kv = require_kv(handle);
        if (cryptKey == nullptr) {
            kv.checkReSetCryptKey(nullptr);
            return;
        }
        const std::string crypt{cryptKey};
        kv.checkReSetCryptKey(&crypt);
    });
}

MMKVC_API char *mmkv_mmapID(void *handle) {
    return guarded<char *>(nullptr, [&] {
        return copy_string(require_kv(handle).mmapID());
    });
}

MMKVC_API void mmkv_sync(void *handle, const bool sync) {
    guarded_void([&] {
        require_kv(handle).sync(sync ? MMKV_SYNC : MMKV_ASYNC);
    });
}

MMKVC_API void mmkv_trim(void *handle) {
    guarded_void([&] {
        require_kv(handle).trim();
    });
}

MMKVC_API bool mmkv_backupOneToDirectory(const char *mmapID,
                                         const char *dstDir,
                                         const char *srcDir) {
    return guarded<bool>(false, [&] {
        const std::string mmap_id{require_string(mmapID, "mmapID")};
        const MMKVPath_t destination = to_mmkv_path(dstDir, "dstDir");
        if (srcDir == nullptr) {
            return MMKV::backupOneToDirectory(mmap_id, destination, nullptr);
        }
        const MMKVPath_t source = to_mmkv_path(srcDir, "srcDir");
        return MMKV::backupOneToDirectory(mmap_id, destination, &source);
    });
}

MMKVC_API uint64_t mmkv_pageSize() {
    return guarded<uint64_t>(0, [] {
        return static_cast<uint64_t>(mmkv::DEFAULT_MMAP_SIZE);
    });
}

MMKVC_API void mmkv_setLogLevel(const int32_t level) {
    guarded_void([&] {
        MMKV::setLogLevel(static_cast<MMKVLogLevel>(level));
    });
}

MMKVC_API const char *mmkv_version() {
    clear_last_error();
    return MMKV_VERSION;
}

MMKVC_API void mmkv_unregisterHandler() {
    guarded_void([] {
        g_logger.store(nullptr, std::memory_order_release);
        MMKV::unRegisterHandler();
    });
}

MMKVC_API void mmkv_on_exit() {
    guarded_void([] {
        g_logger.store(nullptr, std::memory_order_release);
        MMKV::onExit();
    });
}

MMKVC_API void mmkv_free(void *ptr) {
    std::free(ptr);
}

MMKVC_API const char *mmkv_last_error() {
    return g_last_error.empty() ? nullptr : g_last_error.c_str();
}
