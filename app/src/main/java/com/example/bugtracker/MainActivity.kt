package com.example.bugtracker

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var issueViewModel: IssueViewModel
    private lateinit var refreshButton: Button
    private lateinit var syncStatusText: TextView

    private val createIssueLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK) {

                val data = result.data
                    ?: return@registerForActivityResult

                val issueId = data.getIntExtra("issueId", -1)
                val remoteId = data.getLongExtra("remoteId", -1L)

                val issue = Issue(
                    id = if (issueId == -1) 0 else issueId,
                    title = data.getStringExtra("title") ?: "",
                    description = data.getStringExtra("description") ?: "",
                    priority = data.getStringExtra("priority") ?: "Medium",
                    status = data.getStringExtra("status") ?: "Open",
                    creationDate = data.getLongExtra(
                        "creationDate",
                        System.currentTimeMillis()
                    ),
                    remoteId = if (remoteId >= 0L) remoteId else null,
                    syncStatus = data.getStringExtra("syncStatus")
                        ?: "PENDING_CREATE",
                    isDeleted = data.getBooleanExtra("isDeleted", false)
                )

                if (issueId == -1) {
                    issueViewModel.insertIssue(issue)
                } else {
                    issueViewModel.updateIssue(issue)
                }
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

        // Initialize database and repository
        val database = IssueDatabase.getDatabase(
            applicationContext
        )

        val repository = IssueRepository(
            issueDao = database.issueDao(),
            activityLogDao = database.activityLogDao()
        )

        // Initialize ViewModel
        val factory = IssueViewModelFactory(
            application,
            repository
        )

        issueViewModel = ViewModelProvider(
            this,
            factory
        )[IssueViewModel::class.java]

        // Initialize sync controls
        refreshButton = findViewById(R.id.btnRefresh)
        syncStatusText = findViewById(R.id.txtSyncStatus)

        refreshButton.setOnClickListener {
            refreshIssues()
        }

        observeSyncWork()

        observeIssues()

        // Open issue creation screen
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

        // Open Activity Log
        val activityLogButton = findViewById<TextView>(
            R.id.txtViewAll
        )

        activityLogButton.setOnClickListener {

            val intent = Intent(
                this,
                ActivityLogActivity::class.java
            )

            startActivity(intent)
        }
    }

    private fun refreshIssues() {

        refreshButton.isEnabled = false
        refreshButton.text = "Syncing..."

        syncStatusText.text = "● Syncing"
        syncStatusText.setTextColor(0xFFD29922.toInt())

        IssueSyncScheduler.schedule(applicationContext)

        Toast.makeText(
            this,
            "Synchronisation requested.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun observeSyncWork() {

        WorkManager.getInstance(applicationContext)
            .getWorkInfosForUniqueWorkLiveData("issue_sync_work")
            .observe(this) { workInfos ->

                if (workInfos.isNullOrEmpty()) {

                    refreshButton.isEnabled = true
                    refreshButton.text = "↻ Refresh"

                    return@observe
                }

                val isRunning = workInfos.any {
                    it.state == WorkInfo.State.RUNNING ||
                            it.state == WorkInfo.State.ENQUEUED ||
                            it.state == WorkInfo.State.BLOCKED
                }

                if (isRunning) {

                    refreshButton.isEnabled = false
                    refreshButton.text = "Syncing..."

                    syncStatusText.text = "● Syncing"
                    syncStatusText.setTextColor(
                        0xFFD29922.toInt()
                    )

                } else {

                    refreshButton.isEnabled = true
                    refreshButton.text = "↻ Refresh"

                    val latestWork = workInfos.last()

                    when (latestWork.state) {

                        WorkInfo.State.SUCCEEDED -> {

                            syncStatusText.text = "● Synced"
                            syncStatusText.setTextColor(
                                0xFF3FB950.toInt()
                            )
                        }

                        WorkInfo.State.FAILED -> {

                            syncStatusText.text = "● Sync failed"
                            syncStatusText.setTextColor(
                                0xFFF85149.toInt()
                            )
                        }

                        WorkInfo.State.CANCELLED -> {

                            syncStatusText.text = "● Cancelled"
                            syncStatusText.setTextColor(
                                0xFF8B949E.toInt()
                            )
                        }

                        else -> {
                            syncStatusText.text = "● Online"
                            syncStatusText.setTextColor(
                                0xFF3FB950.toInt()
                            )
                        }
                    }
                }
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

        totalIssues.text = issues.size.toString()

        openIssues.text = issues.count {
            it.status == "Open"
        }.toString()

        resolvedIssues.text = issues.count {
            it.status == "Resolved"
        }.toString()

        emptyState.visibility =
            if (issues.isEmpty()) View.VISIBLE else View.GONE

        issueList.visibility =
            if (issues.isEmpty()) View.GONE else View.VISIBLE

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

                isClickable = true
                isFocusable = true

                setOnClickListener {
                    showIssueDetails(issue)
                }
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

    private fun showIssueDetails(issue: Issue) {

        AlertDialog.Builder(this)
            .setTitle(issue.title)
            .setMessage(
                "Description:\n${issue.description}\n\n" +
                        "Priority: ${issue.priority}\n" +
                        "Status: ${issue.status}"
            )
            .setPositiveButton("Edit") { _, _ ->
                openEditIssue(issue)
            }
            .setNeutralButton("Delete") { _, _ ->
                confirmDeleteIssue(issue)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun openEditIssue(issue: Issue) {

        val intent = Intent(
            this,
            CreateIssueActivity::class.java
        ).apply {

            putExtra("issueId", issue.id)
            putExtra("title", issue.title)
            putExtra("description", issue.description)
            putExtra("priority", issue.priority)
            putExtra("status", issue.status)
            putExtra("creationDate", issue.creationDate)

            issue.remoteId?.let {
                putExtra("remoteId", it)
            }

            putExtra("syncStatus", issue.syncStatus)
            putExtra("isDeleted", issue.isDeleted)
        }

        createIssueLauncher.launch(intent)
    }

    private fun confirmDeleteIssue(issue: Issue) {

        AlertDialog.Builder(this)
            .setTitle("Delete Issue")
            .setMessage(
                "Are you sure you want to delete \"${issue.title}\"?"
            )
            .setPositiveButton("Delete") { _, _ ->
                issueViewModel.deleteIssue(issue)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
