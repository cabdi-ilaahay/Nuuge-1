package com.xamse.nuge.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.xamse.nuge.core.Service
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * PIN-ka adeeg kasta waa la xasuustaa ilaa user-ku beddelo.
 * Plain text lagama kaydiyo: waa la qarxiyaa (AES-GCM) fure ku jira Android Keystore,
 * kaasoo telefoonka ka bixi kara ma aha. PIN-ka laguma qorin log iyo database-ka.
 */
class PinStore(context: Context) {
    private val sp = context.getSharedPreferences("nuge_pin", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    /** pin madhan = tirtir. */
    fun save(service: Service, pin: String) {
        val name = "pin.${service.name}"
        if (pin.isEmpty()) {
            sp.edit().remove(name).apply()
            return
        }
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val iv = cipher.iv
            val sealed = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
            sp.edit().putString(name, Base64.encodeToString(iv + sealed, Base64.NO_WRAP)).apply()
        }
    }

    fun load(service: Service): String = runCatching {
        val stored = sp.getString("pin.${service.name}", null) ?: return@runCatching ""
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
    }.getOrDefault("")

    private companion object {
        const val ALIAS = "nuge_pin_key"
        const val IV_SIZE = 12
    }
}
