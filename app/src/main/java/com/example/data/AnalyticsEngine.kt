package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class AttemptPoint(
    val attemptNumber: Int,
    val score: Int,
    val totalQuestions: Int,
    val percent: Int,
    val durationSeconds: Int,
    val deltaFromPrevious: Int,
    val completedAtMillis: Long,
)

data class ExamAttemptTimeline(
    val examId: String,
    val examTitle: String,
    val subjectId: String,
    val topicSubtitle: String,
    val attempts: List<AttemptPoint>,
    val firstPercent: Int,
    val latestPercent: Int,
    val bestPercent: Int,
    val averagePercent: Int,
    val improvementDelta: Int,
) {
    val isRetaken: Boolean get() = attempts.size >= 2
}

data class SubjectAnalysisSummary(
    val subjectId: String,
    val subjectName: String,
    val attemptsCount: Int,
    val uniqueExamsCount: Int,
    val averagePercent: Int,
    val bestScoreAveragePercent: Int,
    val hasRetakes: Boolean,
    val retakeImprovementDelta: Int,
    val trendDelta: Int,
    val subjectRank: Int,
    val totalRankedInSubject: Int,
)

data class TopicAdviceItem(
    val examId: String,
    val examTitle: String,
    val subjectId: String,
    val subjectName: String,
    val topic: String,
    val currentPercent: Int,
    val targetPercent: Int,
    val priorityLabel: String, // "HIGH", "MEDIUM", "MAINTAIN"
    val advice: String,
    val attemptsCount: Int,
)

data class StudentAnalyticsDetail(
    val userId: String,
    val fullName: String,
    val grade: Int,
    val stream: String,
    val overallRank: Int,
    val totalRankedStudents: Int,
    val topPercentile: Int,
    val overallAveragePercent: Int,
    val overallImprovementDelta: Int,
    val hasRetakes: Boolean,
    val chronologicalTrendDelta: Int,
    val totalAttempts: Int,
    val uniqueExamsCount: Int,
    val subjectSummaries: List<SubjectAnalysisSummary>,
    val examTimelines: List<ExamAttemptTimeline>,
    val studyAdvice: List<TopicAdviceItem>,
)

data class CohortAnalyticsResult(
    val rankedStudents: List<StudentAnalyticsDetail>,
    val cohortAveragePercent: Int,
    val cohortAverageImprovement: Int,
    val totalAttempts: Int,
    val totalRetakes: Int,
)

object AnalyticsEngine {

    fun subjectDisplayName(subjectId: String): String = when (subjectId.lowercase()) {
        "biology" -> "Biology"
        "chemistry" -> "Chemistry"
        "geography" -> "Geography"
        "economics" -> "Economics"
        "history" -> "History"
        else -> "Physics"
    }

    fun inferSubjectId(examId: String, rawSubjectId: String = ""): String {
        val clean = rawSubjectId.trim().lowercase()
        if (clean == "physics" || clean == "biology" || clean == "chemistry" || clean == "geography" || clean == "economics" || clean == "history") return clean
        return when {
            examId.startsWith("bio_") -> "biology"
            examId.startsWith("chem_") -> "chemistry"
            examId.startsWith("geo_") -> "geography"
            examId.startsWith("econ_") -> "economics"
            examId.startsWith("hist_") -> "history"
            else -> "physics"
        }
    }

