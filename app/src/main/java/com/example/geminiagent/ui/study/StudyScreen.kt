package com.example.geminiagent.ui.study

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.geminiagent.domain.model.ChatMessage
import com.example.geminiagent.domain.model.Subject
import com.example.geminiagent.ui.quiz.QuizScreen

import kotlinx.coroutines.launch
import kotlin.collections.isNotEmpty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    subject: Subject,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var userInput by remember { mutableStateOf("") }
    var showQuizDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty())
            listState.animateScrollToItem(uiState.messages.size - 1)
    }

    // Quiz generation dialog
    if (showQuizDialog) {
        QuizTopicDialog(
            subject = subject,
            onDismiss = { showQuizDialog = false },
            onConfirm = { topic, difficulty ->
                showQuizDialog = false
                viewModel.generateQuiz(topic, difficulty)
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(subject.emoji, fontSize = 24.sp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(subject.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (uiState.isLoading) "Thinking..." else "StudyAI • Web Search ON 🌐",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    // Mode tabs
                    IconButton(onClick = { viewModel.setStudyMode(StudyMode.CHAT) }) {
                        Icon(
                            Icons.Default.Chat,
                            "Chat",
                            tint = if (uiState.studyMode == StudyMode.CHAT)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showQuizDialog = true }) {
                        Icon(
                            Icons.Default.Quiz,
                            "Quiz",
                            tint = if (uiState.studyMode == StudyMode.QUIZ)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.clearChat() }) {
                        Icon(Icons.Default.Refresh, "Reset")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (uiState.studyMode == StudyMode.CHAT) {
                ChatInputBar(
                    value = userInput,
                    onValueChange = { userInput = it },
                    isLoading = uiState.isLoading,
                    onSend = {
                        if (userInput.isNotBlank()) {
                            viewModel.sendMessage(userInput)
                            userInput = ""
                            scope.launch {
                                if (uiState.messages.isNotEmpty())
                                    listState.animateScrollToItem(uiState.messages.size - 1)
                            }
                        }
                    },
                    quickPrompts = listOf(
                        "Explain the basics",
                        "Give me exam tips",
                        "What's trending in ${subject.name}?",
                        "Summarize key topics"
                    )
                )
            }
        }
    ) { padding ->
        when (uiState.studyMode) {
            StudyMode.CHAT -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    items(uiState.messages, key = { it.id }) { msg ->
                        ChatBubble(msg)
                    }
                }
            }
            StudyMode.QUIZ -> {
                QuizScreen(
                    modifier = Modifier.padding(padding),
                    questions = uiState.quizQuestions,
                    isGenerating = uiState.isGeneratingQuiz,
                    selectedAnswers = uiState.selectedAnswers,
                    isSubmitted = uiState.quizSubmitted,
                    onSelectAnswer = viewModel::selectAnswer,
                    onSubmit = viewModel::submitQuiz,
                    onBackToChat = { viewModel.setStudyMode(StudyMode.CHAT) }
                )
            }
            else -> {}
        }
    }
}

// ── Chat Input Bar ──────────────────────────────────────────────────────────
@Composable
fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    isLoading: Boolean,
    onSend: () -> Unit,
    quickPrompts: List<String>
) {
    Surface(tonalElevation = 4.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Quick prompt chips
            if (value.isEmpty()) {
                androidx.compose.foundation.lazy.LazyRow(
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickPrompts.size) { i ->
                        SuggestionChip(
                            onClick = { onValueChange(quickPrompts[i]) },
                            label = { Text(quickPrompts[i], fontSize = 12.sp) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask anything about this subject...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() })
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = onSend,
                    enabled = value.isNotBlank() && !isLoading,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, "Send")
                    }
                }
            }
        }
    }
}

// ── Chat Bubble ─────────────────────────────────────────────────────────────
@Composable
fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!message.isUser) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .align(Alignment.Bottom),
                contentAlignment = Alignment.Center
            ) {
                Text("📚", fontSize = 14.sp)
            }
            Spacer(Modifier.width(6.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (message.isUser) 16.dp else 4.dp,
                        bottomEnd = if (message.isUser) 4.dp else 16.dp
                    )
                )
                .background(
                    when {
                        message.isUser -> MaterialTheme.colorScheme.primary
                        message.isError -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (message.isLoading) {
                TypingDots()
            } else {
                Text(
                    text = message.text,
                    color = when {
                        message.isUser -> MaterialTheme.colorScheme.onPrimary
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

// ── Typing Dots ─────────────────────────────────────────────────────────────
@Composable
fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { i ->
            val alpha by transition.animateFloat(
                0.3f, 1f,
                infiniteRepeatable(tween(500, delayMillis = i * 150), RepeatMode.Reverse),
                label = "dot$i"
            )
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
            )
        }
    }
}

// ── Quiz Topic Dialog ────────────────────────────────────────────────────────
@Composable
fun QuizTopicDialog(
    subject: Subject,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var topic by remember { mutableStateOf(subject.topics.firstOrNull() ?: "") }
    var difficulty by remember { mutableStateOf("Medium") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("📝", fontSize = 28.sp) },
        title = { Text("Generate Quiz", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic") },
                    placeholder = { Text("e.g. ${subject.topics.firstOrNull()}") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Text("Difficulty", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Easy", "Medium", "Hard").forEach { level ->
                        FilterChip(
                            selected = difficulty == level,
                            onClick = { difficulty = level },
                            label = { Text(level) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(topic, difficulty) },
                enabled = topic.isNotBlank()
            ) {
                Text("Generate 🚀")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}