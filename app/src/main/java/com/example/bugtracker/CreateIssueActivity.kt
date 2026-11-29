package com.example.bugtracker

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class CreateIssueActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_issue)

        val titleInput = findViewById<EditText>(R.id.edtTitle)
        val descriptionInput =
            findViewById<EditText>(R.id.edtDescription)

        val prioritySpinner = findViewById<Spinner>(
            R.id.spinnerPriority
        )

        val statusSpinner = findViewById<Spinner>(
            R.id.spinnerStatus
        )

        val backButton = findViewById<TextView>(R.id.btnBack)
        val heading = findViewById<TextView>(R.id.txtFormHeading)
        val submitButton = findViewById<Button>(R.id.btnSubmitIssue)
        val cancelButton = findViewById<Button>(R.id.btnCancel)

        // Configure priority dropdown
        val priorityAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.priority_options,
            R.layout.spinner_item
        ).apply {
            setDropDownViewResource(
                R.layout.spinner_dropdown_item
            )
        }

        prioritySpinner.adapter = priorityAdapter

        // Configure status dropdown
        val statusAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.status_options,
            R.layout.spinner_item
        ).apply {
            setDropDownViewResource(
                R.layout.spinner_dropdown_item
            )
        }

        statusSpinner.adapter = statusAdapter

        // Retrieve issue information
        val issueId = intent.getIntExtra("issueId", -1)
        val remoteId = intent.getLongExtra("remoteId", -1L)
        val syncStatus = intent.getStringExtra("syncStatus")
            ?: "PENDING_CREATE"
        val isDeleted = intent.getBooleanExtra("isDeleted", false)

        val isEditMode = issueId != -1

        if (isEditMode) {

            heading.text = "Edit Issue"
            submitButton.text = "Save Changes"

            titleInput.setText(
                intent.getStringExtra("title") ?: ""
            )

            descriptionInput.setText(
                intent.getStringExtra("description") ?: ""
            )

            val priority = intent.getStringExtra("priority")
            val status = intent.getStringExtra("status")

            val priorityPosition = priorityAdapter.getPosition(
                priority ?: "Medium"
            )

            val statusPosition = statusAdapter.getPosition(
                status ?: "Open"
            )

            prioritySpinner.setSelection(priorityPosition)
            statusSpinner.setSelection(statusPosition)

        } else {

            heading.text = "New Issue"
            submitButton.text = "Create Issue"
        }

        // Back and cancel navigation
        backButton.setOnClickListener {
            finish()
        }

        cancelButton.setOnClickListener {
            finish()
        }

        // Submit or save changes
        submitButton.setOnClickListener {

            val title = titleInput.text.toString().trim()
            val description =
                descriptionInput.text.toString().trim()

            if (title.isEmpty()) {
                titleInput.error = "Please enter an issue title"
                titleInput.requestFocus()
                return@setOnClickListener
            }

            if (description.isEmpty()) {
                descriptionInput.error =
                    "Please enter an issue description"
                descriptionInput.requestFocus()
                return@setOnClickListener
            }

            val priority = prioritySpinner.selectedItem.toString()
            val status = statusSpinner.selectedItem.toString()

            val result = intent.apply {

                putExtra("issueId", issueId)
                putExtra("title", title)
                putExtra("description", description)
                putExtra("priority", priority)
                putExtra("status", status)

                putExtra(
                    "creationDate",
                    getLongExtra(
                        "creationDate",
                        System.currentTimeMillis()
                    )
                )

                // Preserve synchronisation metadata
                if (remoteId >= 0L) {
                    putExtra("remoteId", remoteId)
                } else {
                    removeExtra("remoteId")
                }

                putExtra("syncStatus", syncStatus)
                putExtra("isDeleted", isDeleted)
            }

            setResult(Activity.RESULT_OK, result)
            finish()
        }
    }
}
