package nl.as8.vibed.supernova.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarsTest {
    private val treble = Curriculum.stage("treble")
    private fun state(vararg boxes: Int) =
        GameState(memory = treble.newNotes.zip(boxes.toList()).associate { (c, b) -> c.id to NoteMemory(box = b) })

    @Test fun nextStarCountsEveryDot() {
        val s = state(2, 2, 2, 1, 1, 0, 0, 0)
        val n = Progress.nextStar(s, treble)
        assertEquals(1, n.star)
        assertEquals(3, n.ready)
        assertEquals(8, n.total)
        assertEquals(8.0 / 16, n.fraction, 1e-9)
        assertEquals(treble.newNotes.drop(5).toSet(), Progress.weakest(s, treble).take(3).toSet())
    }

    @Test fun earnedStarsStayAndSlippedNotesAskForARefresh() {
        var s = Progress.withBestStars(state(4, 4, 4, 4, 4, 4, 4, 4))
        assertEquals(2, Progress.stars(s, treble))
        val slipped = treble.newNotes[3]
        s = s.copy(memory = s.memory + (slipped.id to NoteMemory(box = 1)))
        assertEquals(0, Progress.liveStars(s, treble))
        assertEquals(2, Progress.stars(s, treble))
        assertTrue(Progress.needsRefresh(s, treble, slipped))
        assertFalse(Progress.needsRefresh(s, treble, treble.newNotes[0]))
        // The next star is the third; the slipped note counts as far from it.
        assertEquals(3, Progress.nextStar(s, treble).star)
        assertEquals(s, Codec.decode(Codec.encode(s)))
    }

    @Test fun mixStagesShowTheirLessons() {
        val mix = Curriculum.stage("mix1")
        val n = Progress.nextStar(GameState(stageLessons = mapOf("mix1" to 1)), mix)
        assertEquals(2, n.lessonsNeeded)
        assertEquals(1, n.lessonsDone)
    }

    @Test fun aMistakeDropsOneStarLevel() {
        assertEquals(listOf(0, 1, 1, 2, 2, 4, 5), (0..6).map { NoteMemory.afterMistake(it) })
    }
}
