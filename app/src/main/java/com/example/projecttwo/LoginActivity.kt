package com.example.projecttwo

import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {

    // Login form and database access.
    private lateinit var db: DBHelper
    private lateinit var etUsername: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnCreate: Button

    // Set up the login form and connect its buttons.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        db = DBHelper(this)

        etUsername = findViewById(R.id.usernameField)
        etPassword = findViewById(R.id.passwordField)
        btnLogin = findViewById(R.id.loginButton)
        btnCreate = findViewById(R.id.createAccountButton)

        btnLogin.setOnClickListener { attemptLogin() }
        btnCreate.setOnClickListener { createAccount() }
    }

    // Validate credentials and open the menu for the matching account.
    private fun attemptLogin() {
        // Check credentials and open the main menu.
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Enter username and password", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            if (db.checkUser(username, password)) {
                val userId = db.getUserId(username) ?: -1
                val intent = Intent(this, MainActivity::class.java)
                intent.putExtra("username", username)
                intent.putExtra("userId", userId)
                startActivity(intent)
                finish()
            } else {
                Toast.makeText(this, "Invalid credentials", Toast.LENGTH_SHORT).show()
            }
        } catch (exception: SQLiteException) {
            reportDatabaseFailure(exception)
        }
    }

    // Validate the form and save a new account.
    private fun createAccount() {
        // Validate account details before creating the user.
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Enter username and password", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            if (db.userExists(username)) {
                Toast.makeText(this, "Username already exists", Toast.LENGTH_SHORT).show()
                return
            }

            val created = db.createUser(username, password)
            if (created) {
                Toast.makeText(this, "Account created — you can now login", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Failed to create account", Toast.LENGTH_SHORT).show()
            }
        } catch (exception: SQLiteException) {
            reportDatabaseFailure(exception)
        }
    }

    // Log the underlying failure and show a nontechnical message to the user.
    private fun reportDatabaseFailure(exception: SQLiteException) {
        Log.e("LoginActivity", "Account database operation failed", exception)
        Toast.makeText(this, R.string.database_operation_failed, Toast.LENGTH_LONG).show()
    }
}
