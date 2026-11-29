package com.example.bugtracker

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable dark system bar appearance
        enableEdgeToEdge()

        WindowCompat.getInsetsController(
            window,
            window.decorView
        ).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // Load dashboard layout
        setContentView(R.layout.activity_main)

        // Handle system bar spacing
        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        // Find dashboard buttons
        val addIssueButton =
            findViewById<Button>(R.id.btnAddIssue)

        val viewAllText =
            findViewById<TextView>(R.id.txtViewAll)

        // Handle Create Issue button
        addIssueButton.setOnClickListener {
            Toast.makeText(
                this,
                "Create Issue clicked!",
                Toast.LENGTH_SHORT
            ).show()
        }

        // Handle View All
        viewAllText.setOnClickListener {
            Toast.makeText(
                this,
                "Issue list clicked!",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
