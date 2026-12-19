#ifndef MMKV_KOTLIN_MMKVC_H
#define MMKV_KOTLIN_MMKVC_H

#include <stdbool.h>
#include <stdint.h>

#if defined(__cplusplus)
#    define MMKVC_EXTERN_C extern "C"
#else
#    define MMKVC_EXTERN_C extern
#endif

#if defined(_WIN32) && defined(MMKVC_BUILDING_LIBRARY)
#    define MMKVC_API MMKVC_EXTERN_C __declspec(dllexport)
#elif defined(_WIN32)
#    define MMKVC_API MMKVC_EXTERN_C __declspec(dllimport)
#else
#    define MMKVC_API MMKVC_EXTERN_C __attribute__((visibility("default")))
#endif

typedef void (*MMKVCLogger)(int32_t level, const char *tag, const char *message);

typedef struct MMKVCStringList {
    char **items;
    uint64_t size;
} MMKVCStringList;

MMKVC_API void mmkv_initialize(const char *path, int32_t level, MMKVCLogger logger);
MMKVC_API void *mmkv_defaultMMKV(int32_t mode, const char *cryptKey);
MMKVC_API void *mmkv_defaultMMKVWithConfig(int32_t mode,
                                           const char *cryptKey,
                                           bool aes256,
                                           uint64_t expectedCapacity,
                                           int32_t enableKeyExpire,
                                           uint32_t expiredInSeconds,
                                           bool enableCompareBeforeSet,
                                           int32_t recover,
                                           uint32_t itemSizeLimit,
                                           bool rotateIVOnFirstWrite);
MMKVC_API void *mmkv_mmkvWithID(const char *id, int32_t mode, const char *cryptKey, const char *path);
MMKVC_API void *mmkv_mmkvWithIDConfig(const char *id,
                                      int32_t mode,
                                      const char *cryptKey,
                                      bool aes256,
                                      const char *path,
                                      uint64_t expectedCapacity,
                                      int32_t enableKeyExpire,
                                      uint32_t expiredInSeconds,
                                      bool enableCompareBeforeSet,
                                      int32_t recover,
                                      uint32_t itemSizeLimit,
                                      bool rotateIVOnFirstWrite);

MMKVC_API int32_t getInt(void *handle, const char *key, int32_t defaultValue);
MMKVC_API bool setInt(void *handle, const char *key, int32_t value);
MMKVC_API bool setIntExpire(void *handle, const char *key, int32_t value, uint32_t expireDuration);
/* Returned strings and bytes are owned by the caller and require mmkv_free(). */
MMKVC_API char *getString(void *handle, const char *key, const char *defaultValue);
MMKVC_API bool setString(void *handle, const char *key, const char *value);
MMKVC_API float getFloat(void *handle, const char *key, float defaultValue);
MMKVC_API bool setFloat(void *handle, const char *key, float value);
MMKVC_API bool setFloatExpire(void *handle, const char *key, float value, uint32_t expireDuration);
MMKVC_API int64_t getLong(void *handle, const char *key, int64_t defaultValue);
MMKVC_API bool setLong(void *handle, const char *key, int64_t value);
MMKVC_API bool setLongExpire(void *handle, const char *key, int64_t value, uint32_t expireDuration);
MMKVC_API double getDouble(void *handle, const char *key, double defaultValue);
MMKVC_API bool setDouble(void *handle, const char *key, double value);
MMKVC_API bool setDoubleExpire(void *handle, const char *key, double value, uint32_t expireDuration);
MMKVC_API bool getBoolean(void *handle, const char *key, bool defaultValue);
MMKVC_API bool setBoolean(void *handle, const char *key, bool value);
MMKVC_API bool setBooleanExpire(void *handle, const char *key, bool value, uint32_t expireDuration);
MMKVC_API uint8_t *getByteArray(void *handle, const char *key, uint64_t *size);
MMKVC_API bool setByteArray(void *handle, const char *key, const uint8_t *value, uint64_t size);
MMKVC_API bool setByteArrayExpire(void *handle,
                                  const char *key,
                                  const uint8_t *value,
                                  uint64_t size,
                                  uint32_t expireDuration);
