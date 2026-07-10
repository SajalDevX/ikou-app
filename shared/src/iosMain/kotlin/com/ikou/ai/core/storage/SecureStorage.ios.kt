package com.ikou.ai.core.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.*
import platform.Security.*
import kotlinx.cinterop.*
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue

class IOSSecureStorage : SecureStorage {
    private val service = "com.ikou.ai.secure_storage"
    private val accessGroup: String? = null

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override suspend fun put(key: String, value: String) = withContext(Dispatchers.Default) {
        val query = NSMutableDictionary()
        query.setObject(kSecClassGenericPassword, kSecClass as NSCopyingProtocol)
        query.setObject(service, kSecAttrService as NSCopyingProtocol)
        query.setObject(key, kSecAttrAccount as NSCopyingProtocol)
        accessGroup?.let { query.setObject(it, kSecAttrAccessGroup as NSCopyingProtocol) }

        val data = (value as NSString).dataUsingEncoding(NSUTF8StringEncoding)
        query.setObject(data!!, kSecValueData as NSCopyingProtocol)

        // Delete existing first
        SecItemDelete(query as CFDictionaryRef)

        val status = SecItemAdd(query as CFDictionaryRef, null)
        if (status != errSecSuccess) {
            throw Exception("Failed to store key: $key, status: $status")
        }
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override suspend fun get(key: String): String? = withContext(Dispatchers.Default) {
        memScoped {
            val query = NSMutableDictionary()
            query.setObject(kSecClassGenericPassword, kSecClass as NSCopyingProtocol)
            query.setObject(service, kSecAttrService as NSCopyingProtocol)
            query.setObject(key, kSecAttrAccount as NSCopyingProtocol)
            accessGroup?.let { query.setObject(it, kSecAttrAccessGroup as NSCopyingProtocol) }
            query.setObject(kCFBooleanTrue, kSecReturnData as NSCopyingProtocol)
            query.setObject(kSecMatchLimitOne, kSecMatchLimit as NSCopyingProtocol)

            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query as CFDictionaryRef, result.ptr)

            if (status == errSecSuccess) {
                val data = result.value as? NSData
                return@withContext data?.let {
                    NSString.create(it, NSUTF8StringEncoding)?.toString()
                }
            }
            if (status == errSecItemNotFound) return@withContext null
            throw Exception("Failed to get key: $key, status: $status")
        }
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override suspend fun delete(key: String) = withContext(Dispatchers.Default) {
        val query = NSMutableDictionary()
        query.setObject(kSecClassGenericPassword, kSecClass as NSCopyingProtocol)
        query.setObject(service, kSecAttrService as NSCopyingProtocol)
        query.setObject(key, kSecAttrAccount as NSCopyingProtocol)
        accessGroup?.let { query.setObject(it, kSecAttrAccessGroup as NSCopyingProtocol) }

        val status = SecItemDelete(query as CFDictionaryRef)
        if (status != errSecSuccess && status != errSecItemNotFound) {
            throw Exception("Failed to delete key: $key, status: $status")
        }
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override suspend fun clear() = withContext(Dispatchers.Default) {
        val query = NSMutableDictionary()
        query.setObject(kSecClassGenericPassword, kSecClass as NSCopyingProtocol)
        query.setObject(service, kSecAttrService as NSCopyingProtocol)
        accessGroup?.let { query.setObject(it, kSecAttrAccessGroup as NSCopyingProtocol) }

        val status = SecItemDelete(query as CFDictionaryRef)
        if (status != errSecSuccess && status != errSecItemNotFound) {
            throw Exception("Failed to clear secure storage, status: $status")
        }
    }
}
