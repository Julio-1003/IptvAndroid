package es.julio.iptv.data

import java.util.Locale

/** Código especial para canales internacionales (sin país concreto). */
const val INTERNATIONAL = "INT"

/**
 * Normaliza un país tal como viene en una lista (código ISO, "uk", nombre en inglés…)
 * a un código ISO 3166-1 alfa-2 en mayúsculas, o [INTERNATIONAL].
 * Devuelve null si no se reconoce.
 */
fun normalizeCountry(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val lower = value.lowercase(Locale.ROOT)
    return when {
        lower in INTERNATIONAL_NAMES -> INTERNATIONAL
        value.length == 2 && value.all { it.isLetter() } ->
            if (lower == "uk") "GB" else value.uppercase(Locale.ROOT)
        else -> COUNTRY_NAME_TO_CODE[lower]
    }
}

/** Bandera emoji a partir del código ISO (🇪🇸); 🌐 para internacional. */
fun flagEmoji(code: String): String {
    if (code == INTERNATIONAL) return "🌐"
    if (code.length != 2 || !code.all { it in 'A'..'Z' }) return "🏳️"
    val base = 0x1F1E6 - 'A'.code
    return String(Character.toChars(base + code[0].code)) + String(Character.toChars(base + code[1].code))
}

/** Nombre del país en el idioma indicado (por defecto, el del móvil). */
fun countryDisplayName(code: String, locale: Locale = Locale.getDefault()): String =
    runCatching { Locale.Builder().setRegion(code).build().getDisplayCountry(locale) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() && it != code }
        ?: code

private val INTERNATIONAL_NAMES = setOf("international", "int", "worldwide", "world")

/**
 * Nombres de país usados por iptv-org en index.country.m3u → código ISO.
 * Generado el 9-12-2026 a partir de la lista real (190 países). Los nombres que
 * aparezcan en el futuro y no estén aquí se ignoran (el canal cae al país del tvg-id).
 */
