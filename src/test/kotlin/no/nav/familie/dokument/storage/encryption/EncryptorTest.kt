package no.nav.familie.dokument.storage.encryption

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

class EncryptorTest {
    private val secretKeyProvider = SecretKeyProvider("Passphrase eller passord eller kall det hva du vil...")

    private val encryptor = Encryptor(secretKeyProvider)

    @Test
    fun at_encrypt_og_decrypt_fungerer() {
        val encryptedStream = encryptor.encryptedStream(fnr, ByteArrayInputStream(originalTekst.toByteArray()))

        val encrypted = toByteArray(encryptedStream)
        assertThat(encrypted).isNotEqualTo(originalTekst.toByteArray())

        val decrypted = encryptor.decrypt(fnr, encrypted)
        assertThat(decrypted).isEqualTo(originalTekst.toByteArray())
    }

    @Test
    fun `samme innhold krypteres ulikt hver gang`() {
        val første = krypter(originalTekst)
        val andre = krypter(originalTekst)

        assertThat(første).isNotEqualTo(andre)
        assertThat(encryptor.decrypt(fnr, første)).isEqualTo(originalTekst.toByteArray())
        assertThat(encryptor.decrypt(fnr, andre)).isEqualTo(originalTekst.toByteArray())
    }

    @Test
    fun `data kryptert med fnr som IV kan fortsatt dekrypteres`() {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKeyProvider.key(fnr), GCMParameterSpec(128, fnr.toByteArray()))
        val gammeltFormat = cipher.doFinal(originalTekst.toByteArray())

        assertThat(encryptor.decrypt(fnr, gammeltFormat)).isEqualTo(originalTekst.toByteArray())
    }

    @Test
    fun `data kryptert med tilfeldig IV kan dekrypteres`() {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKeyProvider.key(fnr), GCMParameterSpec(128, iv))
        val nyttFormat = "FDv2".toByteArray() + iv + cipher.doFinal(originalTekst.toByteArray())

        assertThat(encryptor.decrypt(fnr, nyttFormat)).isEqualTo(originalTekst.toByteArray())
    }

    @Test
    fun `endret chiffertekst avvises`() {
        val kryptert = krypter(originalTekst)
        val midten = kryptert.size / 2
        kryptert[midten] = (kryptert[midten].toInt() xor 1).toByte()

        assertThatThrownBy { encryptor.decrypt(fnr, kryptert) }
            .isInstanceOf(RuntimeException::class.java)
            .hasCauseInstanceOf(AEADBadTagException::class.java)
    }

    @Test
    fun `data kan ikke dekrypteres med et annet fnr`() {
        val kryptert = krypter(originalTekst)

        assertThatThrownBy { encryptor.decrypt("annetfnr", kryptert) }
            .isInstanceOf(RuntimeException::class.java)
            .hasCauseInstanceOf(AEADBadTagException::class.java)
    }

    private fun krypter(tekst: String): ByteArray = toByteArray(encryptor.encryptedStream(fnr, ByteArrayInputStream(tekst.toByteArray())))

    private fun toByteArray(inputStream: InputStream): ByteArray {
        val buffer = ByteArrayOutputStream()

        inputStream.copyTo(buffer, 65536)

        return buffer.toByteArray()
    }

    companion object {
        private val originalTekst =
            @Suppress("ktlint:standard:max-line-length")
            "Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat. Duis aute irure dolor in reprehenderit in voluptate velit esse cillum dolore eu fugiat nulla pariatur. Excepteur sint occaecat cupidatat non proident, sunt in culpa qui officia deserunt mollit anim id est laborum."
        private val fnr = "dummyfnr"
    }
}
