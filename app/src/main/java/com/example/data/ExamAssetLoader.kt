package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ExamAssetLoader {
    @Volatile
    private var cachedPhysicsParts: List<ExamPart>? = null

    @Volatile
    private var cachedGeographyParts: List<ExamPart>? = null

    @Volatile
    private var cachedBiologyParts: List<ExamPart>? = null

    @Volatile
    private var cachedChemistryParts: List<ExamPart>? = null

    @Volatile
    private var cachedEconomicsParts: List<ExamPart>? = null

    @Volatile
    private var cachedHistoryParts: List<ExamPart>? = null

    private val physicsLock = Any()
    private val geographyLock = Any()
    private val biologyLock = Any()
    private val chemistryLock = Any()
    private val economicsLock = Any()
    private val historyLock = Any()

    fun loadPhysicsExams(context: Context): List<ExamPart> {
        cachedPhysicsParts?.let { return it }
        synchronized(physicsLock) {
            cachedPhysicsParts?.let { return it }
            return parseExamAsset(context.applicationContext, "physics_exams.json", "physics").also {
                cachedPhysicsParts = it
            }
        }
    }

    fun loadGeographyExams(context: Context): List<ExamPart> {
        cachedGeographyParts?.let { return it }
        synchronized(geographyLock) {
            cachedGeographyParts?.let { return it }
            return parseExamAsset(context.applicationContext, "geography_exams.json", "geography").also {
                cachedGeographyParts = it
            }
        }
    }

    fun loadBiologyExams(context: Context): List<ExamPart> {
        cachedBiologyParts?.let { return it }
        synchronized(biologyLock) {
            cachedBiologyParts?.let { return it }
            return parseExamAsset(context.applicationContext, "biology_exams.json", "biology").also {
                cachedBiologyParts = it
            }
        }
    }

    fun loadChemistryExams(context: Context): List<ExamPart> {
        cachedChemistryParts?.let { return it }
        synchronized(chemistryLock) {
            cachedChemistryParts?.let { return it }
            return parseExamAsset(context.applicationContext, "chemistry_exams.json", "chemistry").also {
                cachedChemistryParts = it
            }
        }
    }

    fun loadEconomicsExams(context: Context): List<ExamPart> {
        cachedEconomicsParts?.let { return it }
        synchronized(economicsLock) {
            cachedEconomicsParts?.let { return it }
            return parseExamAsset(context.applicationContext, "economics_exams.json", "economics").also {
                cachedEconomicsParts = it
            }
        }
    }

    fun loadHistoryExams(context: Context): List<ExamPart> {
        cachedHistoryParts?.let { return it }
        synchronized(historyLock) {
            cachedHistoryParts?.let { return it }
            return parseExamAsset(context.applicationContext, "history_exams.json", "history").also {
                cachedHistoryParts = it
            }
        }
    }

    private fun parseExamAsset(
        context: Context,
        assetFileName: String,
        defaultSubjectId: String,
    ): List<ExamPart> {
        val jsonText = context.assets.open(assetFileName).bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val examsArray = root.getJSONArray("exams")
        val parts = mutableListOf<ExamPart>()

        for (i in 0 until examsArray.length()) {
            val obj = examsArray.getJSONObject(i)
            val qArray = obj.optJSONArray("questions") ?: JSONArray()
            val questions = mutableListOf<ExamQuestion>()
            for (j in 0 until qArray.length()) {
                val q = qArray.getJSONObject(j)
                val optsArray = q.optJSONArray("options") ?: JSONArray()
                val options = mutableListOf<ExamOption>()
                for (k in 0 until optsArray.length()) {
                    val opt = optsArray.getJSONObject(k)
                    options.add(
                        ExamOption(
                            label = opt.getString("label"),
                            text = opt.getString("text"),
                        )
                    )
                }
                questions.add(
                    ExamQuestion(
                        number = q.getInt("number"),
                        prompt = q.getString("prompt"),
                        options = options,
                        correctAnswer = q.optString("correctAnswer", ""),
                        diagramType = q.optString("diagramType", "").takeIf { it.isNotBlank() },
                        sectionLabel = q.optString("sectionLabel", "").takeIf { it.isNotBlank() },
                        explanation = q.optString("explanation", "").takeIf { it.isNotBlank() },
                    )
                )
            }
            parts.add(
                ExamPart(
                    id = obj.getString("id"),
                    subjectId = obj.optString("subjectId", defaultSubjectId).ifBlank { defaultSubjectId },
                    partNumber = obj.getInt("partNumber"),
                    title = obj.getString("title"),
                    topicSubtitle = obj.getString("topicSubtitle"),
                    pageRange = obj.getString("pageRange"),
                    durationMinutes = obj.getInt("durationMinutes"),
                    isFree = obj.optBoolean("isFree", false),
                    hasOfficialKey = obj.optBoolean("hasOfficialKey", true),
                    isWorksheet = obj.optBoolean("isWorksheet", false),
                    questions = questions,
                )
            )
        }
        return parts
    }
}
