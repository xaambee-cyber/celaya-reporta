package mx.celayareporta.app

import mx.celayareporta.app.datos.red.Canonico
import mx.celayareporta.app.datos.red.FirmadorMemoria
import mx.celayareporta.app.dominio.CalidadFoto
import mx.celayareporta.app.dominio.Placas
import mx.celayareporta.app.dominio.avancePlazo
import mx.celayareporta.app.dominio.domicilio
import mx.celayareporta.app.dominio.ligaMaps
import mx.celayareporta.app.dominio.telefono10
import mx.celayareporta.app.ui.reportar.etiquetaPrivacidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64

class LogicaTest {
    private fun imagen(w: Int, h: Int, f: (Int, Int) -> Int) = IntArray(w * h) { i -> f(i % w, i / w) }

    @Test fun fotoOscuraSeDetecta() {
        val r = CalidadFoto.evaluar(imagen(64, 64) { _, _ -> 12 }, 64, 64)
        assertEquals(CalidadFoto.Problema.OSCURA, r.problema)
        assertFalse(r.ok)
    }

    @Test fun fotoSinBordesEsBorrosa() {
        val r = CalidadFoto.evaluar(imagen(64, 64) { x, _ -> 120 + x / 16 }, 64, 64)
        assertEquals(CalidadFoto.Problema.BORROSA, r.problema)
    }

    @Test fun fotoConDetalleEstaBien() {
        val r = CalidadFoto.evaluar(imagen(64, 64) { x, y -> if ((x / 4 + y / 4) % 2 == 0) 40 else 210 }, 64, 64)
        assertTrue(r.ok)
    }

    @Test fun placasMexicanas() {
        assertTrue(Placas.pareceplaca("GTO-123-A"))
        assertTrue(Placas.pareceplaca("ABC 1234"))
        assertFalse(Placas.pareceplaca("CALLE HIDALGO"))
        assertFalse(Placas.pareceplaca("1234"))
    }

    @Test fun textoCanonicoIgualAlDelPuente() {
        // sha256("") conocido: así se verifica que Kotlin y Node firman exactamente lo mismo.
        assertEquals(
            "GET\n/v1/reportes\n2026-11-26T20:00:00Z\ne3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Canonico.texto("get", "/v1/reportes", "2026-11-26T20:00:00Z", ""),
        )
    }

    @Test fun firmaVerificableConLaLlavePublica() {
        val f = FirmadorMemoria()
        val datos = Canonico.texto("POST", "/v1/clasificar", "2026-11-26T20:00:00Z", "{\"a\":1}").toByteArray()
        val firma = Base64.getDecoder().decode(f.firmar(datos))
        val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(f.llavePublica)))
        val v = Signature.getInstance("SHA256withECDSA").apply { initVerify(pub); update(datos) }
        assertTrue(v.verify(firma))
    }

    @Test fun utilidades() {
        assertEquals("4611234567", telefono10("+52 1 461 123 4567"))
        assertEquals("https://www.google.com/maps/search/?api=1&query=20.522200,-100.812200", ligaMaps(20.5222, -100.8122))
        assertEquals("Hidalgo, entre Juárez y Morelos, Col. Zona Centro", domicilio("Hidalgo", "Juárez", "Morelos", "ZONA CENTRO"))
        val a = avancePlazo(Instant.now().minusSeconds(36 * 3600).toString(), 5)
        assertNotNull(a)
        assertEquals(2, a!!.dia)
        assertFalse(a.vencido)
    }

    @Test fun etiquetaDePrivacidadConcuerda() {
        val e = ::etiquetaPrivacidad
        assertEquals("1 rostro difuminado", e(1, 0))
        assertEquals("2 rostros difuminados", e(2, 0))
        assertEquals("1 placa difuminada", e(0, 1))
        assertEquals("3 placas difuminadas", e(0, 3))
        assertEquals("1 rostro y 1 placa difuminados", e(1, 1))
        assertEquals("Revisada: sin rostros ni placas", e(0, 0))
    }
}
