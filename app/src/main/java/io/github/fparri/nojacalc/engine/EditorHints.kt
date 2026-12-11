package io.github.fparri.nojacalc.engine

/** Indici UTF-16 dell'espressione interna; nessun parsing alternativo. */
object EditorHints {
    /** La parentesi prima del cursore ha precedenza su quella dopo. */
    fun parentheses(text: String, cursor: Int): Pair<Int, Int>? {
        if (cursor !in 0..text.length) return null
        val target = listOf(cursor - 1, cursor).firstOrNull { text.getOrNull(it) in listOf('(', ')') } ?: return null
        val stack = mutableListOf<Int>()
        // Le parti di una frazione sono contesti distinti, ma possono essere racchiuse da parentesi.
        val boundaries = mutableListOf<Int>()
        for (i in text.indices) when (text[i]) {
            '{' -> boundaries.add(stack.size)
            '~', '}' -> {
                val base = boundaries.lastOrNull() ?: return null
                while (stack.size > base) stack.removeAt(stack.lastIndex)
                if (text[i] == '}') boundaries.removeAt(boundaries.lastIndex)
            }
            '(' -> stack.add(i)
            ')' -> if (stack.size > (boundaries.lastOrNull() ?: 0)) {
                val left = stack.removeAt(stack.lastIndex)
                if (left == target || i == target) return left to i
            }
        }
        return null
    }
}
