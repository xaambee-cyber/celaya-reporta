package mx.celayareporta.app.datos.red

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Identidad del teléfono: una llave EC P-256 que vive en el chip de seguridad
 * (Android Keystore, StrongBox si existe) y NUNCA sale de ahí. Cada solicitud se firma.
 * El texto canónico es idéntico al del puente (src/seguridad/firma.ts).
 */
interface Firmador {
    /** Llave pública en formato SPKI (DER) codificada en base64. */
    val llavePublica: String
    fun firmar(datos: ByteArray): String
}

object Canonico {
    fun texto(metodo: String, ruta: String, fecha: String, cuerpo: String): String =
        "${metodo.uppercase()}\n$ruta\n$fecha\n${sha256Hex(cuerpo.toByteArray(Charsets.UTF_8))}"

    fun sha256Hex(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}

class FirmadorKeystore : Firmador {
    private val alias = "celaya_reporta_dispositivo"
    private val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun llavePrivada(): PrivateKey {
        (almacen.getKey(alias, null) as? PrivateKey)?.let { return it }
        return generar().private
    }

    private fun generar(): KeyPair {
        fun spec(strongBox: Boolean) = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .apply { if (strongBox && android.os.Build.VERSION.SDK_INT >= 28) setIsStrongBoxBacked(true) }
            .build()
        val gen = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
        // StrongBox (chip dedicado) si el teléfono lo tiene; si no, el Keystore normal (TEE).
        return try {
            gen.initialize(spec(true)); gen.generateKeyPair()
        } catch (e: Exception) {
            gen.initialize(spec(false)); gen.generateKeyPair()
        }
    }

    override val llavePublica: String by lazy {
        llavePrivada()
        val pub = almacen.getCertificate(alias).publicKey
        Base64.encodeToString(pub.encoded, Base64.NO_WRAP)
    }

    override fun firmar(datos: ByteArray): String {
        val s = Signature.getInstance("SHA256withECDSA")
        s.initSign(llavePrivada())
        s.update(datos)
        return Base64.encodeToString(s.sign(), Base64.NO_WRAP)
    }
}

/** Para pruebas en la PC y el modo demostración: llave en memoria. */
class FirmadorMemoria : Firmador {
    private val par: KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    override val llavePublica: String = java.util.Base64.getEncoder().encodeToString(par.public.encoded)
    override fun firmar(datos: ByteArray): String {
        val s = Signature.getInstance("SHA256withECDSA")
        s.initSign(par.private)
        s.update(datos)
        return java.util.Base64.getEncoder().encodeToString(s.sign())
    }
}
