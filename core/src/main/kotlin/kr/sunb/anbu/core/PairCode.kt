package kr.sunb.anbu.core

import java.security.SecureRandom

object PairCode {
    // 헷갈리는 글자(0/O, 1/I/L)는 뺐습니다.
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val LENGTH = 8
    private val random = SecureRandom()

    fun generate(): String = buildString { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    /** 사용자가 입력한 코드를 정리(공백·하이픈 제거, 대문자). */
    fun normalize(input: String): String = input.uppercase().filter { it in ALPHABET }

    fun isValid(code: String): Boolean = code.length == LENGTH && code.all { it in ALPHABET }

    fun pretty(code: String): String = if (code.length == LENGTH) code.chunked(4).joinToString("-") else code
}
