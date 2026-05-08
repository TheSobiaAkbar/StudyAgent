package com.example.geminiagent.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.geminiagent.BuildConfig
import com.example.geminiagent.data.GroqApiService
import com.example.geminiagent.data.GroqMessage
import com.example.geminiagent.data.WebSearchService
import com.example.geminiagent.data.WebSearchServiceGoogle
import com.example.geminiagent.domain.model.ALL_SUBJECTS
import com.example.geminiagent.domain.model.ChatMessage
import com.example.geminiagent.domain.model.Subject

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.Schema

import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.defineFunction
import com.google.ai.client.generativeai.type.generationConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.collections.dropLast

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class StudyUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val currentSubject: Subject? = null,
    val studyMode: StudyMode = StudyMode.CHAT,
    val quizQuestions: List<QuizQuestion> = emptyList(),
    val isGeneratingQuiz: Boolean = false,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val quizSubmitted: Boolean = false
)

enum class StudyMode { CHAT, QUIZ, FLASHCARD }

class StudyViewModelGemini : ViewModel() {

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()
    val webSearchTool = defineFunction(
        name = "web_search",
        description = "Search the web for current, real-time information about any topic. " +
                "Use this when you need recent news, facts, or data you may not know.",
        parameters = listOf(
            Schema.str("query", "The search query to look up on the web")
        )
    )
    // ── Gemini model with Google Search grounding ──────────────────────────
    private fun buildModel(subject: Subject) = GenerativeModel(
        modelName = "gemini-2.0-flash",
        apiKey = BuildConfig.GEMINI_API_KEY,
        generationConfig = generationConfig {
            temperature = 0.7f
            topK = 40
            topP = 0.95f
            maxOutputTokens = 2048
        },
        tools = listOf(Tool(listOf(webSearchTool))), // 🔍 Live web search
        systemInstruction = content {
            text(
                """
                You are StudyAI, an expert academic tutor specialising in ${subject.name}.
                
                Your role:
                • Explain concepts clearly using simple language and real-world examples
                • When asked about recent topics, use Google Search to fetch up-to-date info
                • Break complex problems into numbered steps
                • Use emojis to keep things engaging (but not excessive)
                • For ${subject.name}, focus on: ${subject.topics.joinToString(", ")}
                • Always end explanations with a quick "💡 Key Takeaway"
                • If a student seems confused, offer an analogy or a simpler re-explanation
                • Encourage students — be positive and motivating
                • For exam prep: give mnemonics, patterns, and high-probability exam topics
                
                When using web search:
                • Clearly indicate when info comes from a web search with 🌐
                • Cite recent facts, statistics, or events accurately
                • Prioritize reputable educational sources
                """.trimIndent()
            )
        }
    )

    // ── Quiz model (no search needed, structured output) ──────────────────
    private val quizModel = GenerativeModel(
        modelName = "gemini-2.0-flash",
        apiKey = BuildConfig.GEMINI_API_KEY,
        generationConfig = generationConfig {
            temperature = 0.4f
            maxOutputTokens = 2048
        }
    )

    private var chat = buildModel(
        ALL_SUBJECTS[0]
    ).startChat()

    // ── Set subject ───────────────────────────────────────────────────────
    fun selectSubject(subject: Subject) {
        chat = buildModel(subject).startChat()
        _uiState.update {
            it.copy(
                currentSubject = subject,
                messages = emptyList(),
                quizQuestions = emptyList(),
                selectedAnswers = emptyMap(),
                quizSubmitted = false,
                studyMode = StudyMode.CHAT
            )
        }
        // Send a welcome greeting automatically
        addBotMessage(
            "Hey! 👋 I'm your **${subject.name}** tutor. I can:\n\n" +
            "• 💬 Answer any ${subject.name} question\n" +
            "• 🌐 Search the web for latest info\n" +
            "• 📝 Generate a quiz to test you\n" +
            "• 💡 Give you exam tips & tricks\n\n" +
            "What would you like to study today?"
        )
    }

