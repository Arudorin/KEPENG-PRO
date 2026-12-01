package com.arudorin.kepengpro.core.export

/** Escape sesuai RFC 4180: kutip field yang mengandung koma, kutip, CR, atau LF. */
object CsvFormatter {
    fun escape(value: String?): String {
        if (value == null) return ""
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    fun row(vararg values: String?): String =
        values.joinToString(separator = ",", transform = ::escape) + "\r\n"
}
