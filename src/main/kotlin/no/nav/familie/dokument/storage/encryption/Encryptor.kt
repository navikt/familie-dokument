package no.nav.familie.dokument.storage.encryption

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.GCMParameterSpec

class Encryptor(
    private val secretKeyProvider: SecretKeyProvider,
) {
    private val secureRandom = SecureRandom()

    fun encryptedStream(
        fnr: String,
        inputStream: InputStream,
    ): InputStream {
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        return SequenceInputStream(
            ByteArrayInputStream(FORMAT_PREFIX + iv),
            CipherInputStream(inputStream, initCipher(Cipher.ENCRYPT_MODE, fnr, iv)),
        )
    }

    fun decrypt(
        fnr: String,
        input: ByteArray,
    ): ByteArray =
        if (hasRandomIv(input)) {
            transform(fnr, input.copyOfRange(FORMAT_PREFIX.size, HEADER_LENGTH), input, HEADER_LENGTH)
        } else {
            transform(fnr, fnr.toByteArray(), input, 0)
        }

    private fun hasRandomIv(input: ByteArray): Boolean =
        input.size >= HEADER_LENGTH && input.copyOfRange(0, FORMAT_PREFIX.size).contentEquals(FORMAT_PREFIX)

    private fun transform(
        fnr: String,
        iv: ByteArray,
        input: ByteArray,
        offset: Int,
    ): ByteArray {
        try {
            val cipher = initCipher(Cipher.DECRYPT_MODE, fnr, iv)
            return cipher.doFinal(input, offset, input.size - offset)
        } catch (e: GeneralSecurityException) {
            throw RuntimeException("Kunne ikke opprette cipher", e)
        }
    }

    private fun initCipher(
        cipherTransformation: Int,
        fnr: String,
        iv: ByteArray,
    ): Cipher {
        try {
            val cipher = Cipher.getInstance(ALGORITHM)
            cipher.init(cipherTransformation, secretKeyProvider.key(fnr), GCMParameterSpec(128, iv))
            return cipher
        } catch (e: GeneralSecurityException) {
            throw RuntimeException("Kunne ikke opprette cipher", e)
        }
    }

    companion object {
        private val ALGORITHM = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private val FORMAT_PREFIX = "FDv2".toByteArray()
        private val HEADER_LENGTH = FORMAT_PREFIX.size + IV_LENGTH
    }
}
