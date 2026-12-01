package com.example.ing_software_abarrotezperez.ai.interpreter

import com.example.ing_software_abarrotezperez.ai.engine.LlmAvailability
import com.example.ing_software_abarrotezperez.ai.engine.LocalLLMEngine
import com.example.ing_software_abarrotezperez.ai.models.AssistantIntent
import com.example.ing_software_abarrotezperez.ai.models.InterpretationResult
import com.example.ing_software_abarrotezperez.ai.models.InterpretationSource
import com.example.ing_software_abarrotezperez.ai.models.QueryParameters
import com.example.ing_software_abarrotezperez.ai.models.TimePeriod
import org.json.JSONObject
import java.time.LocalDate

data class LlmSuggestion(val intent: AssistantIntent, val params: QueryParameters)

object LlmOutputParser {

    private val THINK = Regex("<think>[\\s\\S]*?</think>")
    private val LAST_N_DAYS = Regex("^last_(\\d{1,3})_days$")

    fun parse(raw: String, now: LocalDate): LlmSuggestion? {
        var text = raw.replace(THINK, "").trim()
        if (text.contains("<think>")) return null
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        text = text.substring(start, end + 1)

        val o = try { JSONObject(text) } catch (e: Exception) { return null }
        val name = o.optString("intent").trim().uppercase().replace(' ', '_').replace('-', '_')
        val intent = AssistantIntent.values().firstOrNull { it.name == name } ?: return null
        if (intent == AssistantIntent.UNKNOWN) return null

        val rawBrand = cleanText(o.optString("brand"))
        val rawCategory = cleanText(o.optString("category"))

        val params = QueryParameters(
            limit = intInRange(o, "limit", 1, 50),
            days = intInRange(o, "days", 1, 365),
            threshold = intInRange(o, "threshold", 1, 1000),
            period = period(o.optString("period"), now),
            comparePeriod = period(o.optString("compare_period"), now),
            productQuery = product(o.optString("product")),
            brand = rawBrand?.let { ProductClassifier.detectBrand(TextNormalizer.clean(it)) ?: it },
            category = rawCategory?.let { ProductClassifier.detectCategory(TextNormalizer.clean(it)) ?: it }
        )
        return LlmSuggestion(intent, params)
    }

    private fun intInRange(o: JSONObject, key: String, min: Int, max: Int): Int? {
        if (!o.has(key) || o.isNull(key)) return null
        val v = when (val x = o.opt(key)) {
            is Number -> if (x.toDouble() % 1.0 == 0.0) x.toInt() else null
            is String -> x.trim().toIntOrNull()
            else -> null
        } ?: return null
        return v.takeIf { it in min..max }
    }

    fun period(name: String, now: LocalDate): TimePeriod? = when (val n = name.trim().lowercase()) {
        "today" -> TimePeriod.today(now)
        "yesterday" -> TimePeriod.yesterday(now)
        "this_week" -> TimePeriod.thisWeek(now)
        "last_week" -> TimePeriod.lastWeek(now)
        "this_month" -> TimePeriod.thisMonth(now)
        "last_month" -> TimePeriod.lastMonth(now)
        else -> LAST_N_DAYS.find(n)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..365 }
            ?.let { TimePeriod.lastDays(it, now) }
    }

    private fun product(raw: String): String? {
        val words = TextNormalizer.words(raw).take(6).map { it.take(30) }
        return words.joinToString(" ").ifBlank { null }
    }

    private fun cleanText(raw: String): String? {
        val words = TextNormalizer.words(raw).take(4).map { it.take(30) }
        return words.joinToString(" ").ifBlank { null }
    }
}

class LlmInterpreter(
    private val llm: LocalLLMEngine,
    private val clock: () -> LocalDate = { LocalDate.now() }
) {
    fun availability(): LlmAvailability = llm.availability()

    suspend fun interpret(userText: String, parser: QueryParser): InterpretationResult? {
        if (llm.availability() == LlmAvailability.NOT_INSTALLED) return null
        val question = userText.trim().take(MAX_QUESTION_CHARS)
        if (question.isEmpty()) return null
        val raw = llm.complete(SYSTEM_PROMPT, "$question /no_think", MAX_OUTPUT_TOKENS) ?: return null
        val s = LlmOutputParser.parse(raw, clock()) ?: return null
        return parser.interpretAs(s.intent, question, s.params, InterpretationSource.LLM, 0.6f)
    }

    companion object {
        const val MAX_QUESTION_CHARS = 300
        const val MAX_OUTPUT_TOKENS = 80

        const val SYSTEM_PROMPT = """Clasificas preguntas del dueño de una tienda de abarrotes. Responde SOLO un objeto JSON en una línea, sin explicación.
Intenciones: LOW_STOCK (pocas existencias), OUT_OF_STOCK (agotados), INVENTORY_VALUE (dinero invertido en inventario), RESTOCK_NEEDS (qué comprar o surtir), GROUP_BY_BRAND (clasificar o agrupar por marca), GROUP_BY_CATEGORY (clasificar o agrupar por tipo o categoría), EXPIRING_SOON (próximos a caducar), EXPIRED (ya caducados), TOP_SELLING (más vendidos), LEAST_SELLING (menos vendidos), SALES_TOTAL (cuánto se vendió), SALES_COMPARE (comparar ventas), NO_MOVEMENT (productos sin ventas), LOW_ROTATION (se venden despacio), SHRINKAGE (mermas y pérdidas), SEARCH_PRODUCT (buscar un producto, marca o tipo), STORE_SUMMARY (resumen de la tienda), COBRANZA (fiados: quién te debe), TICKET_PROMEDIO (ticket promedio), HELP (ayuda), UNKNOWN (no es de la tienda).
Campos opcionales: days (número de días), limit (cuántos resultados), period (today, yesterday, this_week, last_week, this_month, last_month, last_7_days, last_30_days), compare_period, product (nombre del producto), brand (marca), category (tipo o categoría).
Ejemplos:
¿qué se me va a echar a perder esta semana? -> {"intent":"EXPIRING_SOON","days":7}
¿cómo me fue ayer en la caja? -> {"intent":"SALES_TOTAL","period":"yesterday"}
clasifica mis productos por marca -> {"intent":"GROUP_BY_BRAND"}
clasifica mis productos por tipo -> {"intent":"GROUP_BY_CATEGORY"}
¿qué refrescos tengo? -> {"intent":"SEARCH_PRODUCT","category":"Refrescos y bebidas"}
¿cuánto cuesta el jabón zote? -> {"intent":"SEARCH_PRODUCT","product":"jabon zote"}
¿quién ganó el partido? -> {"intent":"UNKNOWN"}"""
    }
}