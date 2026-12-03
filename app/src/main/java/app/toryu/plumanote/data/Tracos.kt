package app.toryu.plumanote.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Um traço desenhado à mão sobre a mídia.
 * Os pontos ficam em coordenadas de 0 a 1 (fração da largura e da altura da imagem),
 * assim o desenho acompanha a imagem em qualquer tamanho de tela ou zoom.
 */
data class Traco(val cor: Int, val espessura: Float, val pontos: List<Pair<Float, Float>>)

/** Lê e grava os traços num arquivo JSON em files/annotations/. */
object Tracos {
    fun paraJson(tracos: List<Traco>): String = JSONArray().apply {
        tracos.forEach { t ->
            put(JSONObject().apply {
                put("c", t.cor); put("w", t.espessura.toDouble())
                put("p", JSONArray().apply { t.pontos.forEach { (x, y) -> put(x.toDouble()); put(y.toDouble()) } })
            })
        }
    }.toString()

    fun deJson(s: String): List<Traco> = try {
        val a = JSONArray(s)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val p = o.getJSONArray("p")
            Traco(o.getInt("c"), o.getDouble("w").toFloat(), (0 until p.length() / 2).map { k -> p.getDouble(2 * k).toFloat() to p.getDouble(2 * k + 1).toFloat() })
        }
    } catch (e: Exception) { emptyList() }

    fun ler(caminho: String?): List<Traco> = caminho?.let { File(it) }?.takeIf { it.exists() }?.let { deJson(it.readText()) } ?: emptyList()
}
