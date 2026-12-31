package ru.tima.duelzagadok.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiddleLogicTest {
    @Test
    fun normalizesAnswers() {
        assertEquals("река", RiddleLogic.normalizeAnswer("  РЕКА!! "))
    }

    @Test
    fun matchesAcceptedAnswers() {
        assertTrue(RiddleLogic.isCorrectAnswer("Река", listOf("река", "время")))
        assertTrue(RiddleLogic.isCorrectAnswer("это река", listOf("река")))
        assertFalse(RiddleLogic.isCorrectAnswer("поле", listOf("река")))
    }

    @Test
    fun multiWordAnswersMatch() {
        assertTrue(RiddleLogic.isCorrectAnswer("почтовая марка", listOf("почтовая марка")))
        assertFalse(RiddleLogic.isCorrectAnswer("марка", listOf("почтовая марка")))
    }

    @Test
    fun pickRiddleAvoidsUsedWhenPossible() {
        val picked = RiddleLogic.pickRiddle("easy", listOf(0, 1, 2, 3, 4), 0.99)
        assertEquals(5, picked.index)
    }

    @Test
    fun picksFromAllWhenAllUsed() {
        val picked = RiddleLogic.pickRiddle("easy", (0..5).toList(), 0.0)
        assertEquals(0, picked.index)
    }

    @Test
    fun dataSizeMatchesSource() {
        assertEquals(175, GameData.wordsDict.size)
        assertEquals(4, GameData.wishes.size)
    }
}

class CheckersLogicTest {
    @Test
    fun initialBoardHasTwelvePiecesEach() {
        val b = CheckersLogic.createInitialBoard()
        var w = 0; var bl = 0
        for (r in 0..7) for (c in 0..7) {
            if (b[r][c]?.color == "w") w++
            if (b[r][c]?.color == "b") bl++
        }
        assertEquals(12, w); assertEquals(12, bl)
    }

    @Test
    fun mandatoryCaptureIsEnforced() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[5][1] = CheckersLogic.Piece("w", false)
        b[4][2] = CheckersLogic.Piece("b", false)
        val legal = CheckersLogic.getLegalMovesForColor(b, "w")
        assertTrue(legal.isNotEmpty())
        assertTrue(legal.all { it.captures.isNotEmpty() })
        assertEquals(CheckersLogic.Cell(5, 1), legal[0].from)
        assertEquals(CheckersLogic.Cell(3, 3), legal[0].to)
    }

    @Test
    fun quietMoveOnlyWhenNoCapture() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[5][1] = CheckersLogic.Piece("w", false)
        val legal = CheckersLogic.getLegalMovesForColor(b, "w")
        assertEquals(2, legal.size)
        assertTrue(legal.all { it.captures.isEmpty() })
    }

    @Test
    fun promotionToKingOnLastRow() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[1][0] = CheckersLogic.Piece("w", false)
        val move = CheckersLogic.getLegalMovesForColor(b, "w").first { it.to.r == 0 }
        val res = CheckersLogic.applyMove(b, move, null)
        assertTrue(res.board[0][move.to.c]!!.king)
    }

    @Test
    fun multiJumpLocksPieceForContinuation() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[5][0] = CheckersLogic.Piece("w", false)
        b[4][1] = CheckersLogic.Piece("b", false)
        b[2][1] = CheckersLogic.Piece("b", false)
        val legal = CheckersLogic.getLegalMovesForColor(b, "w")
        // движок обязан выбрать серию взятий целиком: (5,0)->(1,0) через (4,1),(2,1)
        val full = legal.first()
        assertEquals(CheckersLogic.Cell(1, 0), full.to)
        assertEquals(2, full.captures.size)
        val res = CheckersLogic.applyMove(b, full, null)
        assertNull(res.lockedCaptureFrom)
        assertEquals("w", res.board[1][0]?.color)
        assertNull(res.board[4][1])
        assertNull(res.board[2][1])
    }

    @Test
    fun winnerDetectedWhenNoPieces() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[5][1] = CheckersLogic.Piece("w", false)
        val w = CheckersLogic.checkWinner(b, "b")
        assertEquals("w", w?.color)
    }

    @Test
    fun turkishStrikeBlocksKingThroughCapturedPiece() {
        val b = Array(8) { arrayOfNulls<CheckersLogic.Piece>(8) }
        b[4][0] = CheckersLogic.Piece("w", true)   // дамка
        b[3][1] = CheckersLogic.Piece("b", false)
        b[1][3] = CheckersLogic.Piece("b", false)
        // уже сбитая шашка (2,2) останавливает дамку по турецкому удару
        val moves = CheckersLogic.findCapturesForPiece(b, 4, 0, setOf(CheckersLogic.Cell(2, 2)))
        // взятие (3,1) на (2,2) невозможно, так как (2,2) в captured
        assertTrue(moves.isEmpty())
    }
}

