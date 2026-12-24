package com.elsewhere.app.core

private val RELEASE_TAG = Regex(""".*/releases/tag/v(\d{1,6}(?:\.\d{1,6})*)""")

/** GitHub sends "latest release" to an address ending in its tag, such as /releases/tag/v0.5. */
fun versionFromReleaseUrl(url: String?): String? = url?.let(RELEASE_TAG::matchEntire)?.groupValues?.get(1)

/** Compares versions such as 0.10 and 0.9 number by number. */
fun isNewer(version: String, than: String): Boolean {
    val a = version.split('.').map(String::toInt)
    val b = than.split('.').map(String::toInt)
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}
