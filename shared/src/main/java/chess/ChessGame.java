package chess;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;

/**
 * For a class that can manage a chess game, making moves on a board
 * <p>
 * Note: You can add to this class, but you may not alter
 * signature of the existing methods.
 */
public class ChessGame {
    private TeamColor team;
    private ChessBoard board;
    private ChessMove lastMove;
    private String resign;

    // Castling rights, stored as "lost" flags so that games saved before these fields
    // existed (which deserialize with false) still keep their castling rights.
    private boolean whiteKingSideLost;
    private boolean whiteQueenSideLost;
    private boolean blackKingSideLost;
    private boolean blackQueenSideLost;

    public ChessGame() {
        board = new ChessBoard();
        board.resetBoard();
        team = TeamColor.WHITE;
        lastMove = null;
        resign = null;
    }

    /** Deep-enough copy: the board is copied, pieces are immutable and can be shared. */
    public ChessGame(ChessGame other) {
        this.team = other.team;
        this.board = new ChessBoard(other.board);
        this.lastMove = other.lastMove;
        this.resign = other.resign;
        this.whiteKingSideLost = other.whiteKingSideLost;
        this.whiteQueenSideLost = other.whiteQueenSideLost;
        this.blackKingSideLost = other.blackKingSideLost;
        this.blackQueenSideLost = other.blackQueenSideLost;
    }

    public String getResign() {
        return resign;
    }

    public void setResign(String resign) {
        this.resign = resign;
    }

    /**
     * @return Which team's turn it is
     */
    public TeamColor getTeamTurn() {
        return team;
    }

    /**
     * Set's which teams turn it is
     *
     * @param team the team whose turn it is
     */
    public void setTeamTurn(TeamColor team) {
        this.team = team;
    }

    /**
     * Enum identifying the 2 possible teams in a chess game
     */
    public enum TeamColor {
        WHITE,
        BLACK
    }

    public void setLastMove(ChessMove move) {
        this.lastMove = move;
    }

    public void switchTeam() {
        team = (team == TeamColor.WHITE) ? TeamColor.BLACK : TeamColor.WHITE;
    }

    public boolean currTurn(ChessMove move) {
        ChessPiece piece = board.getPiece(move.getStartPosition());
        return piece != null && piece.getTeamColor() == team;
    }

    public ChessPosition kingPosition(TeamColor currTeam) {
        return findKing(board, currTeam);
    }

    /**
     * Gets a valid moves for a piece at the given location
     *
     * @param startPosition the piece to get valid moves for
     * @return Set of valid moves for requested piece, or null if no piece at
     * startPosition
     */
    public Collection<ChessMove> validMoves(ChessPosition startPosition) {
        ChessPiece piece = board.getPiece(startPosition);
        if (piece == null) {
            return null;
        }

        Collection<ChessMove> candidates = new ArrayList<>(piece.pieceMoves(board, startPosition));
        if (piece.getPieceType() == ChessPiece.PieceType.PAWN) {
            ChessMove enPassant = enPassantMove(startPosition, piece);
            if (enPassant != null) {
                candidates.add(enPassant);
            }
        } else if (piece.getPieceType() == ChessPiece.PieceType.KING) {
            candidates.addAll(castleMoves(startPosition, piece.getTeamColor()));
        }

        // Keep only moves that don't leave this piece's own king in check.
        // Moves are simulated on a copy, so the real board is never touched.
        var valid = new ArrayList<ChessMove>();
        for (ChessMove move : candidates) {
            ChessBoard after = new ChessBoard(board);
            applyMove(after, move);
            if (!isInCheck(after, piece.getTeamColor())) {
                valid.add(move);
            }
        }
        return valid;
    }

    /**
     * Makes a move in a chess game
     *
     * @param move chess move to preform
     * @throws InvalidMoveException if move is invalid
     */
    public void makeMove(ChessMove move) throws InvalidMoveException {
        ChessPiece piece = board.getPiece(move.getStartPosition());
        if (piece == null) {
            throw new InvalidMoveException("No piece at the starting position");
        }
        if (team == null) {
            throw new InvalidMoveException("The game is over");
        }
        if (piece.getTeamColor() != team) {
            throw new InvalidMoveException("It's not your turn!");
        }
        if (!validMoves(move.getStartPosition()).contains(move)) {
            throw new InvalidMoveException("Invalid move: " + move);
        }

        applyMove(board, move);
        updateCastlingRights(move);
        lastMove = move;
        switchTeam();
    }