private val COUNTRY_NAME_TO_CODE: Map<String, String> = mapOf(
    "afghanistan" to "AF",
    "albania" to "AL",
    "algeria" to "DZ",
    "andorra" to "AD",
    "angola" to "AO",
    "antigua and barbuda" to "AG",
    "argentina" to "AR",
    "armenia" to "AM",
    "aruba" to "AW",
    "australia" to "AU",
    "austria" to "AT",
    "azerbaijan" to "AZ",
    "bahamas" to "BS",
    "bahrain" to "BH",
    "bangladesh" to "BD",
    "barbados" to "BB",
    "belarus" to "BY",
    "belgium" to "BE",
    "belize" to "BZ",
    "benin" to "BJ",
    "bolivia" to "BO",
    "bonaire" to "BQ",
    "bosnia and herzegovina" to "BA",
    "brazil" to "BR",
    "british virgin islands" to "VG",
    "brunei" to "BN",
    "bulgaria" to "BG",
    "burkina faso" to "BF",
    "burundi" to "BI",
    "cambodia" to "KH",
    "cameroon" to "CM",
    "canada" to "CA",
    "cape verde" to "CV",
    "chad" to "TD",
    "chile" to "CL",
    "china" to "CN",
    "colombia" to "CO",
    "comoros" to "KM",
    "costa rica" to "CR",
    "croatia" to "HR",
    "cuba" to "CU",
    "curacao" to "CW",
    "cyprus" to "CY",
    "czech republic" to "CZ",
    "democratic republic of the congo" to "CD",
    "denmark" to "DK",
    "dominican republic" to "DO",
    "ecuador" to "EC",
    "egypt" to "EG",
    "el salvador" to "SV",
    "equatorial guinea" to "GQ",
    "eritrea" to "ER",
    "estonia" to "EE",
    "ethiopia" to "ET",
    "fiji" to "FJ",
    "finland" to "FI",
    "france" to "FR",
    "french guiana" to "GF",
    "french polynesia" to "PF",
    "gambia" to "GM",
    "georgia" to "GE",
    "germany" to "DE",
    "ghana" to "GH",
    "greece" to "GR",
    "guadeloupe" to "GP",
    "guam" to "GU",
    "guatemala" to "GT",
    "guernsey" to "GG",
    "guinea" to "GN",
    "guyana" to "GY",
    "haiti" to "HT",
    "honduras" to "HN",
    "hong kong" to "HK",
    "hungary" to "HU",
    "iceland" to "IS",
    "india" to "IN",
    "indonesia" to "ID",
    "iran" to "IR",
    "iraq" to "IQ",
    "ireland" to "IE",
    "israel" to "IL",
    "italy" to "IT",
    "ivory coast" to "CI",
    "jamaica" to "JM",
    "japan" to "JP",
    "jordan" to "JO",
    "kazakhstan" to "KZ",
    "kenya" to "KE",
    "kosovo" to "XK",
    "kuwait" to "KW",
    "kyrgyzstan" to "KG",
    "laos" to "LA",
    "latvia" to "LV",
    "lebanon" to "LB",
    "libya" to "LY",
    "liechtenstein" to "LI",
    "lithuania" to "LT",
    "luxembourg" to "LU",
    "macao" to "MO",
    "madagascar" to "MG",
    "malawi" to "MW",
    "malaysia" to "MY",
    "maldives" to "MV",
    "mali" to "ML",
    "malta" to "MT",
    "martinique" to "MQ",
    "mauritania" to "MR",
    "mauritius" to "MU",
    "mexico" to "MX",
    "moldova" to "MD",
    "monaco" to "MC",
    "mongolia" to "MN",
    "montenegro" to "ME",
    "morocco" to "MA",
    "mozambique" to "MZ",
    "myanmar" to "MM",
    "namibia" to "NA",
    "nepal" to "NP",
    "netherlands" to "NL",
    "new caledonia" to "NC",
    "new zealand" to "NZ",
    "nicaragua" to "NI",
    "niger" to "NE",
    "nigeria" to "NG",
    "north korea" to "KP",
    "north macedonia" to "MK",
    "norway" to "NO",
    "oman" to "OM",
    "pakistan" to "PK",
    "palestine" to "PS",
    "panama" to "PA",
    "papua new guinea" to "PG",
    "paraguay" to "PY",
    "peru" to "PE",
    "philippines" to "PH",
    "poland" to "PL",
    "portugal" to "PT",
    "puerto rico" to "PR",
    "qatar" to "QA",
    "republic of the congo" to "CG",
    "reunion" to "RE",
    "romania" to "RO",
    "russia" to "RU",
    "rwanda" to "RW",
    "saint kitts and nevis" to "KN",
    "saint lucia" to "LC",
    "saint vincent and the grenadines" to "VC",
    "samoa" to "WS",
    "san marino" to "SM",
    "saudi arabia" to "SA",
    "senegal" to "SN",
    "serbia" to "RS",
    "sierra leone" to "SL",
    "singapore" to "SG",
    "sint maarten" to "SX",
    "slovakia" to "SK",
    "slovenia" to "SI",
    "somalia" to "SO",
    "south africa" to "ZA",
    "south korea" to "KR",
    "spain" to "ES",
    "sri lanka" to "LK",
    "sudan" to "SD",
    "suriname" to "SR",
    "sweden" to "SE",
    "switzerland" to "CH",
    "syria" to "SY",
    "taiwan" to "TW",
    "tajikistan" to "TJ",
    "tanzania" to "TZ",
    "thailand" to "TH",
    "togo" to "TG",
    "trinidad and tobago" to "TT",
    "tunisia" to "TN",
    "turkiye" to "TR",
    "turkmenistan" to "TM",
    "uganda" to "UG",
    "ukraine" to "UA",
    "united arab emirates" to "AE",
    "united kingdom" to "GB",
    "united states" to "US",
    "uruguay" to "UY",
    "uzbekistan" to "UZ",
    "vatican city" to "VA",
    "venezuela" to "VE",
    "vietnam" to "VN",
    "western sahara" to "EH",
    "yemen" to "YE",
    "zimbabwe" to "ZW",
)
