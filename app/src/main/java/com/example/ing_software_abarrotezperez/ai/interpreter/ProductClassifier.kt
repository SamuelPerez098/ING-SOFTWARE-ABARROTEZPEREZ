package com.example.ing_software_abarrotezperez.ai.interpreter

data class ProductClassification(
    val brand: String,
    val category: String
)

/**
 * Clasifica productos por Marca y Tipo/Categoría a partir de su nombre (y descripción opcional),
 * sin modificar el esquema SQLite existente.
 */
object ProductClassifier {

    const val UNKNOWN_BRAND = "Sin marca / Genérico"
    const val UNKNOWN_CATEGORY = "Otros"

    private data class RuleEntry(val label: String, val pattern: Regex)

    private fun entry(label: String, vararg aliases: String): RuleEntry {
        val joined = aliases.joinToString("|") { Regex.escape(it) }
        return RuleEntry(label, Regex("\\b(?:$joined)\\b"))
    }

    // ── Diccionario de marcas comunes en tienda de abarrotes ──
    private val BRAND_RULES: List<RuleEntry> = listOf(
        // Bebidas
        entry("Coca-Cola", "coca cola", "cocacola", "coca", "cocas", "fanta", "sprite", "sidral", "mundet", "fresca", "del valle", "ciel", "powerade", "fuze tea"),
        entry("Pepsi", "pepsi", "manzanita sol", "7up", "seven up", "mirinda", "squirt", "gatorade", "epura", "lipton"),
        entry("Jarritos", "jarritos", "jarrito", "red cola", "sangria senorial", "tonicol"),
        entry("Boing / Pascual", "boing", "pascual"),
        entry("Jumex", "jumex", "ades", "v8"),
        entry("Bonafont", "bonafont", "levite"),
        entry("Grupo Modelo", "corona", "modelo", "victoria", "pacifico", "barrilito", "stella artois"),
        entry("Heineken / Cuauhtémoc", "tecate", "indio", "xx lager", "dos equis", "heineken", "carta blanca", "cerveza sol"),
        // Botanas
        entry("Sabritas", "sabritas", "ruffles", "doritos", "cheetos", "fritos", "tostitos", "rancheritos", "paketaxo", "crujitos", "churrumais"),
        entry("Barcel", "barcel", "takis", "chips", "runners", "karamelo", "hot nuts", "big mix", "toreadas"),
        entry("Totis", "totis"),
        entry("Bokados", "bokados"),
        // Panadería y galletas
        entry("Bimbo", "bimbo", "mantecadas", "bimbollos", "medias noches", "rebanadas bimbo"),
        entry("Marinela", "marinela", "gansito", "gansitos", "pinguinos", "chocorroles", "submarinos", "polvorones", "canelitas", "triki trakes", "barritas", "principe", "sponch"),
        entry("Gamesa", "gamesa", "emperador", "marias", "chokis", "mamut", "cremax", "arcoiris", "saladitas", "crackets", "quaker"),
        entry("Tía Rosa", "tia rosa", "tortillinas", "bigotes", "doraditas"),
        entry("Wonder", "wonder", "twinkies"),
        // Lácteos, huevo y embutidos
        entry("Lala", "lala", "nutri leche", "nutrileche"),
        entry("Alpura", "alpura"),
        entry("Santa Clara", "santa clara"),
        entry("Danone", "danone", "activia", "danonino", "oikos"),
        entry("Yoplait", "yoplait", "disfruta"),
        entry("Philadelphia", "philadelphia"),
        entry("NocheBuena", "nochebuena", "noche buena"),
        entry("FUD", "fud"),
        entry("San Rafael", "san rafael"),
        entry("Zwan", "zwan"),
        entry("Chimex", "chimex"),
        entry("Kir", "kir"),
        entry("Bachoco", "bachoco"),
        entry("San Juan", "san juan", "el calvario"),
        // Despensa y enlatados
        entry("La Costeña", "la costena", "costena"),
        entry("Herdez", "herdez", "dona maria", "bufalo", "mccormick"),
        entry("Dolores", "dolores", "mazatun"),
        entry("Tuny", "tuny"),
        entry("Nestlé", "nestle", "nescafe", "carnation", "clavel", "la lechera", "carlos v", "nesquik", "abuelita", "coffee mate"),
        entry("Knorr", "knorr", "maizena", "hellmanns"),
        entry("Maggi", "maggi"),
        entry("Verde Valle", "verde valle", "isadora"),
        entry("Maseca", "maseca", "minsa"),
        entry("La Moderna", "la moderna", "moderna", "italpasta", "barilla"),
        entry("Maruchan", "maruchan", "nissin"),
        entry("Nutrioli", "nutrioli"),
        entry("Capullo", "capullo"),
        entry("1-2-3", "1 2 3", "123"),
        entry("Valentina", "valentina", "botanera", "tamazula", "tajin"),
        entry("Zulka", "zulka"),
        entry("La Fina", "la fina"),
        // Dulces
        entry("Ricolino", "ricolino", "paleta payaso", "panditas", "bubulubu", "kranky", "duvalin", "bocadin"),
        entry("De la Rosa", "de la rosa", "mazapan", "pulparindo", "aciduladito"),
        entry("Vero", "vero", "tarrito", "manita"),
        entry("Lucas", "lucas", "skwinkles", "pelon pelo rico", "pelon"),
        entry("Mondelez", "halls", "trident", "clorets", "bubbaloo", "oreo"),
        // Limpieza e higiene
        entry("Zote", "zote"),
        entry("Roma", "roma"),
        entry("Foca", "foca"),
        entry("Ariel", "ariel"),
        entry("Ace", "ace"),
        entry("Salvo", "salvo"),
        entry("Axion", "axion"),
        entry("Fabuloso", "fabuloso"),
        entry("Pinol", "pinol"),
        entry("Cloralex", "cloralex"),
        entry("Suavitel", "suavitel"),
        entry("Ensueño", "ensueno"),
        entry("Pétalo", "petalo"),
        entry("Regio", "regio"),
        entry("Suavel", "suavel"),
        entry("Kleenex", "kleenex"),
        entry("Colgate", "colgate", "palmolive", "protex", "caprice", "alert"),
        entry("Dove", "dove", "rexona", "axe", "sedal", "ponds", "savile"),
        entry("P&G", "head shoulders", "pantene", "herbal essences", "gillette", "oral b", "pampers", "always"),
        entry("Saba", "saba", "kotex", "kleenbebe", "huggies")
    )

