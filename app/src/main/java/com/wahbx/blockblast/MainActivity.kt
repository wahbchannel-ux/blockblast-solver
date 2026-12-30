
package com.wahbx.blockblast

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val board = BooleanArray(64)
    private val solutionCells = mutableSetOf<Int>()
    private lateinit var grid: GridLayout
    private lateinit var result: TextView
    private val pieceSpinners = mutableListOf<Spinner>()

    private val shapes = linkedMapOf(
        "Single" to listOf(0 to 0),
        "2 horizontal" to listOf(0 to 0, 0 to 1),
        "2 vertical" to listOf(0 to 0, 1 to 0),
        "3 horizontal" to listOf(0 to 0, 0 to 1, 0 to 2),
        "3 vertical" to listOf(0 to 0, 1 to 0, 2 to 0),
        "4 horizontal" to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
        "4 vertical" to listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0),
        "5 horizontal" to (0..4).map { 0 to it },
        "5 vertical" to (0..4).map { it to 0 },
        "2x2 square" to listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
        "3x3 square" to (0..2).flatMap { r -> (0..2).map { c -> r to c } },
        "L small" to listOf(0 to 0, 1 to 0, 1 to 1),
        "L big" to listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2),
        "T shape" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1),
        "S shape" to listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1),
        "Z shape" to listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2),
        "Plus" to listOf(0 to 1, 1 to 0, 1 to 1, 1 to 2, 2 to 1),
        "Corner 3x3" to listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.parseColor("#0B0614"))
        }
        root.addView(col)
        col.addView(TextView(this).apply {
            text = "Block Blast Solver AI"; textSize = 28f; setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        col.addView(TextView(this).apply {
            text = "Scan screenshot or tap cells, choose 3 pieces, tap Solve."
            setTextColor(Color.parseColor("#C4B5FD")); textSize = 15f
        })

        val scan = Button(this).apply { text = "Scan screenshot" }
        scan.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_PICK).apply { type = "image/*" }, 7)
        }
        col.addView(scan)

        grid = GridLayout(this).apply { columnCount = 8; rowCount = 8 }
        col.addView(grid)
        renderBoard()

        repeat(3) { i ->
            col.addView(TextView(this).apply { text = "Piece ${i + 1}"; setTextColor(Color.WHITE) })
            val sp = Spinner(this)
            sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, shapes.keys.toList())
            pieceSpinners.add(sp); col.addView(sp)
        }

        val solve = Button(this).apply { text = "Solve best moves" }
        solve.setOnClickListener { solve() }
        col.addView(solve)
        val clear = Button(this).apply { text = "Clear board" }
        clear.setOnClickListener { board.fill(false); solutionCells.clear(); renderBoard(); result.text = "" }
        col.addView(clear)

        result = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; setPadding(0, 24, 0, 0) }
        col.addView(result)
        setContentView(root)
    }

    private fun renderBoard() {
        grid.removeAllViews()
        val size = resources.displayMetrics.widthPixels / 9
        for (i in 0 until 64) {
            val b = Button(this).apply {
                layoutParams = GridLayout.LayoutParams().apply { width = size; height = size; setMargins(2, 2, 2, 2) }
                text = if (i in solutionCells) "★" else ""
                setBackgroundColor(when {
                    i in solutionCells -> Color.parseColor("#22C55E")
                    board[i] -> Color.parseColor("#A855F7")
                    else -> Color.parseColor("#241536")
                })
                setOnClickListener { board[i] = !board[i]; solutionCells.clear(); renderBoard() }
            }
            grid.addView(b)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 7 || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return
        scanBitmap(bmp)
    }

    // Estimate board area as the central square, sample each cell centre.
    private fun scanBitmap(bmp: Bitmap) {
        val side = minOf(bmp.width, (bmp.height * 0.62).toInt())
        val left = (bmp.width - side) / 2
        val top = (bmp.height * 0.16).toInt()
        val cell = side / 8
        for (r in 0 until 8) for (c in 0 until 8) {
            val x = (left + c * cell + cell / 2).coerceIn(0, bmp.width - 1)
            val y = (top + r * cell + cell / 2).coerceIn(0, bmp.height - 1)
            val p = bmp.getPixel(x, y)
            val hsv = FloatArray(3); Color.colorToHSV(p, hsv)
            board[r * 8 + c] = hsv[1] > 0.35f && hsv[2] > 0.25f
        }
        solutionCells.clear(); renderBoard()
        result.text = "Scanned. Check cells, fix any wrong tap, choose pieces, then Solve."
    }

    data class Step(val piece: Int, val name: String, val row: Int, val col: Int, val cells: List<Int>, val clears: Int)
    data class Answer(val steps: List<Step>, val score: Int, val finalBoard: BooleanArray)

    private fun placements(b: BooleanArray, shape: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until 8) for (c in 0 until 8) {
            if (shape.all { (dr, dc) -> r + dr in 0..7 && c + dc in 0..7 && !b[(r + dr) * 8 + c + dc] }) out.add(r to c)
        }
        return out
    }

    private fun apply(b: BooleanArray, shape: List<Pair<Int, Int>>, r: Int, c: Int): Pair<BooleanArray, Int> {
        val nb = b.copyOf()
        shape.forEach { (dr, dc) -> nb[(r + dr) * 8 + c + dc] = true }
        val rows = (0 until 8).filter { row -> (0 until 8).all { nb[row * 8 + it] } }
        val cols = (0 until 8).filter { col -> (0 until 8).all { nb[it * 8 + col] } }
        rows.forEach { row -> for (col in 0 until 8) nb[row * 8 + col] = false }
        cols.forEach { col -> for (row in 0 until 8) nb[row * 8 + col] = false }
        return nb to (rows.size + cols.size)
    }

    private fun solve() {
        val names = pieceSpinners.map { it.selectedItem.toString() }
        val pieces = names.map { shapes[it]!! }
        var best: Answer? = null
        fun dfs(b: BooleanArray, remaining: List<Int>, steps: List<Step>, score: Int) {
            if (remaining.isEmpty()) {
                val empty = b.count { !it }
                val total = score + empty * 2
                if (best == null || total > best!!.score) best = Answer(steps, total, b)
                return
            }
            for (idx in remaining) {
                for ((r, c) in placements(b, pieces[idx])) {
                    val (nb, clears) = apply(b, pieces[idx], r, c)
                    val cells = pieces[idx].map { (dr, dc) -> (r + dr) * 8 + c + dc }
                    dfs(nb, remaining - idx, steps + Step(idx, names[idx], r, c, cells, clears), score + clears * 100 + pieces[idx].size)
                }
            }
        }
        dfs(board.copyOf(), listOf(0, 1, 2), emptyList(), 0)
        val ans = best
        if (ans == null) {
            result.text = "No sequence places all 3 pieces. Recheck scanned cells or piece shapes."
            solutionCells.clear(); renderBoard(); return
        }
        solutionCells.clear(); solutionCells.addAll(ans.steps.first().cells); renderBoard()
        result.text = ans.steps.mapIndexed { i, s ->
            "${i + 1}. Piece ${s.piece + 1} (${s.name}) → row ${s.row + 1}, column ${s.col + 1}" +
                if (s.clears > 0) "  • clears ${s.clears} line(s)" else ""
        }.joinToString("\n") + "\n\nGreen ★ cells show move 1. Apply it in game, then solve again."
    }
}