    // ── Send chat message ─────────────────────────────────────────────────
    fun sendMessage(userInput: String) {
        if (userInput.isBlank() || _uiState.value.isLoading) return

        val userMsg = ChatMessage(text = userInput, isUser = true)
        val loadingMsg = ChatMessage(text = "", isUser = false, isLoading = true)
        _uiState.update { it.copy(messages = it.messages + userMsg + loadingMsg, isLoading = true) }

        viewModelScope.launch {
            try {
                val response = StringBuilder()
                chat.sendMessageStream(userInput).collect { chunk ->
                    chunk.text?.let { text ->
                        response.append(text)
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.dropLast(1) + ChatMessage(
                                    text = response.toString(),
                                    isUser = false
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.dropLast(1) + ChatMessage(
                            text = "⚠️ ${e.localizedMessage ?: "Something went wrong. Please try again."}",
                            isUser = false,
                            isError = true
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    // ── Generate Quiz ─────────────────────────────────────────────────────
    fun generateQuiz(topic: String, difficulty: String = "medium") {
        val subject = _uiState.value.currentSubject ?: return
        _uiState.update {
            it.copy(
                isGeneratingQuiz = true,
                quizQuestions = emptyList(),
                selectedAnswers = emptyMap(),
                quizSubmitted = false,
                studyMode = StudyMode.QUIZ
            )
        }

        viewModelScope.launch {
            try {
                val prompt = """
                    Generate exactly 5 multiple-choice quiz questions about "$topic" in ${subject.name}.
                    Difficulty: $difficulty
                    
                    Respond ONLY in this exact format, nothing else:
                    
                    Q1: [question text]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [one sentence explanation]
                    ---
                    Q2: ...
                """.trimIndent()

                val result = quizModel.generateContent(prompt)
                val rawText = result.text ?: ""
                val questions = parseQuizResponse(rawText)

                _uiState.update {
                    it.copy(
                        quizQuestions = questions,
                        isGeneratingQuiz = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isGeneratingQuiz = false, studyMode = StudyMode.CHAT) }
            }
        }
    }

    private fun parseQuizResponse(raw: String): List<QuizQuestion> {
        val questions = mutableListOf<QuizQuestion>()
        val blocks = raw.split("---").filter { it.contains("Q") }

        for (block in blocks) {
            try {
                val lines = block.trim().lines().filter { it.isNotBlank() }
                val question = lines.firstOrNull { it.startsWith("Q") }
                    ?.substringAfter(":")?.trim() ?: continue
                val optionA = lines.firstOrNull { it.startsWith("A)") }?.removePrefix("A)")?.trim() ?: ""
                val optionB = lines.firstOrNull { it.startsWith("B)") }?.removePrefix("B)")?.trim() ?: ""
                val optionC = lines.firstOrNull { it.startsWith("C)") }?.removePrefix("C)")?.trim() ?: ""
                val optionD = lines.firstOrNull { it.startsWith("D)") }?.removePrefix("D)")?.trim() ?: ""
                val correctLetter = lines.firstOrNull { it.startsWith("CORRECT:") }
                    ?.removePrefix("CORRECT:")?.trim() ?: "A"
                val explanation = lines.firstOrNull { it.startsWith("EXPLAIN:") }
                    ?.removePrefix("EXPLAIN:")?.trim() ?: ""
                val correctIndex = when (correctLetter) { "A" -> 0; "B" -> 1; "C" -> 2; else -> 3 }

                questions.add(
                    QuizQuestion(
                        question = question,
                        options = listOf(optionA, optionB, optionC, optionD),
                        correctIndex = correctIndex,
                        explanation = explanation
                    )
                )
            } catch (_: Exception) { }
        }
        return questions
    }

    fun selectAnswer(questionIndex: Int, answerIndex: Int) {
        if (_uiState.value.quizSubmitted) return
        _uiState.update {
            it.copy(selectedAnswers = it.selectedAnswers + (questionIndex to answerIndex))
        }
    }

    fun submitQuiz() = _uiState.update { it.copy(quizSubmitted = true) }

    fun setStudyMode(mode: StudyMode) = _uiState.update { it.copy(studyMode = mode) }

    fun clearChat() {
        val subject = _uiState.value.currentSubject ?: return
        selectSubject(subject)
    }

    private fun addBotMessage(text: String) {
        _uiState.update { it.copy(messages = it.messages + ChatMessage(text = text, isUser = false)) }
    }
}

class StudyViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    // ── Conversation history (Groq is stateless, so we track it ourselves) ──
    private val conversationHistory = mutableListOf<GroqMessage>()
    private var systemPrompt = ""

    // ── Select subject ────────────────────────────────────────────────────
    fun selectSubject(subject: Subject) {
        systemPrompt = """
            You are StudyAI, an expert academic tutor specialising in ${subject.name}.
            
            Your role:
            - Explain concepts clearly using simple language and real-world examples
            - Break complex problems into clear numbered steps
            - Use emojis occasionally to keep things engaging
            - Focus on: ${subject.topics.joinToString(", ")}
            - Always end explanations with a "💡 Key Takeaway"
            - If a student seems confused, offer a simpler re-explanation or analogy
            - Encourage students — be positive and motivating
            - For exam prep: give mnemonics, patterns, and high-probability exam topics
            - When you use external information, indicate it clearly with 🌐
        """.trimIndent()

        conversationHistory.clear()

        _uiState.update {
            it.copy(
                currentSubject = subject,
                messages = emptyList(),
                quizQuestions = emptyList(),
                selectedAnswers = emptyMap(),
                quizSubmitted = false,
                studyMode = StudyMode.CHAT
            )
        }

        addBotMessage(
            "Hey! 👋 I'm your **${subject.name}** tutor powered by Llama 3.3.\n\n" +
                    "I can:\n" +
                    "• 💬 Answer any ${subject.name} question\n" +
                    "• 🌐 Search the web for latest info\n" +
                    "• 📝 Generate a quiz to test you\n" +
                    "• 💡 Share exam tips & tricks\n\n" +
                    "What would you like to study today?"
        )
    }

    // ── Send message ──────────────────────────────────────────────────────
    fun sendMessage(userInput: String) {
        if (userInput.isBlank() || _uiState.value.isLoading) return

        val userMsg = ChatMessage(text = userInput, isUser = true)
        val loadingMsg = ChatMessage(text = "", isUser = false, isLoading = true)
        _uiState.update {
            it.copy(messages = it.messages + userMsg + loadingMsg, isLoading = true)
        }

        viewModelScope.launch {
            try {
                // 🌐 Step 1 — Search web for context
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.dropLast(1) + ChatMessage(
                            text = "🌐 Searching the web...",
                            isUser = false,
                            isLoading = true
                        )
                    )
                }

                val searchResults = WebSearchService.search(userInput)
//                val searchResults = WebSearchServiceGoogle.search(userInput,BuildConfig.SEARCH_API_KEY)

                // 💉 Step 2 — Build enriched user message with search context
                val enrichedInput = if (searchResults.isNotBlank()) {
                    """
                    Web search results for context:
                    ---
                    $searchResults
                    ---
                    Student question: $userInput
                    """.trimIndent()
                } else {
                    userInput
                }

                // 📜 Step 3 — Add to conversation history
                conversationHistory.add(GroqMessage(role = "user", content = enrichedInput))

                // 🤖 Step 4 — Build full message list with system prompt
                val messages = buildList {
                    add(GroqMessage(role = "system", content = systemPrompt))
                    addAll(conversationHistory)
                }

                // ✉️ Step 5 — Call Groq API
                val reply = GroqApiService.sendMessage(
                    apiKey = BuildConfig.GROQ_API_KEY,
                    messages = messages
                )

                // 📝 Step 6 — Save assistant reply to history
                conversationHistory.add(GroqMessage(role = "assistant", content = reply))

                // Keep history from getting too long (last 20 messages)
                if (conversationHistory.size > 20) {
                    conversationHistory.removeAt(0)
                }

                // ✅ Step 7 — Update UI
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.dropLast(1) + ChatMessage(
                            text = reply,
                            isUser = false
                        )
                    )
                }

            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.dropLast(1) + ChatMessage(
                            text = "⚠️ ${e.localizedMessage ?: "Something went wrong. Please try again."}",
                            isUser = false,
                            isError = true
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    // ── Generate Quiz ─────────────────────────────────────────────────────
    fun generateQuiz(topic: String, difficulty: String = "Medium") {
        val subject = _uiState.value.currentSubject ?: return
        _uiState.update {
            it.copy(
                isGeneratingQuiz = true,
                quizQuestions = emptyList(),
                selectedAnswers = emptyMap(),
                quizSubmitted = false,
                studyMode = StudyMode.QUIZ
            )
        }

        viewModelScope.launch {
            try {
                val prompt = """
                    Generate exactly 5 multiple-choice quiz questions about "$topic" in ${subject.name}.
                    Difficulty: $difficulty
                    
                    You MUST respond ONLY in this exact format, no extra text:
                    
                    Q1: [question]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [brief explanation]
                    ---
                    Q2: [question]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [brief explanation]
                    ---
                    Q3: [question]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [brief explanation]
                    ---
                    Q4: [question]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [brief explanation]
                    ---
                    Q5: [question]
                    A) [option]
                    B) [option]
                    C) [option]
                    D) [option]
                    CORRECT: [A/B/C/D]
                    EXPLAIN: [brief explanation]
                """.trimIndent()

                val reply = GroqApiService.sendMessage(
                    apiKey = BuildConfig.GROQ_API_KEY,
                    messages = listOf(
                        GroqMessage(
                            "system",
                            "You are a quiz generator. Follow the format exactly."
                        ),
                        GroqMessage("user", prompt)
                    )
                )

                val questions = parseQuizResponse(reply)
                _uiState.update {
                    it.copy(quizQuestions = questions, isGeneratingQuiz = false)
                }

            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isGeneratingQuiz = false, studyMode = StudyMode.CHAT)
                }
            }
        }
    }

    private fun parseQuizResponse(raw: String): List<QuizQuestion> {
        val questions = mutableListOf<QuizQuestion>()
        val blocks = raw.split("---").filter { it.contains("Q") }

        for (block in blocks) {
            try {
                val lines = block.trim().lines().filter { it.isNotBlank() }
                val question = lines.firstOrNull { it.matches(Regex("Q\\d+:.*")) }
                    ?.substringAfter(":")?.trim() ?: continue
                val optionA = lines.firstOrNull { it.startsWith("A)") }?.removePrefix("A)")?.trim() ?: ""
                val optionB = lines.firstOrNull { it.startsWith("B)") }?.removePrefix("B)")?.trim() ?: ""
                val optionC = lines.firstOrNull { it.startsWith("C)") }?.removePrefix("C)")?.trim() ?: ""
                val optionD = lines.firstOrNull { it.startsWith("D)") }?.removePrefix("D)")?.trim() ?: ""
                val correctLetter = lines.firstOrNull { it.startsWith("CORRECT:") }
                    ?.removePrefix("CORRECT:")?.trim() ?: "A"
                val explanation = lines.firstOrNull { it.startsWith("EXPLAIN:") }
                    ?.removePrefix("EXPLAIN:")?.trim() ?: ""
                val correctIndex = when (correctLetter.uppercase()) {
                    "A" -> 0; "B" -> 1; "C" -> 2; else -> 3
                }
                questions.add(
                    QuizQuestion(
                        question = question,
                        options = listOf(optionA, optionB, optionC, optionD),
                        correctIndex = correctIndex,
                        explanation = explanation
                    )
                )
            } catch (_: Exception) { }
        }
        return questions
    }

    fun selectAnswer(questionIndex: Int, answerIndex: Int) {
        if (_uiState.value.quizSubmitted) return
        _uiState.update { it.copy(selectedAnswers = it.selectedAnswers + (questionIndex to answerIndex)) }
    }

    fun submitQuiz() = _uiState.update { it.copy(quizSubmitted = true) }

    fun setStudyMode(mode: StudyMode) = _uiState.update { it.copy(studyMode = mode) }

    fun clearChat() {
        conversationHistory.clear()
        val subject = _uiState.value.currentSubject ?: return
        selectSubject(subject)
    }

    private fun addBotMessage(text: String) {
        _uiState.update { it.copy(messages = it.messages + ChatMessage(text = text, isUser = false)) }
    }
}