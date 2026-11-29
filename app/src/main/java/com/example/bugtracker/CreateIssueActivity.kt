package com.example.bugtracker

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CreateIssueActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_issue)

        // Form controls
        val titleInput = findViewById<EditText>(R.id.edtTitle)
        val descriptionInput = findViewById<EditText>(R.id.edtDescription)
        val prioritySpinner = findViewById<Spinner>(R.id.spinnerPriority)
        val statusSpinner = findViewById<Spinner>(R.id.spinnerStatus)

        val backButton = findViewById<TextView>(R.id.btnBack)
        val submitButton = findViewById<Button>(R.id.btnSubmitIssue)
        val cancelButton = findViewById<Button>(R.id.btnCancel)

        // Priority dropdown
        val priorityAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.priority_options,
            R.layout.spinner_item
        ).apply {
            setDropDownViewResource(R.layout.spinner_dropdown_item)
        }

        prioritySpinner.adapter = priorityAdapter

        // Status dropdown
        val statusAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.status_options,
            R.layout.spinner_item
        ).apply {
            setDropDownViewResource(R.layout.spinner_dropdown_item)
        }

        statusSpinner.adapter = statusAdapter

        // Back button
        backButton.setOnClickListener {
            finish()
        }

        // Cancel button
        cancelButton.setOnClickListener {
            finish()
        }

        // Submit button
        submitButton.setOnClickListener {

            val title = titleInput.text.toString().trim()
            val description = descriptionInput.text.toString().trim()

            if (title.isEmpty()) {
                titleInput.error = "Please enter an issue title"
                titleInput.requestFocus()
                return@setOnClickListener
            }

            if (description.isEmpty()) {
                descriptionInput.error = "Please enter an issue description"
                descriptionInput.requestFocus()
                return@setOnClickListener
            }

            val priority = prioritySpinner.selectedItem.toString()
            val status = statusSpinner.selectedItem.toString()
            val creationDate = System.currentTimeMillis()

            val result = intent.apply {
                putExtra("title", title)
                putExtra("description", description)
                putExtra("priority", priority)
                putExtra("status", status)
                putExtra("creationDate", creationDate)
            }

            setResult(Activity.RESULT_OK, result)

            Toast.makeText(
                this,
                "Issue created successfully!",
                Toast.LENGTH_SHORT
            ).show()

            finish()
        }
    }
}
