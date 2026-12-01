package com.wordtalk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 判分回归用例。这些用例全部来自真机实测过的问题（`What's your name?` 打 `what is your name` 只得 50 分）。
 *
 * 跑法：在 android/ 目录下执行 `./gradlew :app:testDebugUnitTest`
 * 改判分规则后先跑这个，再装到手机上。
 */
class DictationTest {

    private fun check(expected: String, typed: String, hint: Int = 0) =
        Dictation.check(expected, typed, hintCost = hint)

    @Test
    fun `缩略形式三种写法都应满分`() {
        val expected = "What's your name?"
        for (typed in listOf("what is your name", "whats your name", "what's your name", "What is your name?")) {
            val r = check(expected, typed)
            assertEquals("输入<$typed> 应得 100 分", 100, r.score)
            assertTrue("输入<$typed> 应通过", r.passed)
        }
    }

    @Test
    fun `原句写全、用户写缩略也算对`() {
        val r = check("Do not touch it.", "don't touch it")
        assertEquals(100, r.score)
    }

    @Test
    fun `两边都不写撇号也能对上`() {
        assertEquals(100, check("I don't like it.", "i dont like it.").score)
    }

    @Test
    fun `its 是独立单词 不能靠 it is 蒙分`() {
        val r = check("Its color is red.", "it is color is red")
        assertTrue("不能给满分", r.score < 100)
        assertTrue("要提示这是错拼", r.weakWords.isNotEmpty())
    }

    @Test
    fun `漏词不该通过`() {
        val r = check("I like it.", "i like")
        assertFalse(r.passed)
        assertTrue(r.score < 80)
    }

    @Test
    fun `一个字母的笔误算接近 给 80 分`() {
        val r = check("Good morning.", "good moring")
        assertEquals(80, r.score)
        assertTrue(r.passed)
    }

    @Test
    fun `词形错了要扣分`() {
        val r = check("How much is this?", "how much are this")
        assertTrue(r.score < 80)
        assertFalse(r.passed)
    }

    @Test
    fun `少量口语填充词不重罚`() {
        val r = check("I like it.", "i like it very much")
        assertTrue("允许 very much 这类填充", r.passed)
        assertTrue(r.score >= 80)
    }

    @Test
    fun `提示要扣分`() {
        assertEquals(95, check("Good morning.", "good morning", hint = 5).score)
    }

    @Test
    fun `normalize 仍按去撇号的老口径 供提示使用`() {
        assertEquals(listOf("whats", "your", "name"), Dictation.normalize("What's your name?"))
        assertEquals(listOf("how", "much", "is", "this"), Dictation.normalize("How much is this?"))
    }

    @Test
    fun `完美判定`() {
        val ok = check("How much is this?", "How much is this?")
        assertEquals(100, ok.score)
        assertEquals(ok.total, ok.correct)
        assertTrue(ok.perfect)
    }
}