    /**
     * Determines if the given team is in check
     *
     * @param teamColor which team to check for check
     * @return True if the specified team is in check
     */
    public boolean isInCheck(TeamColor teamColor) {
        return isInCheck(board, teamColor);
    }

    /**
     * Determines if the given team is in checkmate
     *
     * @param teamColor which team to check for checkmate
     * @return True if the specified team is in checkmate
     */
    public boolean isInCheckmate(TeamColor teamColor) {
        return isInCheck(teamColor) && !hasAnyValidMove(teamColor);
    }

    /**
     * Determines if the given team is in stalemate, which here is defined as having
     * no valid moves
     *
     * @param teamColor which team to check for stalemate
     * @return True if the specified team is in stalemate, otherwise false
     */
    public boolean isInStalemate(TeamColor teamColor) {
        return !isInCheck(teamColor) && !hasAnyValidMove(teamColor);
    }

    /**
     * Sets this game's chessboard with a given board
     *
     * @param board the new board to use
     */
    public void setBoard(ChessBoard board) {
        this.board = board;
        // A new position starts with no move history: castling is allowed wherever
        // king and rook stand on their home squares, and no en passant is pending.
        this.lastMove = null;
        whiteKingSideLost = whiteQueenSideLost = blackKingSideLost = blackQueenSideLost = false;
    }

    /**
     * Gets the current chessboard
     *
     * @return the chessboard
     */
    public ChessBoard getBoard() {
        return board;
    }

    // ── Rules helpers ─────────────────────────────────────────────────────

