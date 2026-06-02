package com.example.myapplication

import android.os.Bundle
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        gameView = findViewById(R.id.game_view)
        findViewById<Button>(R.id.button_up).setOnClickListener { gameView.movePlayer(0, -1) }
        findViewById<Button>(R.id.button_down).setOnClickListener { gameView.movePlayer(0, 1) }
        findViewById<Button>(R.id.button_left).setOnClickListener { gameView.movePlayer(-1, 0) }
        findViewById<Button>(R.id.button_right).setOnClickListener { gameView.movePlayer(1, 0) }
        findViewById<Button>(R.id.button_restart).setOnClickListener { gameView.restartGame() }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }
}