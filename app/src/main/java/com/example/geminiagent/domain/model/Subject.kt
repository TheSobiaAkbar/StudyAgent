package com.example.geminiagent.domain.model

data class Subject(
    val id: String,
    val name: String,
    val emoji: String,
    val color: Long,
    val topics: List<String>
)

val ALL_SUBJECTS = listOf(
    Subject(
        id = "math",
        name = "Mathematics",
        emoji = "📐",
        color = 0xFF6750A4,
        topics = listOf("Algebra", "Calculus", "Geometry", "Statistics", "Trigonometry")
    ),
    Subject(
        id = "science",
        name = "Science",
        emoji = "🔬",
        color = 0xFF00897B,
        topics = listOf("Physics", "Chemistry", "Biology", "Astronomy", "Ecology")
    ),
    Subject(
        id = "history",
        name = "History",
        emoji = "🏛️",
        color = 0xFFBF6900,
        topics = listOf("World War II", "Ancient Rome", "Industrial Revolution", "Cold War")
    ),
    Subject(
        id = "programming",
        name = "Programming",
        emoji = "💻",
        color = 0xFF1565C0,
        topics = listOf("Kotlin", "Python", "Data Structures", "Algorithms", "Android Dev")
    ),
    Subject(
        id = "language",
        name = "Languages",
        emoji = "🌍",
        color = 0xFFC62828,
        topics = listOf("Grammar", "Vocabulary", "Essay Writing", "Literature")
    ),
    Subject(
        id = "economics",
        name = "Economics",
        emoji = "📈",
        color = 0xFF2E7D32,
        topics = listOf("Microeconomics", "Macroeconomics", "Finance", "Markets")
    )
)