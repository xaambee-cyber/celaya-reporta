package mx.celayareporta.app

import android.app.Application
import kotlinx.coroutines.runBlocking
import mx.celayareporta.app.datos.red.ApiCliente
import mx.celayareporta.app.datos.red.Canonico
import mx.celayareporta.app.datos.red.ErrorApi
import mx.celayareporta.app.datos.red.FirmadorMemoria
import mx.celayareporta.app.datos.red.ListaReportes
import mx.celayareporta.app.datos.red.SinConexion
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64

/** El cliente firma cada solicitud y renueva la sesión sola cuando vence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ApiClienteTest {
    private lateinit var srv: MockWebServer
    private val firmador = FirmadorMemoria()

    @Before fun antes() {
        srv = MockWebServer()
        srv.start()
    }

    @After fun despues() = srv.shutdown()

    private fun registro() = MockResponse().setBody("""{"dispositivoId":"d_1","token":"T1","expira":"${Instant.now().plusSeconds(900)}"}""")

    @Test fun registraFirmaYPide() = runBlocking {
        srv.enqueue(registro())
        srv.enqueue(MockResponse().setBody("""{"reportes":[]}"""))
        val api = ApiCliente({ srv.url("/").toString() }, firmador)
        val r = api.get("/v1/reportes", ListaReportes.serializer())
        assertEquals(0, r.reportes.size)

        val alta = srv.takeRequest()
        assertEquals("/v1/dispositivos", alta.path)
        val pedido = srv.takeRequest()
        assertEquals("Bearer T1", pedido.getHeader("Authorization"))
        // La firma corresponde al texto canónico con la llave pública registrada.
        val canonico = Canonico.texto("GET", "/v1/reportes", pedido.getHeader("X-Fecha")!!, "")
        val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(firmador.llavePublica)))
        val v = Signature.getInstance("SHA256withECDSA").apply { initVerify(pub); update(canonico.toByteArray()) }
        assertTrue(v.verify(Base64.getDecoder().decode(pedido.getHeader("X-Firma"))))
    }

    @Test fun renuevaLaSesionSiVencio() = runBlocking {
        srv.enqueue(registro())
        srv.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"codigo":"sesion_vencida","mensaje":"La sesión venció"}}"""))
        srv.enqueue(registro())
        srv.enqueue(MockResponse().setBody("""{"reportes":[]}"""))
        val api = ApiCliente({ srv.url("/").toString() }, firmador)
        api.get("/v1/reportes", ListaReportes.serializer())
        assertEquals(4, srv.requestCount)
    }

    @Test fun errorConMensajeParaElVecino() = runBlocking {
        srv.enqueue(registro())
        srv.enqueue(MockResponse().setResponseCode(422).setBody("""{"error":{"codigo":"fuera_de_celaya","mensaje":"La ubicación está fuera de Celaya."}}"""))
        val api = ApiCliente({ srv.url("/").toString() }, firmador)
        try {
            api.get("/v1/reportes", ListaReportes.serializer())
            fail("debió fallar")
        } catch (e: ErrorApi) {
            assertEquals("fuera_de_celaya", e.codigo)
            assertEquals("La ubicación está fuera de Celaya.", e.message)
        }
    }

    @Test fun sinServidorEsSinConexion() = runBlocking {
        val api = ApiCliente({ "http://127.0.0.1:9" }, firmador)
        try {
            api.get("/v1/reportes", ListaReportes.serializer())
            fail("debió fallar")
        } catch (e: SinConexion) {
            // correcto: la app guarda el reporte para después
        }
    }
}
