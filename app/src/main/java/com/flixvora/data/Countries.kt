package com.flixvora.data

/**
 * Country and dialling-code list used by the login form and by the Live TV default region.
 * Both values are normal ISO-3166 alpha-2 / ITU dial codes, so no lookup service is needed.
 */
data class CountryOption(
    val iso: String,
    val dial: String,
    val name: String,
)

object Countries {
    val all: List<CountryOption> = listOf(
        CountryOption("IN", "91", "India"),
        CountryOption("PK", "92", "Pakistan"),
        CountryOption("BD", "880", "Bangladesh"),
        CountryOption("LK", "94", "Sri Lanka"),
        CountryOption("NP", "977", "Nepal"),
        CountryOption("AE", "971", "United Arab Emirates"),
        CountryOption("SA", "966", "Saudi Arabia"),
        CountryOption("ID", "62", "Indonesia"),
        CountryOption("MY", "60", "Malaysia"),
        CountryOption("PH", "63", "Philippines"),
        CountryOption("SG", "65", "Singapore"),
        CountryOption("GB", "44", "United Kingdom"),
        CountryOption("US", "1", "United States"),
        CountryOption("CA", "1", "Canada"),
        CountryOption("AU", "61", "Australia"),
        CountryOption("NG", "234", "Nigeria"),
        CountryOption("KE", "254", "Kenya"),
        CountryOption("ZA", "27", "South Africa"),
        CountryOption("BR", "55", "Brazil"),
        CountryOption("DE", "49", "Germany"),
    )

    fun byIso(iso: String): CountryOption =
        all.firstOrNull { it.iso.equals(iso, ignoreCase = true) } ?: all.first()

    fun byDial(dial: String): CountryOption =
        all.firstOrNull { it.dial == dial } ?: all.first()
}
