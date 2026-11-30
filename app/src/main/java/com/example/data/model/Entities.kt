package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_resources")
data class StudyResource(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val subject: String,
    val grade: String,
    val content: String,
    val isDownloaded: Boolean = false,
    val estimatedReadTime: String = "10 mins"
)

@Entity(tableName = "quizzes")
data class Quiz(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val subject: String,
    val grade: String
)

@Entity(tableName = "quiz_questions")
data class QuizQuestion(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val quizId: Int,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctAnswer: String // "A", "B", "C", or "D"
)

@Entity(tableName = "quiz_attempts")
data class QuizAttempt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val studentName: String,
    val quizId: Int,
    val quizTitle: String,
    val subject: String,
    val score: Int,
    val totalQuestions: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "homeworks")
data class Homework(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val subject: String,
    val grade: String,
    val description: String,
    val dueDate: String,
    val postedByUser: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "parent_alerts")
data class ParentAlert(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val studentName: String,
    val parentPhone: String,
    val alertType: String, // "ATTENDANCE", "HOMEWORK STATUS", "EXAM SCHEDULE"
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isSent: Boolean = true
)

@Entity(tableName = "classroom_messages")
data class ClassMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val grade: String,
    val senderName: String,
    val senderRole: String, // "Learner", "Teacher", "Admin"
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "gallery_media")
data class GalleryMedia(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val imageUrl: String,
    val description: String,
    val uploadedBy: String,
    val timestamp: Long = System.currentTimeMillis()
)
