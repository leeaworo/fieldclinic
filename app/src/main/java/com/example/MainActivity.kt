package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.clinical.offline.ai.ModelPathProvider
import com.clinical.offline.ui.navigation.AppNavHost
import com.example.ui.theme.FieldClinicTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure external model storage directory exists under Android/data/<package>/files/models
        ModelPathProvider(applicationContext).getModelsRootDir(createIfMissing = true)

        setContent {
            FieldClinicTheme {
                AppNavHost()
            }
        }
    }
}
