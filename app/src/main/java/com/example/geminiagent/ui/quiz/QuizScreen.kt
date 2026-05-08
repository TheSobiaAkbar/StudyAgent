package com.example.geminiagent.ui.quiz

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.geminiagent.ui.study.QuizQuestion
import kotlin.collections.forEachIndexed
import kotlin.collections.getOrNull

@Composable
fun QuizScreen(
    modifier: Modifier = Modifier,
    questions: List<QuizQuestion>,
    isGenerating: Boolean,
    selectedAnswers: Map<Int, Int>,
    isSubmitted: Boolean,
    onSelectAnswer: (Int, Int) -> Unit,
    onSubmit: () -> Unit,
    onBackToChat: () -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            isGenerating -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Generating your quiz...", fontSize = 16.sp)
                    Text(
                        "Crafting 5 questions just for you 🎯",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            questions.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("📝", fontSize = 48.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("No quiz yet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Tap the quiz icon above to generate one!", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onBackToChat) { Text("Back to Chat") }
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Score banner if submitted
                    if (isSubmitted) {
                        val score = selectedAnswers.entries.count { (qi, ai) ->
                            questions.getOrNull(qi)?.correctIndex == ai
                        }
                        ScoreBanner(score = score, total = questions.size)
                    }

                    questions.forEachIndexed { qIndex, question ->
                        QuizCard(
                            questionNumber = qIndex + 1,
                            question = question,
                            selectedAnswer = selectedAnswers[qIndex],
                            isSubmitted = isSubmitted,
                            onSelectAnswer = { aIndex -> onSelectAnswer(qIndex, aIndex) }
                        )
                    }

                    if (!isSubmitted && selectedAnswers.size == questions.size) {
                        Button(
                            onClick = onSubmit,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Check, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Submit Quiz", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (isSubmitted) {
                        OutlinedButton(
                            onClick = onBackToChat,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Back to Chat 💬")
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun ScoreBanner(score: Int, total: Int) {
    val pct = score.toFloat() / total
    val (emoji, msg, color) = when {
        pct == 1f  -> Triple("🏆", "Perfect Score!", Color(0xFF2E7D32))
        pct >= 0.8f -> Triple("🎉", "Excellent!", Color(0xFF1565C0))
        pct >= 0.6f -> Triple("👍", "Good job!", Color(0xFFBF6900))
        else       -> Triple("📖", "Keep studying!", Color(0xFFC62828))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 36.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(msg, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color)
                Text(
                    "You scored $score out of $total",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun QuizCard(
    questionNumber: Int,
    question: QuizQuestion,
    selectedAnswer: Int?,
    isSubmitted: Boolean,
    onSelectAnswer: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Question $questionNumber",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(question.question, fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)

            question.options.forEachIndexed { index, option ->
                val isSelected = selectedAnswer == index
                val isCorrect  = question.correctIndex == index
                val optionLabel = listOf("A", "B", "C", "D")[index]

                val bgColor = when {
                    isSubmitted && isCorrect -> Color(0xFF2E7D32).copy(alpha = 0.15f)
                    isSubmitted && isSelected && !isCorrect -> Color(0xFFC62828).copy(alpha = 0.15f)
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val borderColor = when {
                    isSubmitted && isCorrect -> Color(0xFF2E7D32)
                    isSubmitted && isSelected && !isCorrect -> Color(0xFFC62828)
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (isSelected || (isSubmitted && isCorrect)) 2.dp else 0.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .background(bgColor)
                        .clickable(enabled = !isSubmitted) { onSelectAnswer(index) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected || (isSubmitted && isCorrect))
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            optionLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected || (isSubmitted && isCorrect))
                                MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(option, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (isSubmitted) {
                        when {
                            isCorrect -> Icon(Icons.Default.Check, null, tint = Color(0xFF2E7D32))
                            isSelected -> Icon(Icons.Default.Close, null, tint = Color(0xFFC62828))
                        }
                    }
                }
            }

            // Explanation shown after submit
            if (isSubmitted) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.Top) {
                    Text("💡", fontSize = 14.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        question.explanation,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}