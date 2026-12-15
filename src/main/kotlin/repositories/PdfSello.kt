package repositories

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.client.j2se.MatrixToImageWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream

/**
 * Estampa un QR pequeño en la esquina superior izquierda de la página
 * (se respeta la rotación de la página, así que en PDFs escaneados "arriba a la izquierda"
 * es lo que se ve en pantalla). No agrega hojas nuevas.
 */
object PdfSello {

    // Lado del cuadro del QR en puntos (58 pt ≈ 2 cm). Incluye su borde blanco.
    private const val LADO_QR = 58f

    // Distancia a las orillas de la página en puntos (10 pt ≈ 3.5 mm)
    private const val MARGEN = 10f

    // true = solo la primera página; false = todas las páginas
    private const val SOLO_PRIMERA_PAGINA = true

    fun agregarQr(original: ByteArray, urlVerificacion: String, giro: Int = 0): ByteArray {
        try {
            Loader.loadPDF(original).use { doc ->
                if (doc.isEncrypted) {
                    throw IllegalArgumentException("El PDF está protegido; sube una versión sin protección")
                }
                if (doc.numberOfPages == 0) {
                    throw IllegalArgumentException("El PDF no tiene páginas")
                }

                // Matriz mínima (1 píxel por módulo) con 2 módulos de borde blanco
                val hints = mapOf(
                    EncodeHintType.MARGIN to 2,
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
                )
                val matriz = QRCodeWriter().encode(urlVerificacion, BarcodeFormat.QR_CODE, 0, 0, hints)
                val qrBase = escalar(MatrixToImageWriter.toBufferedImage(matriz), 10)

                // Giro elegido por el usuario (0, 90, 180 o 270): se aplica a TODAS las páginas
                // y queda guardado en el archivo. El QR se coloca ya con la página girada.
                if (giro != 0) {
                    for (p in doc.pages) {
                        p.rotation = (((p.rotation + giro) % 360) + 360) % 360
                    }
                }

                val paginas = if (SOLO_PRIMERA_PAGINA) listOf(doc.getPage(0)) else doc.pages.toList()
                val imagenesPorRotacion = mutableMapOf<Int, PDImageXObject>()

                for (pagina in paginas) {
                    val rot = ((pagina.rotation % 360) + 360) % 360
                    val imagen = imagenesPorRotacion.getOrPut(rot) {
                        // Se gira al revés que la página para que se vea derecho al abrirla
                        val vecesHorario = (4 - rot / 90) % 4
                        val img = LosslessFactory.createFromImage(doc, rotarHorario(qrBase, vecesHorario))
                        img.setInterpolate(false) // bordes nítidos
                        img
                    }
                    estampar(doc, pagina, imagen, rot)
                }

                val salida = ByteArrayOutputStream()
                doc.save(salida)
                return salida.toByteArray()
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("No se pudo procesar el PDF (¿está dañado o protegido con contraseña?)")
        }
    }

    private fun estampar(doc: PDDocument, pagina: PDPage, imagen: PDImageXObject, rot: Int) {
        val caja = pagina.cropBox // el área que realmente se ve
        val x0 = caja.lowerLeftX
        val y0 = caja.lowerLeftY
        val w = caja.width
        val h = caja.height

        // Esquina que se VE arriba a la izquierda, según la rotación de la página
        val posicion = when (rot) {
            90 -> Pair(x0 + MARGEN, y0 + MARGEN)
            180 -> Pair(x0 + w - MARGEN - LADO_QR, y0 + MARGEN)
            270 -> Pair(x0 + w - MARGEN - LADO_QR, y0 + h - MARGEN - LADO_QR)
            else -> Pair(x0 + MARGEN, y0 + h - MARGEN - LADO_QR)
        }

        // APPEND + resetContext: no se altera el contenido original (útil en PDFs escaneados)
        PDPageContentStream(doc, pagina, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.drawImage(imagen, posicion.first, posicion.second, LADO_QR, LADO_QR)
        }
    }

    // Amplía la imagen por un factor entero (cada módulo del QR = factor x factor píxeles)
    private fun escalar(origen: BufferedImage, factor: Int): BufferedImage {
        val lado = origen.width * factor
        val destino = BufferedImage(lado, lado, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until lado) {
            for (x in 0 until lado) {
                destino.setRGB(x, y, origen.getRGB(x / factor, y / factor))
            }
        }
        return destino
    }

    // Gira una imagen cuadrada en múltiplos de 90° en sentido horario
    private fun rotarHorario(origen: BufferedImage, veces: Int): BufferedImage {
        var actual = origen
        repeat(veces % 4) {
            val n = actual.width
            val nuevo = BufferedImage(n, n, BufferedImage.TYPE_INT_RGB)
            for (yd in 0 until n) {
                for (xd in 0 until n) {
                    nuevo.setRGB(xd, yd, actual.getRGB(yd, n - 1 - xd))
                }
            }
            actual = nuevo
        }
        return actual
    }
}