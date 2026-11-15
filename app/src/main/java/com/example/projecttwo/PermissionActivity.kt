package com.example.projecttwo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class PermissionActivity : AppCompatActivity() {

    // Request code used to identify the SMS permission response.
    private val SMS_REQUEST_CODE = 3001

    // Show permission choices and connect their button actions.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.layout_permission_prompt)

        val btnGrant = findViewById<Button>(R.id.grantPermissionButton)
        val btnDeny = findViewById<Button>(R.id.denyPermissionButton)

        // Ask Android for SMS permission only when it is not already granted.
        btnGrant.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.SEND_SMS), SMS_REQUEST_CODE)
            } else {
                Toast.makeText(this, "SMS permission already granted", Toast.LENGTH_SHORT).show()
            }
        }

        btnDeny.setOnClickListener {
            Toast.makeText(this, "SMS permission will remain denied. App functions without SMS.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // Report the permission result and close this screen.
        if (requestCode == SMS_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "SMS permission granted", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "SMS permission denied", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
