package com.nira.explorer.data

import android.content.Context
import android.content.SharedPreferences
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.UserInfo
import java.security.MessageDigest

/**
 * Trust-on-first-use host key pinning for the built-in SFTP client.
 *
 * The previous implementation used `StrictHostKeyChecking=no`, which accepted any
 * host key on every connection (MITM friendly). This repository records the first
 * SHA-256 fingerprint per host and rejects a changed key afterwards, while still
 * allowing the very first connection without an extra confirmation step.
 */
class PinnedHostKeyRepository(
    private val prefs: SharedPreferences
) : HostKeyRepository {

    override fun check(host: String, key: ByteArray): Int {
        val fingerprint = sha256(key)
        val stored = prefs.getString(host, null)
        return when {
            stored == null -> {
                prefs.edit().putString(host, fingerprint).apply()
                HostKeyRepository.OK
            }
            stored == fingerprint -> HostKeyRepository.OK
            else -> HostKeyRepository.CHANGED
        }
    }

    override fun add(hostkey: HostKey, ui: UserInfo?) {
        // Keys are recorded inside check() on first use.
    }

    override fun remove(host: String, type: String) {
        prefs.edit().remove(host).apply()
    }

    override fun remove(host: String, type: String, key: ByteArray) {
        prefs.edit().remove(host).apply()
    }

    override fun getKnownHostsRepositoryID(): String = "nira-pinned-host-keys"

    override fun getHostKey(): Array<HostKey> = emptyArray()

    override fun getHostKey(host: String, type: String?): Array<HostKey>? = null

    companion object {
        private const val PREFS = "nira_known_hosts"

        fun sha256(key: ByteArray): String =
            MessageDigest.getInstance("SHA-256")
                .digest(key)
                .joinToString("") { "%02x".format(it) }

        fun forContext(context: Context): PinnedHostKeyRepository =
            PinnedHostKeyRepository(
                context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            )
    }
}
