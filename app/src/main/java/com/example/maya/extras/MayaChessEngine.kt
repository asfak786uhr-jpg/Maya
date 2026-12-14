package com.example.maya.extras

import kotlin.math.abs

enum class PieceColor { WHITE, BLACK }
enum class PieceType(val symbolWhite: String, val symbolBlack: String, val materialValue: Int) {
    PAWN("♙", "♟", 100),
    KNIGHT("♘", "♞", 320),
    BISHOP("♗", "♝", 330),
    ROOK("♖", "♜", 500),
    QUEEN("♕", "♛", 900),
    KING("♔", "♚", 20000)
}

data class ChessPiece(val type: PieceType, val color: PieceColor) {
    fun glyph(): String = if (color == PieceColor.WHITE) type.symbolWhite else type.symbolBlack
}

data class ChessPos(val row: Int, val col: Int) {
    fun inBounds(): Boolean = row in 0..7 && col in 0..7
    fun toAlgebraic(): String = "${'a' + col}${8 - row}"
}

data class ChessMove(
    val from: ChessPos,
    val to: ChessPos,
    val captured: ChessPiece? = null,
    val promotedToQueen: Boolean = false
) {
    fun notation(): String = "${from.toAlgebraic()}→${to.toAlgebraic()}" +
        (if (captured != null) "x" else "") +
        (if (promotedToQueen) "=Q" else "")
}

data class ChessBoardState(
    val squares: List<List<ChessPiece?>>,
    val turn: PieceColor = PieceColor.WHITE,
    val moveHistory: List<String> = emptyList(),
    val statusText: String = "Aapki chaal (White) — koi bhi mohra chuniye!",
    val isGameOver: Boolean = false
)

object MayaChessEngine {

    fun initialBoard(): ChessBoardState {
        val grid = MutableList(8) { MutableList<ChessPiece?>(8) { null } }
        val backRank = listOf(
            PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
            PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        )
        for (c in 0..7) {
            grid[0][c] = ChessPiece(backRank[c], PieceColor.BLACK)
            grid[1][c] = ChessPiece(PieceType.PAWN, PieceColor.BLACK)
            grid[6][c] = ChessPiece(PieceType.PAWN, PieceColor.WHITE)
            grid[7][c] = ChessPiece(backRank[c], PieceColor.WHITE)
        }
        return ChessBoardState(squares = grid.map { it.toList() })
    }

    fun legalMovesForSquare(board: List<List<ChessPiece?>>, pos: ChessPos, turn: PieceColor): List<ChessMove> {
        val piece = board[pos.row][pos.col] ?: return emptyList()
        if (piece.color != turn) return emptyList()
        return pseudoMoves(board, pos, piece).filter { move ->
            val next = applyMoveRaw(board, move)
            !isKingInCheck(next, turn)
        }
    }

