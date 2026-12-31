package ru.tima.duelzagadok.game

/** Платформенно-независимая логика русских шашек с турецким ударом (порт из v5_4_13.html). */
typealias CheckersBoard = Array<Array<CheckersLogic.Piece?>>

object CheckersLogic {
    data class Piece(val color: String, val king: Boolean)
    data class Cell(val r: Int, val c: Int)
    data class Move(
        val from: Cell,
        val to: Cell,
        val captures: List<Cell>,
        val promoted: Boolean = false
    )

    fun createInitialBoard(): CheckersBoard {
        val board = Array(8) { arrayOfNulls<Piece>(8) }
        for (r in 0..2) for (c in 0..7) {
            if ((r + c) % 2 == 1) board[r][c] = Piece("b", false)
        }
        for (r in 5..7) for (c in 0..7) {
            if ((r + c) % 2 == 1) board[r][c] = Piece("w", false)
        }
        return board
    }

    fun cloneBoard(board: CheckersBoard): CheckersBoard = Array(8) { r -> Array(8) { c -> board[r][c]?.copy() } }

    private fun inBounds(r: Int, c: Int) = r in 0..7 && c in 0..7

    private val dirs = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)

    fun findCapturesForPiece(board: CheckersBoard, r: Int, c: Int, captured: Set<Cell> = emptySet()): List<Move> {
        val piece = board[r][c] ?: return emptyList()
        val color = piece.color
        val enemy = if (color == "w") "b" else "w"
        val results = mutableListOf<Move>()

        if (!piece.king) {
            for ((dr, dc) in dirs) {
                val mr = r + dr; val mc = c + dc
                val lr = r + 2 * dr; val lc = c + 2 * dc
                if (!inBounds(lr, lc)) continue
                val mid = Cell(mr, mc)
                if (mid in captured) continue
                val midPiece = board[mr][mc]
                if (midPiece != null && midPiece.color == enemy && board[lr][lc] == null) {
                    val nextCap = captured + mid
                    val promo = (color == "w" && lr == 0) || (color == "b" && lr == 7)
                    val nextBoard = cloneBoard(board)
                    nextBoard[r][c] = null
                    nextBoard[lr][lc] = Piece(color, piece.king || promo)
                    val sub = findCapturesForPiece(nextBoard, lr, lc, nextCap)
                    if (sub.isNotEmpty()) {
                        for (s in sub) results.add(Move(Cell(r, c), s.to, listOf(mid) + s.captures, promo || s.promoted))
                    } else {
                        results.add(Move(Cell(r, c), Cell(lr, lc), listOf(mid), promo))
                    }
                }
            }
        } else {
            for ((dr, dc) in dirs) {
                var rr = r + dr; var cc = c + dc
                var foundEnemy: Cell? = null
                while (inBounds(rr, cc)) {
                    val key = Cell(rr, cc)
                    if (key in captured) break // турецкий удар: сбитая шашка останавливает дамку
                    val cell = board[rr][cc]
                    if (cell != null) {
                        if (cell.color == color) break
                        if (foundEnemy != null) break
                        foundEnemy = key
                    } else if (foundEnemy != null) {
                        val er = foundEnemy
                        val nextCap = captured + er
                        val nextBoard = cloneBoard(board)
                        nextBoard[r][c] = null
                        nextBoard[rr][cc] = Piece(color, true)
                        val sub = findCapturesForPiece(nextBoard, rr, cc, nextCap)
                        if (sub.isNotEmpty()) {
                            for (s in sub) results.add(Move(Cell(r, c), s.to, listOf(er) + s.captures, true))
                        } else {
                            results.add(Move(Cell(r, c), Cell(rr, cc), listOf(er), true))
                        }
                    }
                    rr += dr; cc += dc
                }
            }
        }
        return results
    }

    fun getAllCaptureMoves(board: CheckersBoard, color: String): List<Move> {
        val moves = mutableListOf<Move>()
        for (r in 0..7) for (c in 0..7) {
            if (board[r][c]?.color == color) moves.addAll(findCapturesForPiece(board, r, c))
        }
        return moves
    }

    fun getQuietMovesForPiece(board: CheckersBoard, r: Int, c: Int): List<Move> {
        val piece = board[r][c] ?: return emptyList()
        val moves = mutableListOf<Move>()
        if (!piece.king) {
            val forward = if (piece.color == "w") -1 else 1
            for (dc in listOf(-1, 1)) {
                val nr = r + forward; val nc = c + dc
                if (inBounds(nr, nc) && board[nr][nc] == null) {
                    moves.add(Move(Cell(r, c), Cell(nr, nc), emptyList()))
                }
            }
        } else {
            for ((dr, dc) in dirs) {
                var nr = r + dr; var nc = c + dc
                while (inBounds(nr, nc) && board[nr][nc] == null) {
                    moves.add(Move(Cell(r, c), Cell(nr, nc), emptyList()))
                    nr += dr; nc += dc
                }
            }
        }
        return moves
    }

    fun getLegalMovesForColor(board: CheckersBoard, color: String, lockedFrom: Cell? = null): List<Move> {
        if (lockedFrom != null) return findCapturesForPiece(board, lockedFrom.r, lockedFrom.c)
        val caps = getAllCaptureMoves(board, color)
        if (caps.isNotEmpty()) return caps
        val quiet = mutableListOf<Move>()
        for (r in 0..7) for (c in 0..7) {
            if (board[r][c]?.color == color) quiet.addAll(getQuietMovesForPiece(board, r, c))
        }
        return quiet
    }

    /** Применяет ход и возвращает (новую доску, следующее продолжение взятия или null). */
    fun applyMove(
        board: CheckersBoard,
        move: Move,
        lockedCapture: Cell?
    ): ApplyResult {
        val piece = board[move.from.r][move.from.c] ?: return ApplyResult(board, 0, 0, null)
        val nb = cloneBoard(board)
        var capW = 0; var capB = 0
        nb[move.from.r][move.from.c] = null
        for (cap in move.captures) {
            val cp = nb[cap.r][cap.c]
            if (cp != null) {
                if (cp.color == "w") capW++ else capB++
                nb[cap.r][cap.c] = null
            }
        }
        val promoted = (piece.color == "w" && move.to.r == 0) || (piece.color == "b" && move.to.r == 7)
        nb[move.to.r][move.to.c] = Piece(piece.color, piece.king || promoted)
        val nextCaps = if (move.captures.isNotEmpty()) {
            findCapturesForPiece(nb, move.to.r, move.to.c)
        } else emptyList()
        val locked = if (nextCaps.isNotEmpty()) move.to else null
        return ApplyResult(nb, capW, capB, locked)
    }

    data class ApplyResult(
        val board: CheckersBoard,
        val capturedWhite: Int,
        val capturedBlack: Int,
        val lockedCaptureFrom: Cell?
    )

    /** Проверка окончания партии после смены хода. Возвращает победителя или null. */
    fun checkWinner(board: CheckersBoard, turn: String): Winner? {
        var wCount = 0; var bCount = 0
        for (r in 0..7) for (c in 0..7) {
            if (board[r][c]?.color == "w") wCount++
            if (board[r][c]?.color == "b") bCount++
        }
        val oppMoves = getLegalMovesForColor(board, turn, null)
        if (wCount == 0 || (oppMoves.isEmpty() && turn == "w")) {
            return Winner("b", "Победа Чёрных (нет ходов или шашек у Белых).")
        }
        if (bCount == 0 || (oppMoves.isEmpty() && turn == "b")) {
            return Winner("w", "Победа Белых (нет ходов или шашек у Чёрных).")
        }
        return null
    }

    data class Winner(val color: String, val reason: String)
}
