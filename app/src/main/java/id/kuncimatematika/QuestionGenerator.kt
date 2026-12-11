package id.kuncimatematika

import kotlin.random.Random

enum class Level(val label: String) {
    MUDAH("Mudah"),
    SEDANG("Sedang"),
    SULIT("Sulit"),
}

/** Soal dan jawabannya. Jawaban selalu bilangan bulat ≥ 0, jadi keypad tidak butuh minus atau koma. */
data class Question(val text: String, val answer: Int)

object QuestionGenerator {

    /** Semua angka di soal hanya satu digit (1–9). */
    fun next(level: Level, rnd: Random = Random.Default): Question {
        fun r(a: Int, b: Int) = rnd.nextInt(a, b + 1)

        return when (level) {
            // Jawaban juga satu digit (0–9): cukup satu ketukan.
            Level.MUDAH -> if (rnd.nextBoolean()) {
                val a = r(1, 8); val b = r(1, 9 - a); Question("$a + $b", a + b)
            } else {
                val a = r(1, 9); val b = r(1, a); Question("$a − $b", a - b)
            }
            // Jawaban sampai 18.
            Level.SEDANG -> if (rnd.nextBoolean()) {
                val a = r(1, 9); val b = r(1, 9); Question("$a + $b", a + b)
            } else {
                val a = r(1, 9); val b = r(1, a); Question("$a − $b", a - b)
            }
            // Perkalian satu digit (sampai 81), diselingi tambah.
            Level.SULIT -> if (r(0, 2) > 0) {
                val a = r(2, 9); val b = r(2, 9); Question("$a × $b", a * b)
            } else {
                val a = r(1, 9); val b = r(1, 9); Question("$a + $b", a + b)
            }
        }
    }
}