    // ── Diccionario de tipos / categorías ──
    private val CATEGORY_RULES: List<RuleEntry> = listOf(
        entry(
            "Refrescos y bebidas",
            "refresco", "refrescos", "soda", "sodas", "cola", "agua", "aguas", "jugo", "jugos",
            "nectar", "bebida", "bebidas", "energetizante", "suero", "electrolit", "cerveza", "cervezas",
            "coca", "cocas", "pepsi", "fanta", "sprite", "boing", "jumex", "bonafont", "gatorade", "powerade"
        ),
        entry(
            "Botanas y frituras",
            "botana", "botanas", "fritura", "frituras", "papas", "cacahuate", "cacahuates",
            "chicharron", "chicharrones", "nachos", "totopos", "palomitas", "semillas",
            "sabritas", "doritos", "cheetos", "ruffles", "takis", "barcel", "totis"
        ),
        entry(
            "Panadería y galletas",
            "pan", "panes", "panaderia", "galleta", "galletas", "pastelito", "pastelitos",
            "dona", "donas", "mantecada", "mantecadas", "bollo", "bollos", "tortilla", "tortillas",
            "tostada", "tostadas", "barrita", "barritas", "polvoron", "polvorones", "bimbo", "marinela", "gamesa"
        ),
        entry(
            "Lácteos y huevo",
            "lacteo", "lacteos", "leche", "leches", "queso", "quesos", "quesillo", "yogurt", "yogur",
            "crema", "mantequilla", "margarina", "huevo", "huevos", "gelatina", "flan", "lala", "alpura"
        ),
        entry(
            "Embutidos y carnes frías",
            "embutido", "embutidos", "jamon", "salchicha", "salchichas", "chorizo", "tocino",
            "mortadela", "carnes frias", "pechuga", "fud", "zwan", "chimex"
        ),
        entry(
            "Enlatados y conservas",
            "enlatado", "enlatados", "conserva", "conservas", "lata", "latas", "atun", "sardina",
            "jalapenos", "chipotle", "elote", "duraznos", "chicharos", "dolores", "tuny", "la costena", "herdez"
        ),
        entry(
            "Abarrotes y despensa",
            "abarrote", "abarrotes", "despensa", "arroz", "frijol", "frijoles", "azucar", "sal",
            "aceite", "harina", "sopa", "sopas", "pasta", "pastas", "fideo", "espagueti", "cafe",
            "cereal", "cereales", "avena", "mayonesa", "catsup", "mostaza", "salsa", "mole", "consome",
            "pure", "maruchan", "maseca", "nutrioli", "nescafe"
        ),
        entry(
            "Dulces y confitería",
            "dulce", "dulces", "confiteria", "paleta", "paletas", "chocolate", "chocolates",
            "chicle", "chicles", "gomitas", "mazapan", "caramelo", "caramelos", "tamarindo",
            "ricolino", "pulparindo", "gansito", "bubulubu", "duvalin"
        ),
        entry(
            "Limpieza y hogar",
            "limpieza", "hogar", "detergente", "suavizante", "cloro", "limpiador", "aromatizante",
            "papel higienico", "papel", "servilleta", "servilletas", "bolsa", "fibra", "escoba",
            "trapeador", "insecticida", "zote", "roma", "foca", "ariel", "fabuloso", "pinol", "cloralex", "suavitel"
        ),
        entry(
            "Higiene personal",
            "higiene", "personal", "shampoo", "champu", "pasta dental", "cepillo", "desodorante",
            "crema corporal", "rastrillo", "toalla femenina", "panal", "panales", "colgate", "dove", "saba"
        )
    )

