package com.flixvora.core

/**
 * "1 titles" is the kind of copy a user notices. Every count in the UI goes
 * through here so singular and plural stay in step.
 */
object TextPlural {

    fun count(n: Int, singular: String, plural: String = "${singular}s"): String =
        "$n ${if (n == 1) singular else plural}"

    fun count(n: Long, singular: String, plural: String = "${singular}s"): String =
        count(n.toInt(), singular, plural)
}