MMKVC_API uint32_t getUInt(void *handle, const char *key, uint32_t defaultValue);
MMKVC_API bool setUInt(void *handle, const char *key, uint32_t value);
MMKVC_API bool setUIntExpire(void *handle, const char *key, uint32_t value, uint32_t expireDuration);
MMKVC_API uint64_t getULong(void *handle, const char *key, uint64_t defaultValue);
MMKVC_API bool setULong(void *handle, const char *key, uint64_t value);
MMKVC_API bool setULongExpire(void *handle, const char *key, uint64_t value, uint32_t expireDuration);

/*
 * Returned lists, their items array, and every item string are independently
 * allocated. Free each string, then items, then the list with mmkv_free().
 */
MMKVC_API MMKVCStringList *getStringSet(void *handle, const char *key);
MMKVC_API bool setStringSet(void *handle, const char *key, const char **value, uint64_t size);
MMKVC_API bool setStringSetExpire(void *handle,
                                  const char *key,
                                  const char **value,
                                  uint64_t size,
                                  uint32_t expireDuration);
MMKVC_API void mmkv_removeValueForKey(void *handle, const char *key);
MMKVC_API void mmkv_removeValuesForKeys(void *handle, const char **keys, uint64_t size);
MMKVC_API uint64_t mmkv_actualSize(void *handle);
MMKVC_API uint64_t mmkv_count(void *handle);
MMKVC_API uint64_t mmkv_countNonExpiredKeys(void *handle);
MMKVC_API uint64_t mmkv_totalSize(void *handle);
MMKVC_API void mmkv_clearMemoryCache(void *handle);
MMKVC_API void mmkv_clearAll(void *handle);
/* The handle is permanently invalid after either close operation. */
MMKVC_API void mmkv_close(void *handle);
MMKVC_API void mmkv_close_handle(void **handle);
MMKVC_API MMKVCStringList *mmkv_allKeys(void *handle);
MMKVC_API MMKVCStringList *mmkv_allNonExpiredKeys(void *handle);
MMKVC_API bool mmkv_containsKey(void *handle, const char *key);
MMKVC_API bool mmkv_enableAutoKeyExpire(void *handle, uint32_t expiredInSeconds);
MMKVC_API bool mmkv_disableAutoKeyExpire(void *handle);
MMKVC_API uint32_t mmkv_getExpireTimeForKey(void *handle, const char *key);
MMKVC_API bool mmkv_isReadOnly(void *handle);
MMKVC_API void mmkv_checkReSetCryptKey(void *handle, const char *cryptKey);
/* Returned mmap ID is owned by the caller and requires mmkv_free(). */
MMKVC_API char *mmkv_mmapID(void *handle);
MMKVC_API void mmkv_sync(void *handle, bool sync);
MMKVC_API void mmkv_trim(void *handle);
MMKVC_API bool mmkv_backupOneToDirectory(const char *mmapID, const char *dstDir, const char *srcDir);

MMKVC_API uint64_t mmkv_pageSize(void);
MMKVC_API void mmkv_setLogLevel(int32_t level);
/* Borrowed process-lifetime string. Do not free. */
MMKVC_API const char *mmkv_version(void);
MMKVC_API void mmkv_unregisterHandler(void);
MMKVC_API void mmkv_on_exit(void);

/*
 * Frees memory returned by this library. In particular, callers must use
 * this instead of the process/default C runtime on Windows.
 */
MMKVC_API void mmkv_free(void *ptr);

/*
 * Borrowed thread-local string containing the most recent C++ exception
 * caught by this binding. It remains valid until the next binding call on
 * the same thread and must not be freed.
 */
MMKVC_API const char *mmkv_last_error(void);

#endif
