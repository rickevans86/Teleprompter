package dev.telepromptor.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScriptWordMatcherTest {
    @Test
    fun matchesSpokenWordsAcrossStageDirectionsAndPunctuation() {
        val script = "🎬 I don’t [pause] know the answer."
        val tracker = ScriptWordMatcher(script)
        assertEquals(script.indexOf("answer"), tracker.match("I don't know the answer um", 0))
        assertNull(tracker.match("pause", 0))
    }

    @Test
    fun followsRepeatsAndConfidentJumps() {
        val middle = "The intervening portion explained the relevant background. ".repeat(10)
        val script = "We reviewed yesterday's results. ${middle}Please welcome our invited guest."
        val tracker = ScriptWordMatcher(script)
        val end = script.indexOf("guest")
        assertNull(tracker.match("invited guest", 0))
        assertEquals(end, tracker.match("please welcome our invited guest", 0))
        assertEquals(script.indexOf("results"), tracker.match("we reviewed yesterday’s results", end))
    }

    @Test
    fun holdsForOffScriptSpeechAndAmbiguousPhrases() {
        val tracker = ScriptWordMatcher("That is the plan. Another paragraph. That is the plan.")
        assertNull(tracker.match("that is the plan", 0))
        assertNull(tracker.match("something completely different", 0))
    }
}
