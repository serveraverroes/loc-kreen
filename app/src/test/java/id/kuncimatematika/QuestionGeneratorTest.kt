package id.kuncimatematika

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionGeneratorTest {

    /** Evaluator kecil dengan prioritas × ÷ di atas + −, untuk memeriksa teks soal secara independen. */
    private fun eval(text: String): Int {
        val t = text.split(" ")
        val terms = mutableListOf<Int>()
        val ops = mutableListOf<String>()
        var acc = t[0].toInt()
        var i = 1
        while (i < t.size) {
            val op = t[i]; val n = t[i + 1].toInt()
            when (op) {
                "×" -> acc *= n
                "÷" -> { assertEquals("pembagian harus habis: $text", 0, acc % n); acc /= n }
                else -> { terms += acc; ops += op; acc = n }
            }
            i += 2
        }
        terms += acc
        var r = terms[0]
        ops.forEachIndexed { k, op -> r = if (op == "+") r + terms[k + 1] else r - terms[k + 1] }
        return r
    }

    @Test
    fun answersMatchTextAndAreNonNegativeAndFitKeypad() {
        val rnd = Random(42)
        for (level in Level.values()) {
            repeat(20_000) {
                val q = QuestionGenerator.next(level, rnd)
                assertEquals(q.text, eval(q.text), q.answer)
                assertTrue("negatif: $q", q.answer >= 0)
                assertTrue("terlalu panjang: $q", q.answer.toString().length <= 2)
                q.text.split(" ").filterIndexed { i, _ -> i % 2 == 0 }
                    .forEach { assertTrue("angka bukan satu digit: $q", it.toInt() in 1..9) }
            }
        }
    }

    @Test
    fun easyAnswerIsOneDigit() {
        val rnd = Random(7)
        repeat(5_000) {
            val q = QuestionGenerator.next(Level.MUDAH, rnd)
            assertTrue("jawaban bukan satu digit: $q", q.answer in 0..9)
            assertTrue(!q.text.contains("×") && !q.text.contains("÷"))
        }
    }

    @Test
    fun everyLevelProducesVariety() {
        val rnd = Random(1)
        for (level in Level.values()) {
            val distinct = (1..200).map { QuestionGenerator.next(level, rnd).text }.toSet()
            assertTrue("$level hanya ${distinct.size} soal berbeda", distinct.size > 30)
        }
    }
}
