package com.zmr.rent.domain

private val WHITESPACE = Regex("\\s+")

/** Trims and turns each run of spaces, tabs or line breaks into one space: "  Imran   Khan " -> "Imran Khan". */
fun String.collapseSpaces(): String = trim().replace(WHITESPACE, " ")
