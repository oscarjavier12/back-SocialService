package repositories

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.client.j2se.MatrixToImageWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import java.io.ByteArrayOutputStream

/**
 * Agrega al FINAL del PDF una hoja "Constancia de registro" con el código QR.
 * Es una hoja nueva: no se encima con el contenido original.
 */
object PdfSello {

    fun agregarHojaDeVerificacion(
        original: ByteArray,
        urlVerificacion: String,
        codigo: String,
        fechaTexto: String
    ): ByteArray {
        try {
            Loader.loadPDF(original).use { doc ->
                if (doc.isEncrypted) {
                    throw IllegalArgumentException("El PDF está protegido; sube una versión sin protección")
                }

                val pagina = PDPage(PDRectangle.LETTER)
                doc.addPage(pagina)
                val ancho = pagina.mediaBox.width

                val hints = mapOf(
                    EncodeHintType.MARGIN to 1,
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
                )
                val matriz = QRCodeWriter().encode(urlVerificacion, BarcodeFormat.QR_CODE, 600, 600, hints)
                val imagenQr = LosslessFactory.createFromImage(doc, MatrixToImageWriter.toBufferedImage(matriz))

                val negrita = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
                val normal = PDType1Font(Standard14Fonts.FontName.HELVETICA)

                PDPageContentStream(doc, pagina).use { cs ->
                    centrado(cs, negrita, 18f, ancho, 700f, "Constancia de registro de documento")
                    centrado(cs, normal, 11f, ancho, 670f, "Sistema SITVOGEST - Instituto Tecnologico del Valle de Oaxaca")

                    val lado = 200f
                    cs.drawImage(imagenQr, (ancho - lado) / 2f, 440f, lado, lado)

                    centrado(cs, negrita, 11f, ancho, 410f, "Codigo de verificacion: $codigo")
                    centrado(cs, normal, 11f, ancho, 392f, "Fecha y hora de registro: $fechaTexto (hora del centro de Mexico)")

                    centrado(cs, normal, 10f, ancho, 350f, "Escanee el codigo QR para comprobar que este documento fue registrado")
                    centrado(cs, normal, 10f, ancho, 336f, "en el sistema y que el archivo no ha sido modificado desde entonces.")
                    centrado(cs, normal, 9f, ancho, 316f, urlVerificacion)

                    centrado(cs, normal, 8f, ancho, 60f, "Esta constancia acredita el registro y la integridad del archivo en el sistema;")
                    centrado(cs, normal, 8f, ancho, 49f, "no sustituye a una firma electronica avanzada.")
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

    private fun centrado(
        cs: PDPageContentStream,
        fuente: PDType1Font,
        tam: Float,
        ancho: Float,
        y: Float,
        texto: String
    ) {
        val w = fuente.getStringWidth(texto) / 1000f * tam
        cs.beginText()
        cs.setFont(fuente, tam)
        cs.newLineAtOffset((ancho - w) / 2f, y)
        cs.showText(texto)
        cs.endText()
    }
}