class WordsLogicTest {
    @Test
    fun requiredLetterSkipsSoftSign() {
        assertEquals("л", WordsLogic.getRequiredLetter(listOf("столь")))
        assertEquals("а", WordsLogic.getRequiredLetter(listOf("река")))
        assertEquals("", WordsLogic.getRequiredLetter(emptyList()))
    }

    @Test
    fun validatesCorrectWord() {
        assertEquals(WordsLogic.Verdict.OK, WordsLogic.validate("Москва", emptyList()))
        assertEquals(WordsLogic.Verdict.OK, WordsLogic.validate("арбуз", listOf("москва")))
    }

    @Test
    fun rejectsRepeatAndWrongLetterAndGarbage() {
        assertEquals(WordsLogic.Verdict.REPEAT, WordsLogic.validate("Москва", listOf("москва")))
        assertEquals(WordsLogic.Verdict.WRONG_LETTER, WordsLogic.validate("Лиса", listOf("москва")))
        assertEquals(WordsLogic.Verdict.INVALID, WordsLogic.validate("123", listOf("москва")))
        assertEquals(WordsLogic.Verdict.INVALID, WordsLogic.validate("я", listOf("москва")))
    }

    @Test
    fun acceptsCustomWordNotInDictionaryIfValid() {
        assertEquals(WordsLogic.Verdict.OK, WordsLogic.validate("борщ", emptyList()))
    }
}

class TodLogicTest {
    @Test
    fun bottleTargetDistributionThresholds() {
        assertNull(TodLogic.pickBottleTarget(0.95))
        assertEquals(1, TodLogic.pickBottleTarget(0.60))
        assertEquals(0, TodLogic.pickBottleTarget(0.10))
    }

    @Test
    fun rpFormatting() {
        assertEquals("*обнял*", TodLogic.formatRpText("/me обнял"))
        assertTrue(TodLogic.isRpMessage("/me улыбнулся"))
        assertTrue(TodLogic.isRpMessage("*улыбнулся*"))
        assertFalse(TodLogic.isRpMessage("привет"))
        assertEquals("*улыбнулся*", TodLogic.forceRpText("улыбнулся"))
    }
}

class WatchLogicTest {
    @Test
    fun parsesYouTubeVariants() {
        val a = WatchLogic.parseUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertTrue(a is WatchLogic.Media.YouTube && a.id == "dQw4w9WgXcQ")
        val b = WatchLogic.parseUrl("https://youtu.be/dQw4w9WgXcQ")
        assertTrue(b is WatchLogic.Media.YouTube && b.id == "dQw4w9WgXcQ")
        val c = WatchLogic.parseUrl("https://youtube.com/shorts/abcdef12345")
        assertTrue(c is WatchLogic.Media.YouTube && c.id == "abcdef12345")
        val d = WatchLogic.parseUrl("https://m.youtube.com/embed/abcdef12345")
        assertTrue(d is WatchLogic.Media.YouTube && d.id == "abcdef12345")
    }

    @Test
    fun parsesDirectVideo() {
        val v = WatchLogic.parseUrl("https://cdn.example.com/movie.mp4")
        assertTrue(v is WatchLogic.Media.Video)
        val any = WatchLogic.parseUrl("https://cdn.example.com/stream")
        assertTrue(any is WatchLogic.Media.Video)
        assertNull(WatchLogic.parseUrl(""))
        assertNull(WatchLogic.parseUrl("not a url"))
    }

    @Test
    fun mediaKeyDistinguishesVideos() {
        assertEquals("yt:abc", WatchLogic.mediaKey(WatchLogic.Media.YouTube("abc", "u")))
        assertEquals("vid:http://x/1.mp4", WatchLogic.mediaKey(WatchLogic.Media.Video("http://x/1.mp4")))
    }

    @Test
    fun hostNowExtrapolatesWhenPlaying() {
        val t = WatchLogic.hostNow(true, 10.0, 1.0, 1000L, 3000L)
        assertEquals(12.0, t, 0.001)
        assertEquals(10.0, WatchLogic.hostNow(false, 10.0, 1.0, 1000L, 3000L), 0.001)
    }
}
