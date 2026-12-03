package app.toryu.plumanote.ocr

import android.graphics.Bitmap
import app.toryu.plumanote.logic.TextoDaTela
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * OCR no próprio aparelho com o ML Kit (seção 8.2, camada 2).
 * Os modelos latino e japonês vêm dentro do APK: funciona offline, sem chamada de rede.
 * O OCR pode errar; por isso o texto sempre aparece editável antes de salvar.
 */
object LeitorOcr {
    private val japones: TextRecognizer by lazy { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) }
    private val latino: TextRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Roda os dois reconhecedores e une o resultado. Devolve "" se nada for lido. */
    suspend fun ler(bmp: Bitmap): String {
        val imagem = InputImage.fromBitmap(bmp, 0)
        val ja = reconhecer(japones, imagem)
        val la = reconhecer(latino, imagem)
        return TextoDaTela.unirOcr(ja, la)
    }

    private suspend fun reconhecer(r: TextRecognizer, img: InputImage): String = suspendCancellableCoroutine { cont ->
        r.process(img)
            .addOnSuccessListener { cont.resume(it.text) }
            .addOnFailureListener { cont.resume("") }
    }
}