    fun attemptPercent(attempt: ExamAttemptRecord): Int {
        if (attempt.totalQuestions <= 0L) return 0
        return ((attempt.score.toDouble() / attempt.totalQuestions.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    /**
     * Computes cohort-wide rankings, per-subject standings, attempt-by-attempt improvement,
     * and topic-specific study advice purely from saved student attempts.
     */
    fun computeCohortAnalytics(
        students: List<StudentProfileRecord>,
        attemptsByUser: Map<String, List<ExamAttemptRecord>>,
        examCatalog: List<ExamPart>,
    ): CohortAnalyticsResult {
        val examById = examCatalog.associateBy { it.id }
        val profileByUid = students.associateBy { it.id.ifBlank { it.userId } }

        // Only students with at least 1 recorded exam attempt receive a cohort rank
        val activeUids = attemptsByUser.entries
            .filter { (_, list) -> list.isNotEmpty() }
            .map { it.key }

        if (activeUids.isEmpty()) {
            return CohortAnalyticsResult(
                rankedStudents = emptyList(),
                cohortAveragePercent = 0,
                cohortAverageImprovement = 0,
                totalAttempts = 0,
                totalRetakes = 0,
            )
        }

        // Intermediate per-student stats before ranking
        data class RawStudentStats(
            val uid: String,
            val fullName: String,
            val grade: Int,
            val stream: String,
            val overallAvg: Int,
            val overallImp: Int,
            val hasRetakes: Boolean,
            val trendDelta: Int,
            val totalAttempts: Int,
            val timelines: List<ExamAttemptTimeline>,
            val rawSubjects: List<SubjectAnalysisSummary>,
            val advice: List<TopicAdviceItem>,
        )

        val rawList = activeUids.map { uid ->
            val profile = profileByUid[uid]
            val ordered = attemptsByUser[uid].orEmpty().sortedWith(
                compareBy<ExamAttemptRecord>(
                    { it.completedAt?.toDate()?.time ?: 0L },
                    { it.id },
                ),
            )
            val allPercents = ordered.map(::attemptPercent)
            val overallAvg = if (allPercents.isNotEmpty()) {
                allPercents.average().roundToInt().coerceIn(0, 100)
            } else 0
            val trendDelta = if (allPercents.size >= 2) {
                (allPercents.last() - allPercents.first()).coerceIn(-100, 100)
            } else 0

            val timelines = ordered
                .groupBy { it.examId }
                .entries
                .map { (examId, examAttempts) ->
                    val part = examById[examId]
                    val subjId = inferSubjectId(examId, examAttempts.first().subjectId)
                    val points = examAttempts.mapIndexed { idx, att ->
                        val pct = attemptPercent(att)
                        val prevPct = if (idx > 0) attemptPercent(examAttempts[idx - 1]) else pct
                        AttemptPoint(
                            attemptNumber = idx + 1,
                            score = att.score.toInt().coerceAtLeast(0),
                            totalQuestions = att.totalQuestions.toInt().coerceAtLeast(1),
                            percent = pct,
                            durationSeconds = att.durationSeconds.toInt().coerceAtLeast(0),
                            deltaFromPrevious = if (idx > 0) pct - prevPct else 0,
                            completedAtMillis = att.completedAt?.toDate()?.time ?: 0L,
                        )
                    }
                    val first = points.first().percent
                    val latest = points.last().percent
                    val best = points.maxOf { it.percent }
                    val avg = points.map { it.percent }.average().roundToInt().coerceIn(0, 100)
                    ExamAttemptTimeline(
                        examId = examId,
                        examTitle = part?.title ?: examAttempts.first().examTitle.ifBlank { examId },
                        subjectId = subjId,
                        topicSubtitle = part?.topicSubtitle ?: "${subjectDisplayName(subjId)} Practice",
                        attempts = points,
                        firstPercent = first,
                        latestPercent = latest,
                        bestPercent = best,
                        averagePercent = avg,
                        improvementDelta = (latest - first).coerceIn(-100, 100),
                    )
                }
                .sortedWith(
                    compareBy<ExamAttemptTimeline>(
                        { subjectOrder(it.subjectId) },
                        { examById[it.examId]?.partNumber ?: 999 },
                        { it.examId },
                    ),
                )

            val retakenTimelines = timelines.filter { it.isRetaken }
            val hasRetakes = retakenTimelines.isNotEmpty()
            val overallImp = if (hasRetakes) {
                retakenTimelines.map { it.improvementDelta }.average().roundToInt().coerceIn(-100, 100)
            } else 0

            val rawSubjects = listOf("physics", "biology", "chemistry", "geography", "economics", "history").mapNotNull { subjId ->
                val subjAttempts = ordered.filter { inferSubjectId(it.examId, it.subjectId) == subjId }
                if (subjAttempts.isEmpty()) return@mapNotNull null
                val subjTimelines = timelines.filter { it.subjectId == subjId }
                val subjPercents = subjAttempts.map(::attemptPercent)
                val subjAvg = subjPercents.average().roundToInt().coerceIn(0, 100)
                val subjBestAvg = subjTimelines.map { it.bestPercent }.average().roundToInt().coerceIn(0, 100)
                val subjRetakes = subjTimelines.filter { it.isRetaken }
                val subjHasRetakes = subjRetakes.isNotEmpty()
                val subjRetakeImp = if (subjHasRetakes) {
                    subjRetakes.map { it.improvementDelta }.average().roundToInt().coerceIn(-100, 100)
                } else 0
                val subjTrend = if (subjPercents.size >= 2) {
                    (subjPercents.last() - subjPercents.first()).coerceIn(-100, 100)
                } else 0
                SubjectAnalysisSummary(
                    subjectId = subjId,
                    subjectName = subjectDisplayName(subjId),
                    attemptsCount = subjAttempts.size,
                    uniqueExamsCount = subjTimelines.size,
                    averagePercent = subjAvg,
                    bestScoreAveragePercent = subjBestAvg,
                    hasRetakes = subjHasRetakes,
                    retakeImprovementDelta = subjRetakeImp,
                    trendDelta = subjTrend,
                    subjectRank = 1,
                    totalRankedInSubject = 1,
                )
            }

            val advice = buildStudyAdvice(timelines)

            RawStudentStats(
                uid = uid,
                fullName = profile?.fullName?.takeIf { it.isNotBlank() } ?: "Student",
                grade = (profile?.grade?.toInt() ?: 12).coerceIn(9, 12),
                stream = profile?.stream ?: StreamType.NATURAL.id,
                overallAvg = overallAvg,
                overallImp = overallImp,
                hasRetakes = hasRetakes,
                trendDelta = trendDelta,
                totalAttempts = ordered.size,
                timelines = timelines,
                rawSubjects = rawSubjects,
                advice = advice,
            )
        }

        // Standard competition rank per subject (1, 2, 2, 4) based on subject averagePercent
        val subjectRankLookup = mutableMapOf<Pair<String, String>, Pair<Int, Int>>()
        listOf("physics", "biology", "chemistry", "geography", "economics", "history").forEach { subjId ->
            val participants = rawList
                .mapNotNull { st ->
                    st.rawSubjects.firstOrNull { it.subjectId == subjId }?.let { st.uid to it.averagePercent }
                }
                .sortedByDescending { it.second }
            val total = participants.size
            var prevScore = -1
            var currentRank = 0
            participants.forEachIndexed { idx, (uid, avg) ->
                if (avg != prevScore) {
                    currentRank = idx + 1
                    prevScore = avg
                }
                subjectRankLookup[uid to subjId] = currentRank to total
            }
        }

        // Overall ranking (standard competition rank by overallAveragePercent descending)
        val sortedOverall = rawList.sortedWith(
            compareByDescending<RawStudentStats> { it.overallAvg }
                .thenByDescending { it.overallImp }
                .thenByDescending { it.totalAttempts }
                .thenBy { it.fullName.lowercase() },
        )
        val totalRanked = sortedOverall.size
        var prevAvg = -1
        var overallRank = 0

        val rankedStudents = sortedOverall.mapIndexed { idx, st ->
            if (st.overallAvg != prevAvg) {
                overallRank = idx + 1
                prevAvg = st.overallAvg
            }
            val topPct = if (totalRanked <= 1) 1 else {
                ((overallRank.toDouble() / totalRanked.toDouble()) * 100.0).roundToInt().coerceIn(1, 100)
            }
            val rankedSubjects = st.rawSubjects.map { s ->
                val (sRank, sTotal) = subjectRankLookup[st.uid to s.subjectId] ?: (1 to 1)
                s.copy(subjectRank = sRank, totalRankedInSubject = sTotal)
            }
            StudentAnalyticsDetail(
                userId = st.uid,
                fullName = st.fullName,
                grade = st.grade,
                stream = st.stream,
                overallRank = overallRank,
                totalRankedStudents = totalRanked,
                topPercentile = topPct,
                overallAveragePercent = st.overallAvg,
                overallImprovementDelta = st.overallImp,
                hasRetakes = st.hasRetakes,
                chronologicalTrendDelta = st.trendDelta,
                totalAttempts = st.totalAttempts,
                uniqueExamsCount = st.timelines.size,
                subjectSummaries = rankedSubjects,
                examTimelines = st.timelines,
                studyAdvice = st.advice,
            )
        }

        val cohortAvg = rankedStudents.map { it.overallAveragePercent }.average().roundToInt().coerceIn(0, 100)
        val studentsWithRetakes = rankedStudents.filter { it.hasRetakes }
        val cohortImp = if (studentsWithRetakes.isNotEmpty()) {
            studentsWithRetakes.map { it.overallImprovementDelta }.average().roundToInt().coerceIn(-100, 100)
        } else 0
        val totalAttempts = rankedStudents.sumOf { it.totalAttempts }
        val totalRetakes = rankedStudents.sumOf { st ->
            st.examTimelines.sumOf { (it.attempts.size - 1).coerceAtLeast(0) }
        }

        return CohortAnalyticsResult(
            rankedStudents = rankedStudents,
            cohortAveragePercent = cohortAvg,
            cohortAverageImprovement = cohortImp,
            totalAttempts = totalAttempts,
            totalRetakes = totalRetakes,
        )
    }

    /**
     * Generates prioritized, concrete study recommendations from the student's lowest-scoring
     * exam topics (using each exam's real curriculum topicSubtitle).
     */
    fun buildStudyAdvice(timelines: List<ExamAttemptTimeline>): List<TopicAdviceItem> {
        if (timelines.isEmpty()) return emptyList()

        val sortedByWeakest = timelines.sortedWith(
            compareBy<ExamAttemptTimeline>({ it.averagePercent }, { it.latestPercent }, { -it.attempts.size }),
        )

        val focusItems = sortedByWeakest.take(5).map { tl ->
            val cleanTopic = tl.topicSubtitle
                .replace(Regex("^Q\\d+[–-]\\d+\\s*•\\s*"), "")
                .trim()
                .ifBlank { tl.examTitle }
            val subjName = subjectDisplayName(tl.subjectId)
            val pct = tl.averagePercent
            val priority = when {
                pct < 60 -> "HIGH"
                pct < 80 -> "MEDIUM"
                else -> "MAINTAIN"
            }
            val target = when {
                pct < 50 -> 70
                pct < 65 -> 80
                pct < 80 -> 88
                else -> 95
            }
            val advice = when {
                pct < 60 && tl.isRetaken && tl.improvementDelta > 0 ->
                    "You improved by +${tl.improvementDelta}% on $cleanTopic! Review the wrong-answer PDF and retake once more to cross $target%."
                pct < 60 ->
                    "Focus first on $cleanTopic in $subjName. Review core concepts and missed explanations, then retake ${tl.examTitle} aiming for $target%."
                pct < 80 && tl.improvementDelta < 0 ->
                    "Your latest attempt dropped on $cleanTopic. Re-read the key formulas/notes and practice missed questions before another timed run."
                pct < 80 ->
                    "Solid progress on $cleanTopic — review the remaining tricky items in ${tl.examTitle} to push past $target%."
                else ->
                    "Strong mastery of $cleanTopic ($pct%)! Keep it sharp with a timed mock test to stay exam-ready."
            }
            TopicAdviceItem(
                examId = tl.examId,
                examTitle = tl.examTitle,
                subjectId = tl.subjectId,
                subjectName = subjName,
                topic = cleanTopic,
                currentPercent = pct,
                targetPercent = target,
                priorityLabel = priority,
                advice = advice,
                attemptsCount = tl.attempts.size,
            )
        }
        return focusItems
    }

    fun serializeDetailToJson(detail: StudentAnalyticsDetail): String {
        val root = JSONObject()
        val subjectsArr = JSONArray()
        detail.subjectSummaries.forEach { s ->
            subjectsArr.put(
                JSONObject().apply {
                    put("subjectId", s.subjectId)
                    put("subjectName", s.subjectName)
                    put("attemptsCount", s.attemptsCount)
                    put("uniqueExamsCount", s.uniqueExamsCount)
                    put("averagePercent", s.averagePercent)
                    put("bestScoreAveragePercent", s.bestScoreAveragePercent)
                    put("hasRetakes", s.hasRetakes)
                    put("retakeImprovementDelta", s.retakeImprovementDelta)
                    put("trendDelta", s.trendDelta)
                    put("subjectRank", s.subjectRank)
                    put("totalRankedInSubject", s.totalRankedInSubject)
                },
            )
        }
        root.put("subjects", subjectsArr)

        val examsArr = JSONArray()
        detail.examTimelines.take(40).forEach { tl ->
            val ptsArr = JSONArray()
            tl.attempts.takeLast(12).forEach { p ->
                ptsArr.put(
                    JSONObject().apply {
                        put("n", p.attemptNumber)
                        put("s", p.score)
                        put("t", p.totalQuestions)
                        put("p", p.percent)
                        put("d", p.durationSeconds)
                        put("dp", p.deltaFromPrevious)
                        put("ts", p.completedAtMillis)
                    },
                )
            }
            examsArr.put(
                JSONObject().apply {
                    put("examId", tl.examId)
                    put("examTitle", tl.examTitle.take(120))
                    put("subjectId", tl.subjectId)
                    put("topic", tl.topicSubtitle.take(160))
                    put("first", tl.firstPercent)
                    put("latest", tl.latestPercent)
                    put("best", tl.bestPercent)
                    put("avg", tl.averagePercent)
                    put("imp", tl.improvementDelta)
                    put("pts", ptsArr)
                },
            )
        }
        root.put("exams", examsArr)

        val adviceArr = JSONArray()
        detail.studyAdvice.take(5).forEach { a ->
            adviceArr.put(
                JSONObject().apply {
                    put("examId", a.examId)
                    put("examTitle", a.examTitle.take(120))
                    put("subjectId", a.subjectId)
                    put("subjectName", a.subjectName)
                    put("topic", a.topic.take(160))
                    put("current", a.currentPercent)
                    put("target", a.targetPercent)
                    put("priority", a.priorityLabel)
                    put("advice", a.advice.take(360))
                    put("attempts", a.attemptsCount)
                },
            )
        }
        root.put("advice", adviceArr)

        return root.toString()
    }

    fun deserializeReportRecord(record: StudentReportRecord): StudentAnalyticsDetail {
        val subjects = mutableListOf<SubjectAnalysisSummary>()
        val exams = mutableListOf<ExamAttemptTimeline>()
        val advice = mutableListOf<TopicAdviceItem>()

        try {
            val root = JSONObject(record.reportJson)
            root.optJSONArray("subjects")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    subjects.add(
                        SubjectAnalysisSummary(
                            subjectId = o.optString("subjectId", "physics"),
                            subjectName = o.optString("subjectName", "Physics"),
                            attemptsCount = o.optInt("attemptsCount", 0),
                            uniqueExamsCount = o.optInt("uniqueExamsCount", 0),
                            averagePercent = o.optInt("averagePercent", 0).coerceIn(0, 100),
                            bestScoreAveragePercent = o.optInt("bestScoreAveragePercent", 0).coerceIn(0, 100),
                            hasRetakes = o.optBoolean("hasRetakes", false),
                            retakeImprovementDelta = o.optInt("retakeImprovementDelta", 0).coerceIn(-100, 100),
                            trendDelta = o.optInt("trendDelta", 0).coerceIn(-100, 100),
                            subjectRank = o.optInt("subjectRank", 1).coerceAtLeast(1),
                            totalRankedInSubject = o.optInt("totalRankedInSubject", 1).coerceAtLeast(1),
                        ),
                    )
                }
            }
            root.optJSONArray("exams")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val pts = mutableListOf<AttemptPoint>()
                    o.optJSONArray("pts")?.let { pArr ->
                        for (j in 0 until pArr.length()) {
                            val po = pArr.getJSONObject(j)
                            pts.add(
                                AttemptPoint(
                                    attemptNumber = po.optInt("n", j + 1),
                                    score = po.optInt("s", 0),
                                    totalQuestions = po.optInt("t", 1).coerceAtLeast(1),
                                    percent = po.optInt("p", 0).coerceIn(0, 100),
                                    durationSeconds = po.optInt("d", 0).coerceAtLeast(0),
                                    deltaFromPrevious = po.optInt("dp", 0).coerceIn(-100, 100),
                                    completedAtMillis = po.optLong("ts", 0L),
                                ),
                            )
                        }
                    }
                    exams.add(
                        ExamAttemptTimeline(
                            examId = o.optString("examId"),
                            examTitle = o.optString("examTitle"),
                            subjectId = o.optString("subjectId", "physics"),
                            topicSubtitle = o.optString("topic"),
                            attempts = pts,
                            firstPercent = o.optInt("first", 0).coerceIn(0, 100),
                            latestPercent = o.optInt("latest", 0).coerceIn(0, 100),
                            bestPercent = o.optInt("best", 0).coerceIn(0, 100),
                            averagePercent = o.optInt("avg", 0).coerceIn(0, 100),
                            improvementDelta = o.optInt("imp", 0).coerceIn(-100, 100),
                        ),
                    )
                }
            }
            root.optJSONArray("advice")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    advice.add(
                        TopicAdviceItem(
                            examId = o.optString("examId"),
                            examTitle = o.optString("examTitle"),
                            subjectId = o.optString("subjectId", "physics"),
                            subjectName = o.optString("subjectName", "Physics"),
                            topic = o.optString("topic"),
                            currentPercent = o.optInt("current", 0).coerceIn(0, 100),
                            targetPercent = o.optInt("target", 80).coerceIn(0, 100),
                            priorityLabel = o.optString("priority", "MEDIUM"),
                            advice = o.optString("advice"),
                            attemptsCount = o.optInt("attempts", 1).coerceAtLeast(1),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            // Gracefully return partial summary fields even if nested JSON fails to parse
        }

        val totalRanked = record.totalRankedStudents.toInt().coerceAtLeast(1)
        val rank = record.overallRank.toInt().coerceIn(1, totalRanked)
        val topPct = if (totalRanked <= 1) 1 else {
            ((rank.toDouble() / totalRanked.toDouble()) * 100.0).roundToInt().coerceIn(1, 100)
        }

        return StudentAnalyticsDetail(
            userId = record.userId,
            fullName = "My Analysis",
            grade = 12,
            stream = StreamType.NATURAL.id,
            overallRank = rank,
            totalRankedStudents = totalRanked,
            topPercentile = topPct,
            overallAveragePercent = record.overallAveragePercent.toInt().coerceIn(0, 100),
            overallImprovementDelta = record.overallImprovementDelta.toInt().coerceIn(-100, 100),
            hasRetakes = exams.any { it.isRetaken },
            chronologicalTrendDelta = record.chronologicalTrendDelta.toInt().coerceIn(-100, 100),
            totalAttempts = record.totalAttempts.toInt().coerceAtLeast(0),
            uniqueExamsCount = record.uniqueExamsCount.toInt().coerceAtLeast(0),
            subjectSummaries = subjects,
            examTimelines = exams,
            studyAdvice = advice,
        )
    }

    private fun subjectOrder(subjectId: String): Int = when (subjectId.lowercase()) {
        "physics" -> 0
        "biology" -> 1
        "chemistry" -> 2
        "geography" -> 3
        "economics" -> 4
        "history" -> 5
        else -> 6
    }
}
