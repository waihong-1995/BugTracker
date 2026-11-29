package com.example.bugtracker

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var issueViewModel: IssueViewModel

    private val createIssueLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK) {

                val data = result.data
                    ?: return@registerForActivityResult

                val issue = Issue(
                    title = data.getStringExtra("title") ?: "",
                    description = data.getStringExtra("description") ?: "",
                    priority = data.getStringExtra("priority") ?: "Medium",
                    status = data.getStringExtra("status") ?: "Open",
                    creationDate = data.getLongExtra(
                        "creationDate",
                        System.currentTimeMillis()
                    )
                )

                // Save the issue to the Room database
                issueViewModel.insertIssue(issue)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        WindowCompat.getInsetsController(
            window,
            window.decorView
        ).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContentView(R.layout.activity_main)

        // Handle system bar insets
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

        // Initialize Room database and Repository
        val database = IssueDatabase.getDatabase(
            applicationContext
        )

        val repository = IssueRepository(
            database.issueDao()
        )

        // Initialize ViewModel
        val factory = IssueViewModelFactory(repository)

        issueViewModel = ViewModelProvider(
            this,
            factory
        )[IssueViewModel::class.java]

        // Observe database changes
        observeIssues()

        // Open the issue creation screen
        val addIssueButton = findViewById<Button>(
            R.id.btnAddIssue
        )

        addIssueButton.setOnClickListener {

            val intent = Intent(
                this,
                CreateIssueActivity::class.java
            )

            createIssueLauncher.launch(intent)
        }
    }

    private fun observeIssues() {

        lifecycleScope.launch {

            repeatOnLifecycle(Lifecycle.State.STARTED) {

                issueViewModel.allIssues.collect { issues ->

                    updateDashboard(issues)
                }
            }
        }
    }

    private fun updateDashboard(issues: List<Issue>) {

        val totalIssues = findViewById<TextView>(
            R.id.txtTotalIssues
        )

        val openIssues = findViewById<TextView>(
            R.id.txtOpenIssues
        )

        val resolvedIssues = findViewById<TextView>(
            R.id.txtResolvedIssues
        )

        val emptyState = findViewById<LinearLayout>(
            R.id.emptyState
        )

        val issueList = findViewById<LinearLayout>(
            R.id.issueList
        )

        // Update dashboard statistics
        totalIssues.text = issues.size.toString()

        openIssues.text = issues.count {
            it.status == "Open"
        }.toString()

        resolvedIssues.text = issues.count {
            it.status == "Resolved"
        }.toString()

        // Show empty state when no issues exist
        emptyState.visibility =
            if (issues.isEmpty()) View.VISIBLE else View.GONE

        issueList.visibility =
            if (issues.isEmpty()) View.GONE else View.VISIBLE

        // Rebuild the issue cards
        issueList.removeAllViews()

        for (issue in issues) {

            val card = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL

                setPadding(16, 16, 16, 16)

                setBackgroundResource(R.drawable.bg_card)

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.bottomMargin = 12

                layoutParams = params
            }

            val title = TextView(this).apply {

                text = issue.title

                textSize = 16f

                setTextColor(0xFFF0F6FC.toInt())

                setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
                )
            }

            val details = TextView(this).apply {

                text = "${issue.priority} priority  •  ${issue.status}"

                textSize = 12f

                setTextColor(0xFF8B949E.toInt())

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.topMargin = 8

                layoutParams = params
            }

            card.addView(title)

            card.addView(details)

            issueList.addView(card)
        }
    }
}