    private val ALL_FILTER_TOKENS: Set<String> by lazy {
        (BRAND_RULES + CATEGORY_RULES)
            .flatMap { TextNormalizer.words(it.pattern.pattern) }
            .filter { it.length >= 3 }
            .toSet()
    }

    /** Clasifica un producto a partir de su nombre (y descripción si existe). */
    fun classify(nombre: String, descripcion: String = ""): ProductClassification {
        val clean = TextNormalizer.clean("$nombre $descripcion")
        val brand = BRAND_RULES.firstOrNull { it.pattern.containsMatchIn(clean) }?.label ?: UNKNOWN_BRAND
        val category = CATEGORY_RULES.firstOrNull { it.pattern.containsMatchIn(clean) }?.label ?: UNKNOWN_CATEGORY
        return ProductClassification(brand, category)
    }

    /** Detecta si el usuario mencionó una marca en su pregunta. */
    fun detectBrand(cleanText: String): String? =
        BRAND_RULES.firstOrNull { it.pattern.containsMatchIn(cleanText) }?.label

    /** Detecta si el usuario mencionó un tipo/categoría en su pregunta. */
    fun detectCategory(cleanText: String): String? =
        CATEGORY_RULES.firstOrNull { it.pattern.containsMatchIn(cleanText) }?.label

    /** Verifica si un producto cumple con los filtros opcionales de marca y/o categoría. */
    fun matchesFilter(nombre: String, brandFilter: String?, categoryFilter: String?, descripcion: String = ""): Boolean {
        if (brandFilter == null && categoryFilter == null) return true
        val c = classify(nombre, descripcion)
        val okBrand = brandFilter == null || TextNormalizer.normalize(c.brand) == TextNormalizer.normalize(brandFilter)
        val okCat = categoryFilter == null || TextNormalizer.normalize(c.category) == TextNormalizer.normalize(categoryFilter)
        return okBrand && okCat
    }

    /** Indica si una palabra corresponde a una marca o categoría conocida (para no confundirla con un SKU exacto). */
    fun isBrandOrCategoryWord(word: String): Boolean = word in ALL_FILTER_TOKENS
}