    fun allLegalMoves(board: List<List<ChessPiece?>>, color: PieceColor): List<ChessMove> {
        val all = mutableListOf<ChessMove>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c]
                if (p != null && p.color == color) {
                    all += legalMovesForSquare(board, ChessPos(r, c), color)
                }
            }
        }
        return all
    }

    fun applyUserMove(state: ChessBoardState, move: ChessMove): ChessBoardState {
        val nextBoard = applyMoveRaw(state.squares, move)
        val nextTurn = if (state.turn == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
        val nextMoves = allLegalMoves(nextBoard, nextTurn)
        val inCheck = isKingInCheck(nextBoard, nextTurn)
        val (status, gameOver) = when {
            nextMoves.isEmpty() && inCheck ->
                (if (nextTurn == PieceColor.BLACK) "Checkmate! Aap jeet gaye!" else "Checkmate! Maya jeet gayi!") to true
            nextMoves.isEmpty() -> "Stalemate — Match Draw!" to true
            inCheck -> (if (nextTurn == PieceColor.BLACK) "Check! Maya soch rahi hai..." else "Check! Apna Raja bachaiye.") to false
            else -> (if (nextTurn == PieceColor.BLACK) "Maya apni chaal soch rahi hai..." else "Aapki chaal (White).") to false
        }
        return state.copy(
            squares = nextBoard,
            turn = nextTurn,
            moveHistory = state.moveHistory + move.notation(),
            statusText = status,
            isGameOver = gameOver
        )
    }

    /** Computes Maya's best Black move using 2-ply minimax + center control heuristic. */
    fun computeMayaBestMove(state: ChessBoardState): ChessMove? {
        val moves = allLegalMoves(state.squares, PieceColor.BLACK)
        if (moves.isEmpty()) return null

        var bestMove = moves.first()
        var bestScore = Int.MIN_VALUE

        for (move in moves) {
            val afterBlack = applyMoveRaw(state.squares, move)
            val whiteReplies = allLegalMoves(afterBlack, PieceColor.WHITE)
            val score = if (whiteReplies.isEmpty()) {
                if (isKingInCheck(afterBlack, PieceColor.WHITE)) 100_000 else 0
            } else {
                var worstForBlack = Int.MAX_VALUE
                for (reply in whiteReplies) {
                    val afterWhite = applyMoveRaw(afterBlack, reply)
                    val eval = evaluateForBlack(afterWhite)
                    if (eval < worstForBlack) worstForBlack = eval
                }
                worstForBlack
            }
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
        }
        return bestMove
    }

    fun parseAlgebraicMove(input: String, state: ChessBoardState): ChessMove? {
        val match = Regex("([a-h][1-8])\\s*(?:to|->|-)?\\s*([a-h][1-8])", RegexOption.IGNORE_CASE).find(input)
            ?: return null
        val fromStr = match.groupValues[1].lowercase()
        val toStr = match.groupValues[2].lowercase()
        val from = ChessPos(8 - (fromStr[1] - '0'), fromStr[0] - 'a')
        val to = ChessPos(8 - (toStr[1] - '0'), toStr[0] - 'a')
        return legalMovesForSquare(state.squares, from, state.turn).firstOrNull { it.to == to }
    }

    private fun evaluateForBlack(board: List<List<ChessPiece?>>): Int {
        var score = 0
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c] ?: continue
                val centerBonus = (4 - abs(3.5 - r).toInt()) * 6 + (4 - abs(3.5 - c).toInt()) * 6
                val valTotal = p.type.materialValue + centerBonus
                score += if (p.color == PieceColor.BLACK) valTotal else -valTotal
            }
        }
        return score
    }

    private fun applyMoveRaw(board: List<List<ChessPiece?>>, move: ChessMove): List<List<ChessPiece?>> {
        val copy = board.map { it.toMutableList() }
        val moving = copy[move.from.row][move.from.col]
        copy[move.from.row][move.from.col] = null
        copy[move.to.row][move.to.col] = if (move.promotedToQueen && moving != null) {
            ChessPiece(PieceType.QUEEN, moving.color)
        } else moving
        return copy.map { it.toList() }
    }

    private fun isKingInCheck(board: List<List<ChessPiece?>>, kingColor: PieceColor): Boolean {
        var kingPos: ChessPos? = null
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c]
                if (p?.type == PieceType.KING && p.color == kingColor) {
                    kingPos = ChessPos(r, c)
                    break
                }
            }
        }
        val kp = kingPos ?: return true
        val enemy = if (kingColor == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c]
                if (p != null && p.color == enemy) {
                    if (pseudoMoves(board, ChessPos(r, c), p).any { it.to == kp }) return true
                }
            }
        }
        return false
    }

    private fun pseudoMoves(board: List<List<ChessPiece?>>, pos: ChessPos, piece: ChessPiece): List<ChessMove> {
        val out = mutableListOf<ChessMove>()
        when (piece.type) {
            PieceType.PAWN -> {
                val dir = if (piece.color == PieceColor.WHITE) -1 else 1
                val startRow = if (piece.color == PieceColor.WHITE) 6 else 1
                val promoRow = if (piece.color == PieceColor.WHITE) 0 else 7
                val one = ChessPos(pos.row + dir, pos.col)
                if (one.inBounds() && board[one.row][one.col] == null) {
                    out += ChessMove(pos, one, promotedToQueen = one.row == promoRow)
                    val two = ChessPos(pos.row + 2 * dir, pos.col)
                    if (pos.row == startRow && two.inBounds() && board[two.row][two.col] == null) {
                        out += ChessMove(pos, two)
                    }
                }
                for (dc in listOf(-1, 1)) {
                    val diag = ChessPos(pos.row + dir, pos.col + dc)
                    if (diag.inBounds()) {
                        val target = board[diag.row][diag.col]
                        if (target != null && target.color != piece.color) {
                            out += ChessMove(pos, diag, captured = target, promotedToQueen = diag.row == promoRow)
                        }
                    }
                }
            }
            PieceType.KNIGHT -> {
                val deltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                for ((dr, dc) in deltas) {
                    val dst = ChessPos(pos.row + dr, pos.col + dc)
                    if (dst.inBounds()) {
                        val target = board[dst.row][dst.col]
                        if (target == null || target.color != piece.color) {
                            out += ChessMove(pos, dst, captured = target)
                        }
                    }
                }
            }
            PieceType.BISHOP -> addSliding(board, pos, piece, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), out)
            PieceType.ROOK -> addSliding(board, pos, piece, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), out)
            PieceType.QUEEN -> addSliding(
                board, pos, piece,
                listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
                out
            )
            PieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val dst = ChessPos(pos.row + dr, pos.col + dc)
                        if (dst.inBounds()) {
                            val target = board[dst.row][dst.col]
                            if (target == null || target.color != piece.color) {
                                out += ChessMove(pos, dst, captured = target)
                            }
                        }
                    }
                }
            }
        }
        return out
    }

    private fun addSliding(
        board: List<List<ChessPiece?>>,
        pos: ChessPos,
        piece: ChessPiece,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<ChessMove>
    ) {
        for ((dr, dc) in dirs) {
            var r = pos.row + dr
            var c = pos.col + dc
            while (r in 0..7 && c in 0..7) {
                val target = board[r][c]
                if (target == null) {
                    out += ChessMove(pos, ChessPos(r, c))
                } else {
                    if (target.color != piece.color) {
                        out += ChessMove(pos, ChessPos(r, c), captured = target)
                    }
                    break
                }
                r += dr
                c += dc
            }
        }
    }
}
