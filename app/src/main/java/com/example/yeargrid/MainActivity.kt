package com.example.yeargrid

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.*
import android.view.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

class MainActivity : Activity() {

    private lateinit var grid: YearGrid
    private val prefs by lazy {
        getSharedPreferences("year_grid", MODE_PRIVATE)
    }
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

        val title = TextView(this).apply {
            text = "YEAR GRID TABLE 1967 - 2100"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(5, 10, 5, 10)
        }
        root.addView(title)

        val bar1 = LinearLayout(this)

        fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
            parent.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, 48, 1f))
        }

        addButton(bar1, "စာရေး") { grid.drawMode = false }
        addButton(bar1, "မျဉ်းဆွဲ") { grid.drawMode = true }
        addButton(bar1, "အရောင်") { choose
