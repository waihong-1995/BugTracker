package com.example.bugtracker

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActivityLogActivity : AppCompatActivity() {

    private lateinit var logContainer: LinearLayout
    private lateinit var emptyState: TextView

    private val dateFormat = SimpleDateFormat(
        "dd MMM yyyy, hh:mm:ss a",
        Locale.getDefault()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.getInsetsController(
            window,
            window.decorView
        ).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContentView(R.layout.activity_log)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.logRoot)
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

        logContainer = findViewById(R.id.logContainer)
        emptyState = findViewById(R.id.txtEmptyLogs)

        findViewById<TextView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        observeLogs()
    }

    private fun observeLogs() {

        val database = IssueDatabase.getDatabase(
            applicationContext
        )

        lifecycleScope.launch {

            repeatOnLifecycle(Lifecycle.State.STARTED) {

                database.activityLogDao()
                    .getAllLogs()
                    .collect { logs ->

                        displayLogs(logs)
                    }
            }
        }
    }

    private fun displayLogs(logs: List<ActivityLog>) {

        logContainer.removeAllViews()

        emptyState.visibility =
            if (logs.isEmpty()) View.VISIBLE else View.GONE

        for (log in logs) {

            val card = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
                setBackgroundResource(R.drawable.bg_card)

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.bottomMargin = 12
                layoutParams = params
            }

            val header = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val eventTitle = TextView(this).apply {

                text = formatEventType(log.eventType)
                textSize = 14f
                setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
                )
                setTextColor(getEventColor(log.eventType))

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            val timestamp = TextView(this).apply {

                text = dateFormat.format(
                    Date(log.timestamp)
                )

                textSize = 10f
                setTextColor(0xFF8B949E.toInt())
            }

            header.addView(eventTitle)
            header.addView(timestamp)

            val message = TextView(this).apply {

                text = log.message
                textSize = 13f
                setTextColor(0xFFF0F6FC.toInt())

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.topMargin = 10
                layoutParams = params
            }

            card.addView(header)
            card.addView(message)

            log.issueId?.let { issueId ->

                val issueReference = TextView(this).apply {

                    text = "Local issue ID: $issueId"
                    textSize = 10f
                    setTextColor(0xFF8B949E.toInt())

                    val params = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )

                    params.topMargin = 8
                    layoutParams = params
                }

                card.addView(issueReference)
            }

            logContainer.addView(card)
        }
    }

    private fun formatEventType(eventType: String): String {

        return when (eventType) {

            "ISSUE_CREATED" -> "Issue Created"
            "ISSUE_UPDATED" -> "Issue Updated"
            "ISSUE_DELETED" -> "Issue Deleted"
            "ISSUE_DELETE_PENDING" -> "Deletion Pending"

            "SYNC_STARTED" -> "Sync Started"
            "SYNC_RETRY" -> "Sync Retry"
            "SYNC_FAILED" -> "Sync Failed"
            "SYNC_COMPLETED" -> "Sync Completed"

            "SYNC_CREATED" -> "Uploaded to Supabase"
            "SYNC_UPDATED" -> "Updated in Supabase"
            "SYNC_DELETED" -> "Deleted from Supabase"

            else -> eventType.replace("_", " ")
                .lowercase()
                .replaceFirstChar { it.uppercase() }
        }
    }

    private fun getEventColor(eventType: String): Int {

        return when (eventType) {

            "SYNC_FAILED" -> 0xFFF85149.toInt()

            "SYNC_RETRY",
            "ISSUE_DELETE_PENDING",
            "SYNC_STARTED" -> 0xFFD29922.toInt()

            "SYNC_COMPLETED",
            "SYNC_CREATED",
            "SYNC_UPDATED",
            "SYNC_DELETED",
            "ISSUE_CREATED",
            "ISSUE_UPDATED",
            "ISSUE_DELETED" -> 0xFF3FB950.toInt()

            else -> 0xFF58A6FF.toInt()
        }
    }
}
