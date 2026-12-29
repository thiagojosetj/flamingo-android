package br.com.thiagojose.flamingo.health

import java.io.Reader

/**
 * Reads one logical row at a time. Samsung inserts user comments in some exports,
 * so a line break or comma inside quotes cannot be treated as a row or cell break.
 * Bound the work even for an untrusted stream with no size metadata.
 */
internal class CsvRows(source: Reader) {
    private val reader = source.buffered()
    private var delimiter: Char? = null
    private var readChars = 0
    private var records = 0

    fun next(): List<String>? {
        while (true) {
            val row = readRow() ?: return null
            if (row.any(String::isNotBlank)) {
                require(++records <= MAX_ROWS) { "Há registros demais no arquivo." }
                return row
            }
        }
    }

    private fun readRow(): List<String>? {
        val cells = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var afterQuote = false
        var rowSize = 0
        while (true) {
            val code = reader.read()
            if (code < 0) {
                require(!quoted) { "Campo entre aspas incompleto." }
                if (rowSize == 0) return null
                cells += cell.toString()
                return cells
            }
            require(++readChars <= MAX_CHARS && ++rowSize <= MAX_ROW_CHARS) { "Arquivo ou linha muito grande." }
            val char = code.toChar()
            when {
                readChars == 1 && char == '\uFEFF' -> continue
                quoted && char == '"' -> {
                    quoted = false
                    afterQuote = true
                }
                quoted -> cell.append(char)
                char == '"' && afterQuote -> {
                    cell.append('"')
                    afterQuote = false
                    quoted = true
                }
                char == '"' && cell.isEmpty() -> quoted = true
                char == '\n' || char == '\r' -> {
                    cells += cell.toString()
                    return cells
                }
                char == delimiter || (delimiter == null && (char == ',' || char == ';')) -> {
                    delimiter = char
                    require(cells.size < MAX_COLUMNS - 1) { "Há colunas demais no arquivo." }
                    cells += cell.toString()
                    cell.setLength(0)
                    afterQuote = false
                }
                afterQuote -> require(char.isWhitespace()) { "Delimitador de coluna inválido." }
                char == '"' -> throw IllegalArgumentException("Aspas fora do início do campo.")
                else -> cell.append(char)
            }
        }
    }

    private companion object {
        const val MAX_CHARS = 16 * 1024 * 1024
        const val MAX_ROW_CHARS = 64 * 1024
        const val MAX_COLUMNS = 256
        const val MAX_ROWS = 50_002 // Optional metadata, header and up to 50,000 measurements.
    }
}
