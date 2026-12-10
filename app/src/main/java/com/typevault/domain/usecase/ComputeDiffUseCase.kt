package com.typevault.domain.usecase

import javax.inject.Inject

enum class DiffOp {
    EQUAL,
    INSERT,
    DELETE
}

data class DiffSegment(
    val op: DiffOp,
    val text: String
)

/**
 * Word-level LCS diff between two text snapshots for Ladder Reveal 2.0 Diff View.
 */
class ComputeDiffUseCase @Inject constructor() {

    operator fun invoke(oldText: String, newText: String): List<DiffSegment> {
        val a = tokenize(oldText)
        val b = tokenize(newText)
        val n = a.size
        val m = b.size

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    1 + dp[i + 1][j + 1]
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val result = mutableListOf<DiffSegment>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    appendSegment(result, DiffOp.EQUAL, a[i])
                    i++; j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    appendSegment(result, DiffOp.DELETE, a[i])
                    i++
                }
                else -> {
                    appendSegment(result, DiffOp.INSERT, b[j])
                    j++
                }
            }
        }
        while (i < n) {
            appendSegment(result, DiffOp.DELETE, a[i++])
        }
        while (j < m) {
            appendSegment(result, DiffOp.INSERT, b[j++])
        }
        return result
    }

    private fun appendSegment(list: MutableList<DiffSegment>, op: DiffOp, token: String) {
        val last = list.lastOrNull()
        if (last != null && last.op == op) {
            list[list.lastIndex] = last.copy(text = last.text + token)
        } else {
            list.add(DiffSegment(op, token))
        }
    }

    private fun tokenize(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        return Regex("\\S+|\\s+").findAll(text).map { it.value }.toList()
    }
}
