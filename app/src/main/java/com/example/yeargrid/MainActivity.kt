package com.example.yeargrid

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.*
import android.view.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.min

class MainActivity : Activity() {

    private lateinit var grid: YearGrid
    private val prefs by lazy {
        getSharedPreferences("year_grid", MODE_PRIVATE)
    }

    private val csvUrl =
        "https://huggingface.co/datasets/huayreview/thai-lottery-results/resolve/main/thai-lottery-results.csv"

    private val colors = intArrayOf(
        Color.WHITE, Color.RED, Color.BLUE, Color.GREEN,
        Color.YELLOW, Color.CYAN, Color.MAGENTA,
        Color.LTGRAY, Color.BLACK
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 5, 5, 5)
        }

        root.addView(TextView(this).apply {
            text = "YEAR GRID TABLE 1967 - 2100"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(5, 10, 5, 10)
        })

        val bar1 = LinearLayout(this)

        fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
            parent.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, 48, 1f))
        }

        addButton(bar1, "စာရေး") { grid.drawMode = false }
        addButton(bar1, "မျဉ်းဆွဲ") { grid.drawMode = true }
        addButton(bar1, "အရောင်") {
            chooseColor { grid.drawColor = it }
        }
        root.addView(bar1)

        val bar2 = LinearLayout(this)
        addButton(bar2, "ချုံ့ −") { grid.zoom(0.8f) }
        addButton(bar2, "ချဲ့ +") { grid.zoom(1.25f) }
        addButton(bar2, "အံဝင်") { grid.fit() }
        addButton(bar2, "Save") { saveDialog() }
        root.addView(bar2)

        root.addView(Button(this).apply {
            text = "ထိုင်းထီ ၃ လုံးမှတ်တမ်း ထည့်ရန် (၂၀၁၀–၂၀၂၆)"
            setOnClickListener { confirmImportLotteryResults() }
        })

        grid = YearGrid(this) { row, col ->
            editCell(row, col)
        }

        root.addView(
            grid,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        root.addView(Button(this).apply {
            text = "သိမ်းထားသော Page များ"
            setOnClickListener { showPages() }
        })

        setContentView(root)
        loadPage("My Page")
    }

    private fun chooseColor(done: (Int) -> Unit) {
        val names = arrayOf(
            "အဖြူ", "အနီ", "အပြာ", "အစိမ်း",
            "အဝါ", "စိမ်းပြာ", "ခရမ်း", "မီးခိုး", "အနက်"
        )

        AlertDialog.Builder(this)
            .setTitle("အရောင်ရွေးပါ")
            .setItems(names) { _, which -> done(colors[which]) }
            .show()
    }

    private fun editCell(row: Int, col: Int) {
        val key = "$row,$col"
        val input = EditText(this).apply {
            setText(grid.cells[key] ?: "")
            hint = "စာသား သို့မဟုတ် ဂဏန်း"
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 10, 20, 10)
            addView(input)
            addView(Button(this@MainActivity).apply {
                text = "အကွက်အရောင်ပြောင်းရန်"
                setOnClickListener {
                    chooseColor {
                        grid.cellColors[key] = it
                        grid.invalidate()
                    }
                }
            })
        }

        AlertDialog.Builder(this)
            .setTitle("အတန်း ${row + 1} / ${1967 + col}")
            .setView(box)
            .setPositiveButton("သိမ်း") { _, _ ->
                grid.cells[key] = input.text.toString()
                grid.invalidate()
            }
            .setNegativeButton("ပယ်ဖျက်", null)
            .show()
    }

    private fun confirmImportLotteryResults() {
        AlertDialog.Builder(this)
            .setTitle("၃ လုံးချဲမှတ်တမ်း ထည့်မည်")
            .setMessage(
                "၂၀၁၀ မှ ၂၀၂၆ ခုနှစ် နိုဝင်ဘာ ၁၆ ရက်အထိ " +
                "ထိုင်းထီ၏ 'နောက်ဆုံး ၃ လုံးဆု' မှတ်တမ်းကို အင်တာနက်မှ ရယူပြီး " +
                "သက်ဆိုင်ရာနှစ်၏ အကြိမ် ၁ မှ ၂၄ အထိ အကွက်များထဲ ထည့်ပါမည်။\n\n" +
                "၂၀၁၀–၂၀၂၆ ခုနှစ်အတွင်းရှိ အဲဒီအကွက်များတွင် ရှိပြီးသားစာသားများကို အစားထိုးပါမည်။ " +
                "ဆက်လုပ်မလား?"
            )
            .setPositiveButton("ထည့်မည်") { _, _ -> importLotteryResults() }
            .setNegativeButton("မလုပ်တော့", null)
            .show()
    }

    private fun importLotteryResults() {
        Toast.makeText(this, "မှတ်တမ်းရယူနေသည်။ ခဏစောင့်ပါ…", Toast.LENGTH_LONG).show()

        Thread {
            try {
                val connection = (URL(csvUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "YearGridTable-Android")
                }

                val csv = BufferedReader(
                    InputStreamReader(connection.inputStream, Charsets.UTF_8)
                ).use { it.readText() }
                connection.disconnect()

                val records = parseCsv(csv)
                if (records.isEmpty()) throw Exception("CSV ဖိုင်ထဲမှာ အချက်အလက်မရှိပါ")

                val header = records.first()
                val dateIndex = header.indexOf("draw_date")
                val numberIndex = header.indexOf("last_three_digits")

                if (dateIndex < 0 || numberIndex < 0) {
                    throw Exception("လိုအပ်တဲ့ CSV ကော်လံ မတွေ့ပါ")
                }

                val yearCounts = mutableMapOf<Int, Int>()
                val imported = mutableMapOf<String, String>()

                for (record in records.drop(1)) {
                    if (record.size <= maxOf(dateIndex, numberIndex)) continue

                    val date = record[dateIndex]
                    val year = date.take(4).toIntOrNull() ?: continue
                    if (year !in 2010..2026) continue

                    val row = yearCounts.getOrDefault(year, 0)
                    if (row >= YearGrid.ROWS) continue

                    val numbers = record[numberIndex].trim()
                    if (numbers.isNotEmpty()) {
                        val col = year - 1967
                        // Keep all winning 3-digit numbers, including leading zeroes.
                        imported["$row,$col"] = numbers.split(";")
                            .joinToString(" / ") { it.trim() }
                    }
                    yearCounts[year] = row + 1
                }

                runOnUiThread {
                    if (imported.isEmpty()) {
                        Toast.makeText(
                            this,
                            "ထည့်ရန် မှတ်တမ်းမတွေ့ပါ",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        // Replace only the imported historical result cells.
                        for (year in 2010..2026) {
                            val col = year - 1967
                            for (row in 0 until YearGrid.ROWS) {
                                grid.cells.remove("$row,$col")
                            }
                        }
                        grid.cells.putAll(imported)
                        grid.invalidate()
                        savePage("My Page")
                        savePage("Auto Save")

                        Toast.makeText(
                            this,
                            "ထည့်သွင်းပြီးပါပြီ — ${imported.size} ကြိမ်စာ",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(
                        this,
                        "မှတ်တမ်းရယူမရပါ။ Internet စစ်ပြီး ထပ်စမ်းပါ။ (${e.message})",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    // CSV reader supports quoted fields and commas inside quoted text.
    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' && inQuotes && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    row.add(field.toString())
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString())
                    field.setLength(0)
                    if (row.any { it.isNotEmpty() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }

        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }

    private fun saveDialog() {
        val input = EditText(this).apply { hint = "Page အမည်" }

        AlertDialog.Builder(this)
            .setTitle("Page သိမ်းမည်")
            .setView(input)
            .setPositiveButton("သိမ်း") { _, _ ->
                val name = input.text.toString().ifBlank { "My Page" }
                savePage(name)
                Toast.makeText(this, "Page သိမ်းပြီးပါပြီ", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("မလုပ်တော့", null)
            .show()
    }

    private fun savePage(name: String) {
        val obj = JSONObject()
        val cells = JSONObject()
        grid.cells.forEach { (k, v) -> cells.put(k, v) }

        val cellColors = JSONObject()
        grid.cellColors.forEach { (k, v) -> cellColors.put(k, v) }

        val strokes = JSONArray()
        grid.strokes.forEach { stroke ->
            val points = JSONArray()
            stroke.points.forEach {
                points.put(JSONArray().put(it.x).put(it.y))
            }
            strokes.put(
                JSONObject().put("color", stroke.color).put("points", points)
            )
        }

        obj.put("cells", cells)
        obj.put("colors", cellColors)
        obj.put("strokes", strokes)

        val all = JSONObject(prefs.getString("pages", "{}") ?: "{}")
        all.put(name, obj)
        prefs.edit().putString("pages", all.toString()).apply()
    }

    private fun loadPage(name: String) {
        val all = JSONObject(prefs.getString("pages", "{}") ?: "{}")
        val obj = all.optJSONObject(name) ?: return

        grid.cells.clear()
        grid.cellColors.clear()
        grid.strokes.clear()

        val cells = obj.optJSONObject("cells") ?: JSONObject()
        cells.keys().forEach { grid.cells[it] = cells.optString(it) }

        val savedColors = obj.optJSONObject("colors") ?: JSONObject()
        savedColors.keys().forEach { grid.cellColors[it] = savedColors.optInt(it) }

        val strokes = obj.optJSONArray("strokes") ?: JSONArray()
        for (i in 0 until strokes.length()) {
            val s = strokes.getJSONObject(i)
            val points = s.getJSONArray("points")
            val list = mutableListOf<PointF>()
            for (j in 0 until points.length()) {
                val p = points.getJSONArray(j)
                list.add(PointF(p.getDouble(0).toFloat(), p.getDouble(1).toFloat()))
            }
            grid.strokes.add(YearGrid.Stroke(s.optInt("color"), list))
        }
        grid.invalidate()
    }

    private fun showPages() {
        val all = JSONObject(prefs.getString("pages", "{}") ?: "{}")
        val names = mutableListOf<String>()
        val iterator = all.keys()
        while (iterator.hasNext()) names.add(iterator.next())

        if (names.isEmpty()) {
            Toast.makeText(this, "သိမ်းထားသော Page မရှိသေးပါ", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("သိမ်းထားသော Page များ")
            .setItems(names.toTypedArray()) { _, which -> loadPage(names[which]) }
            .show()
    }

    override fun onPause() {
        super.onPause()
        if (::grid.isInitialized) savePage("Auto Save")
    }
}

class YearGrid(
    context: android.content.Context,
    val onCellClick: (Int, Int) -> Unit
) : View(context) {

    companion object {
        const val ROWS = 24
        const val COLS = 134
        const val CW = 90f
        const val CH = 60f
        const val ROW_HEADER_W = 50f
        const val YEAR_HEADER_H = 35f
    }

    data class Stroke(val color: Int, val points: MutableList<PointF>)

    val cells = mutableMapOf<String, String>()
    val cellColors = mutableMapOf<String, Int>()
    val strokes = mutableListOf<Stroke>()

    var drawMode = false
    var drawColor = Color.RED

    private var scale = 0.5f
    private var offsetX = 0f
    private var offsetY = 0f
    private var currentStroke: Stroke? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val detector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                scale = (scale * detector.scaleFactor).coerceIn(0.04f, 3f)
                invalidate()
                return true
            }
        }
    )

    fun zoom(factor: Float) {
        scale = (scale * factor).coerceIn(0.04f, 3f)
        invalidate()
    }

    fun fit() {
        val availableWidth = width - ROW_HEADER_W
        val availableHeight = height - YEAR_HEADER_H
        scale = min(
            availableWidth / (COLS * CW),
            availableHeight / (ROWS * CH)
        ).coerceIn(0.04f, 3f)
        offsetX = 0f
        offsetY = 0f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fit()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        canvas.save()
        canvas.translate(
            offsetX + ROW_HEADER_W * scale,
            offsetY + YEAR_HEADER_H * scale
        )
        canvas.scale(scale, scale)

        for (r in 0 until ROWS) {
            for (c in 0 until COLS) {
                val x = c * CW
                val y = r * CH
                val key = "$r,$c"

                paint.color = cellColors[key] ?: Color.WHITE
                paint.style = Paint.Style.FILL
                canvas.drawRect(x, y, x + CW, y + CH, paint)

                paint.color = Color.DKGRAY
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                canvas.drawRect(x, y, x + CW, y + CH, paint)

                paint.style = Paint.Style.FILL
                paint.textSize = 18f
                paint.textAlign = Paint.Align.LEFT
                paint.color = Color.BLACK
                val text = cells[key] ?: ""
                canvas.drawText(text.take(18), x + 4, y + 25, paint)
            }
        }

        for (stroke in strokes) drawStroke(canvas, stroke)
        canvas.restore()

        // Row numbers
        canvas.save()
        canvas.translate(offsetX, offsetY + YEAR_HEADER_H * scale)
        canvas.scale(scale, scale)
        for (r in 0 until ROWS) {
            val y = r * CH
            paint.color = Color.LTGRAY
            paint.style = Paint.Style.FILL
            canvas.drawRect(0f, y, ROW_HEADER_W, y + CH, paint)
            paint.color = Color.DKGRAY
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawRect(0f, y, ROW_HEADER_W, y + CH, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.textSize = 22f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("${r + 1}", ROW_HEADER_W / 2, y + 37, paint)
        }
        canvas.restore()

        // Year labels
        canvas.save()
        canvas.translate(offsetX + ROW_HEADER_W * scale, offsetY)
        canvas.scale(scale, scale)
        paint.color = Color.LTGRAY
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, COLS * CW, YEAR_HEADER_H, paint)

        for (c in 0 until COLS) {
            val x = c * CW
            paint.color = Color.DKGRAY
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawRect(x, 0f, x + CW, YEAR_HEADER_H, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.textSize = 16f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("${1967 + c}", x + CW / 2, 23f, paint)
        }
        canvas.restore()

        // Corner header
        paint.color = Color.LTGRAY
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, ROW_HEADER_W * scale, YEAR_HEADER_H * scale, paint)
        paint.color = Color.DKGRAY
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        canvas.drawRect(0f, 0f, ROW_HEADER_W * scale, YEAR_HEADER_H * scale, paint)
        paint.style = Paint.Style.FILL
        paint.textSize = 12f
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.BLACK
        canvas.drawText(
            "No.",
            ROW_HEADER_W * scale / 2,
            YEAR_HEADER_H * scale * 0.68f,
            paint
        )
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        if (stroke.points.size < 2) return
        paint.color = stroke.color
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        val path = Path()
        path.moveTo(stroke.points[0].x, stroke.points[0].y)
        for (i in 1 until stroke.points.size) {
            path.lineTo(stroke.points[i].x, stroke.points[i].y)
        }
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun toGrid(x: Float, y: Float): PointF {
        return PointF(
            (x - offsetX - ROW_HEADER_W * scale) / scale,
            (y - offsetY - YEAR_HEADER_H * scale) / scale
        )
    }

    private var lastX = 0f
    private var lastY = 0f
    private var moved = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        detector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                moved = false
                if (drawMode) {
                    val p = toGrid(event.x, event.y)
                    currentStroke = Stroke(drawColor, mutableListOf(p))
                    strokes.add(currentStroke!!)
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                currentStroke = null
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) return true
                val dx = event.x - lastX
                val dy = event.y - lastY

                if (drawMode) {
                    currentStroke?.points?.add(toGrid(event.x, event.y))
                } else {
                    offsetX += dx
                    offsetY += dy
                }

                if (kotlin.math.abs(dx) > 3 || kotlin.math.abs(dy) > 3) moved = true
                lastX = event.x
                lastY = event.y
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!drawMode && !moved) {
                    val p = toGrid(event.x, event.y)
                    val col = (p.x / CW).toInt()
                    val row = (p.y / CH).toInt()
                    if (row in 0 until ROWS && col in 0 until COLS) {
                        onCellClick(row, col)
                    }
                }
                currentStroke = null
                invalidate()
                return true
            }
        }
        return true
    }
}