    private boolean hasAnyValidMove(TeamColor teamColor) {
        for (int row = 1; row <= 8; row++) {
            for (int col = 1; col <= 8; col++) {
                ChessPosition pos = new ChessPosition(row, col);
                ChessPiece piece = board.getPiece(pos);
                if (piece != null && piece.getTeamColor() == teamColor && !validMoves(pos).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static ChessPosition findKing(ChessBoard b, TeamColor teamColor) {
        for (int row = 1; row <= 8; row++) {
            for (int col = 1; col <= 8; col++) {
                ChessPosition pos = new ChessPosition(row, col);
                ChessPiece piece = b.getPiece(pos);
                if (piece != null && piece.getTeamColor() == teamColor
                        && piece.getPieceType() == ChessPiece.PieceType.KING) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static boolean isInCheck(ChessBoard b, TeamColor teamColor) {
        ChessPosition king = findKing(b, teamColor);
        return king != null && isAttacked(b, king, teamColor);
    }

    /** True if any piece not on {@code defender}'s team attacks {@code target}. */
    private static boolean isAttacked(ChessBoard b, ChessPosition target, TeamColor defender) {
        for (int row = 1; row <= 8; row++) {
            for (int col = 1; col <= 8; col++) {
                ChessPosition pos = new ChessPosition(row, col);
                ChessPiece piece = b.getPiece(pos);
                if (piece == null || piece.getTeamColor() == defender) {
                    continue;
                }
                if (piece.getPieceType() == ChessPiece.PieceType.PAWN) {
                    // Pawns attack diagonally even onto empty squares, which pieceMoves doesn't list.
                    int dir = piece.getTeamColor() == TeamColor.WHITE ? 1 : -1;
                    if (target.getRow() == row + dir && Math.abs(target.getColumn() - col) == 1) {
                        return true;
                    }
                    continue;
                }
                for (ChessMove move : piece.pieceMoves(b, pos)) {
                    if (move.getEndPosition().equals(target)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Moves the piece on {@code b}, including the side effects of special moves:
     * the rook jump in castling, the captured pawn in en passant, and promotion.
     */
    private static void applyMove(ChessBoard b, ChessMove move) {
        ChessPosition start = move.getStartPosition();
        ChessPosition end = move.getEndPosition();
        ChessPiece piece = b.getPiece(start);

        if (piece.getPieceType() == ChessPiece.PieceType.KING
                && Math.abs(end.getColumn() - start.getColumn()) == 2) {
            boolean kingSide = end.getColumn() > start.getColumn();
            ChessPosition rookFrom = new ChessPosition(start.getRow(), kingSide ? 8 : 1);
            ChessPosition rookTo = new ChessPosition(start.getRow(), kingSide ? 6 : 4);
            b.addPiece(rookTo, b.getPiece(rookFrom));
            b.addPiece(rookFrom, null);
        }

        if (piece.getPieceType() == ChessPiece.PieceType.PAWN
                && start.getColumn() != end.getColumn() && b.getPiece(end) == null) {
            // Diagonal pawn move onto an empty square is en passant.
            b.addPiece(new ChessPosition(start.getRow(), end.getColumn()), null);
        }

        ChessPiece placed = move.getPromotionPiece() == null
                ? piece
                : new ChessPiece(piece.getTeamColor(), move.getPromotionPiece());
        b.addPiece(end, placed);
        b.addPiece(start, null);
    }

    private ChessMove enPassantMove(ChessPosition from, ChessPiece pawn) {
        if (lastMove == null) {
            return null;
        }
        ChessPosition lastEnd = lastMove.getEndPosition();
        ChessPiece moved = board.getPiece(lastEnd);
        boolean wasDoubleStep = moved != null
                && moved.getPieceType() == ChessPiece.PieceType.PAWN
                && moved.getTeamColor() != pawn.getTeamColor()
                && Math.abs(lastEnd.getRow() - lastMove.getStartPosition().getRow()) == 2;
        if (!wasDoubleStep || lastEnd.getRow() != from.getRow()
                || Math.abs(lastEnd.getColumn() - from.getColumn()) != 1) {
            return null;
        }
        int dir = pawn.getTeamColor() == TeamColor.WHITE ? 1 : -1;
        return new ChessMove(from, new ChessPosition(from.getRow() + dir, lastEnd.getColumn()), null);
    }

    private Collection<ChessMove> castleMoves(ChessPosition kingPos, TeamColor color) {
        var moves = new ArrayList<ChessMove>();
        int homeRow = color == TeamColor.WHITE ? 1 : 8;
        if (!kingPos.equals(new ChessPosition(homeRow, 5)) || isInCheck(board, color)) {
            return moves;
        }
        boolean kingSideOk = color == TeamColor.WHITE ? !whiteKingSideLost : !blackKingSideLost;
        boolean queenSideOk = color == TeamColor.WHITE ? !whiteQueenSideLost : !blackQueenSideLost;

        if (kingSideOk && canCastle(color, homeRow, 8, new int[]{6, 7}, 6)) {
            moves.add(new ChessMove(kingPos, new ChessPosition(homeRow, 7), null));
        }
        if (queenSideOk && canCastle(color, homeRow, 1, new int[]{2, 3, 4}, 4)) {
            moves.add(new ChessMove(kingPos, new ChessPosition(homeRow, 3), null));
        }
        // The king's destination square is checked by the normal "leaves king in check" filter.
        return moves;
    }

    private boolean canCastle(TeamColor color, int row, int rookCol, int[] emptyCols, int passCol) {
        ChessPiece rook = board.getPiece(new ChessPosition(row, rookCol));
        if (rook == null || rook.getPieceType() != ChessPiece.PieceType.ROOK || rook.getTeamColor() != color) {
            return false;
        }
        for (int col : emptyCols) {
            if (board.getPiece(new ChessPosition(row, col)) != null) {
                return false;
            }
        }
        // The king may not pass through an attacked square.
        return !isAttacked(board, new ChessPosition(row, passCol), color);
    }

    private void updateCastlingRights(ChessMove move) {
        // Any move from or onto a king/rook home square ends the matching right
        // (covers the king or rook moving, and the rook being captured).
        for (ChessPosition p : new ChessPosition[]{move.getStartPosition(), move.getEndPosition()}) {
            int r = p.getRow(), c = p.getColumn();
            if (r == 1 && (c == 5 || c == 8)) whiteKingSideLost = true;
            if (r == 1 && (c == 5 || c == 1)) whiteQueenSideLost = true;
            if (r == 8 && (c == 5 || c == 8)) blackKingSideLost = true;
            if (r == 8 && (c == 5 || c == 1)) blackQueenSideLost = true;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChessGame chessGame = (ChessGame) o;
        return team == chessGame.team && Objects.equals(board, chessGame.board);
    }

    @Override
    public int hashCode() {
        return Objects.hash(team, board);
    }
}
