package com.example.geminiagent.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.geminiagent.domain.model.Subject
import com.example.geminiagent.ui.study.StudyScreen
import com.example.geminiagent.ui.study.StudyViewModel
import com.example.geminiagent.ui.theme.GeminiAgentTheme


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GeminiAgentTheme() {
                val viewModel: StudyViewModel = viewModel()
                var selectedSubject by remember { mutableStateOf<Subject?>(null) }

                if (selectedSubject == null) {
                    HomeScreen(onSubjectSelected = { subject ->
                        selectedSubject = subject
                        viewModel.selectSubject(subject)
                    })
                } else {
                    StudyScreen(
                        subject = selectedSubject!!,
                        viewModel = viewModel,
                        onBack = { selectedSubject = null }
                    )
                }
            }
        }
    }
}