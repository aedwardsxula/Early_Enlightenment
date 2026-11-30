package com.example.tripplethreat

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tripplethreat.ui.theme.LightBlueBackground
import com.example.tripplethreat.ui.theme.TrippleThreatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private var baseTimeMillis: Long = System.currentTimeMillis()
private var timestampStepCounter: Long = 0L

fun getCurrentTimestamp(pattern: String = "h:mm:ss a"): String {
    val timeForStep = baseTimeMillis + (timestampStepCounter * 5 * 60 * 1000L)
    timestampStepCounter++
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeForStep))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TrippleThreatTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LightBlueBackground
                ) {
                    AppRoot()
                }
            }
        }
    }
}

enum class AppScreen {
    WELCOME,
    DASHBOARD
}

enum class DashboardTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    FEELINGS("Feelings", Icons.Default.Face),
    JOURNAL("Journal", Icons.Default.Book),
    STEPS("Steps", Icons.Default.Checklist),
    LESSONS("Lessons", Icons.AutoMirrored.Filled.MenuBook),
    AI_TUTOR("AI Tutor", Icons.Default.SmartToy)
}

enum class CheckInStep {
    IDLE,
    FORM,
    REFLECTION
}

data class ApiNinjaQuote(
    val quote: String,
    val author: String,
    val category: String = ""
)

data class ChatMessage(
    val sender: String,
    val text: String,
    val timestamp: String = getCurrentTimestamp("h:mm:ss a")
)

data class ActiveGoal(
    val text: String,
    val timestamp: String = getCurrentTimestamp("h:mm a")
)

data class LessonActivity(
    val topicTitle: String,
    val category: String,
    val timestamp: String = getCurrentTimestamp("h:mm a")
)

data class EncouragementRecord(
    val message: String,
    val timestamp: String = getCurrentTimestamp("h:mm:ss a"),
    val triggerSource: String = "Manual"
)

val encouragementPool = listOf(
    "You are capable of achieving amazing things!",
    "Every small step brings you closer to your wellness goals.",
    "Believe in yourself and keep pushing forward!",
    "Your dedication and mindfulness are truly inspiring.",
    "Take a deep breath; you are doing fantastic!",
    "Challenges are just stepping stones for your personal growth.",
    "Celebrate your progress today, no matter how small!",
    "You possess the inner strength to overcome any difficulty."
)

suspend fun fetchQuotesFromApiNinjas(apiKey: String): List<ApiNinjaQuote> = withContext(Dispatchers.IO) {
    val quotes = mutableListOf<ApiNinjaQuote>()
    val url = URL("https://api.api-ninjas.com/v1/quotes")
    if (apiKey.isNotBlank()) {
        repeat(5) {
            try {
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("X-Api-Key", apiKey)
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                if (connection.responseCode in 200..299) {
                    val text = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { it.readText() }
                    val jsonArray = JSONArray(text)
                    if (jsonArray.length() > 0) {
                        val obj = jsonArray.getJSONObject(0)
                        quotes.add(ApiNinjaQuote(
                            quote = obj.optString("quote", ""),
                            author = obj.optString("author", "Unknown"),
                            category = obj.optString("category", "")
                        ))
                    }
                }
                connection.disconnect()
            } catch (_: Exception) {}
        }
    }
    if (quotes.size < 5) {
        val fallbackPool = listOf(
            ApiNinjaQuote("Success is not final, failure is not fatal: it is the courage to continue that counts.", "Winston Churchill"),
            ApiNinjaQuote("Believe you can and you're halfway there.", "Theodore Roosevelt"),
            ApiNinjaQuote("It is during our darkest moments that we must focus to see the light.", "Aristotle"),
            ApiNinjaQuote("Success usually comes to those who are too busy to be looking for it.", "Henry David Thoreau"),
            ApiNinjaQuote("The only limit to our realization of tomorrow will be our doubts of today.", "Franklin D. Roosevelt"),
            ApiNinjaQuote("Act as if what you do makes a difference. It does.", "William James"),
            ApiNinjaQuote("What you do today can improve all your tomorrows.", "Ralph Marston")
        )
        quotes.addAll(fallbackPool.shuffled().take(5 - quotes.size))
    }
    quotes.take(5)
}

fun extractTop5Keywords(quotes: List<ApiNinjaQuote>): List<String> {
    val stopWords = setOf("the", "and", "a", "of", "to", "in", "is", "it", "you", "that", "was", "for", "on", "are", "with", "as", "i", "his", "they", "be", "at", "one", "have", "this", "from", "or", "had", "by", "not", "word", "but", "what", "some", "we", "can", "out", "other", "were", "all", "there", "when", "up", "use", "your", "how", "said", "an", "each", "she", "which", "do", "their", "time", "if", "will", "way", "about", "many", "then", "them", "write", "would", "like", "so", "these", "her", "long", "make", "thing", "see", "him", "two", "has", "look", "more", "day", "could", "go", "come", "did", "number", "sound", "no", "most", "people", "my", "over", "know", "water", "than", "call", "first", "who", "may", "down", "side", "been", "now", "find", "any", "new", "work", "part", "take", "get", "place", "made", "live", "where", "after", "back", "little", "only", "round", "man", "year", "came", "show", "every", "good", "me", "give", "our", "under", "name", "very", "through", "just", "form", "sentence", "great", "think", "say", "help", "low", "line", "differ")
    val wordCounts = mutableMapOf<String, Int>()
    for (q in quotes) {
        val words = q.quote.lowercase().replace(Regex("[^a-zA-Z0-9\\s]"), "").split(Regex("\\s+")).filter { it.length >= 3 && !stopWords.contains(it) }
        for (w in words) wordCounts[w] = (wordCounts[w] ?: 0) + 1
    }
    val sorted = wordCounts.entries.sortedByDescending { it.value }.map { it.key }
    return if (sorted.size >= 5) sorted.take(5) else (sorted + listOf("courage", "success", "future", "moments", "doubts")).distinct().take(5)
}

fun findBestMatchingQuote(selectedKeywords: Set<String>, quotes: List<ApiNinjaQuote>): ApiNinjaQuote {
    if (quotes.isEmpty()) return ApiNinjaQuote("Believe you can and you're halfway there.", "Theodore Roosevelt")
    var bestQuote = quotes.first()
    var maxMatchCount = -1
    for (q in quotes) {
        val textLower = q.quote.lowercase()
        val matches = selectedKeywords.count { textLower.contains(it.lowercase()) }
        if (matches > maxMatchCount) {
            maxMatchCount = matches
            bestQuote = q
        }
    }
    return bestQuote
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val dao = remember { AppDatabase.getDatabase(context).appDao() }
    
    val checkInHistory by dao.getAllCheckIns().collectAsState(initial = emptyList())
    val journalHistory by dao.getAllJournalEntries().collectAsState(initial = emptyList())
    val quoteGoals by dao.getAllQuoteGoals().collectAsState(initial = emptyList())

    var currentScreen by remember { mutableStateOf(AppScreen.WELCOME) }
    var activeSelfCareGoal by remember { mutableStateOf<ActiveGoal?>(null) }
    var activeFeelings by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentAffirmation by remember { mutableStateOf("I am capable, resilient, and taking positive steps toward my wellness.") }
    val lessonHistory = remember { mutableStateListOf<LessonActivity>() }

    var currentEncouragement by remember {
        mutableStateOf(EncouragementRecord(message = encouragementPool.first(), timestamp = getCurrentTimestamp("h:mm:ss a"), triggerSource = "Initial"))
    }
    var encouragementViewCount by remember { mutableIntStateOf(1) }
    val coroutineScope = rememberCoroutineScope()

    fun triggerNewEncouragement(source: String = "Step Completion") {
        val nextMsg = encouragementPool.filter { it != currentEncouragement.message }.random()
        currentEncouragement = EncouragementRecord(message = nextMsg, timestamp = getCurrentTimestamp("h:mm:ss a"), triggerSource = source)
        encouragementViewCount++
    }

    Surface(modifier = Modifier.fillMaxSize(), color = LightBlueBackground) {
        when (currentScreen) {
            AppScreen.WELCOME -> {
                HomeScreen(
                    onStartLearning = { currentScreen = AppScreen.DASHBOARD },
                    dao = dao,
                    checkInHistory = checkInHistory,
                    quoteGoals = quoteGoals,
                    activeFeelings = activeFeelings,
                    onAddCheckIn = { record -> 
                        coroutineScope.launch { dao.insertCheckIn(record) }
                        triggerNewEncouragement("Completed Check-in Step")
                    },
                    activeSelfCareGoal = activeSelfCareGoal,
                    currentEncouragement = currentEncouragement,
                    encouragementViewCount = encouragementViewCount,
                    onGetNewEncouragement = { triggerNewEncouragement("Button Click") }
                )
            }
            AppScreen.DASHBOARD -> {
                MainDashboardScreen(
                    onNavigateHome = { currentScreen = AppScreen.WELCOME },
                    dao = dao,
                    checkInHistory = checkInHistory,
                    journalHistory = journalHistory,
                    activeFeelings = activeFeelings,
                    onFeelingsChanged = { activeFeelings = it },
                    activeSelfCareGoal = activeSelfCareGoal,
                    onSelectGoal = { goal ->
                        activeSelfCareGoal = goal
                        triggerNewEncouragement("Set Active Goal Step")
                    },
                    currentAffirmation = currentAffirmation,
                    onAffirmationChange = { currentAffirmation = it },
                    lessonHistory = lessonHistory,
                    onCompleteLesson = { activity ->
                        lessonHistory.add(0, activity)
                        triggerNewEncouragement("Completed Lesson Step")
                    },
                    currentEncouragement = currentEncouragement,
                    encouragementViewCount = encouragementViewCount,
                    onGetNewEncouragement = { triggerNewEncouragement("Button Click") }
                )
            }
        }
    }
}

@Composable
fun FlipCard(quoteGoal: QuoteGoalEntity) {
    var flipped by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(targetValue = if (flipped) 180f else 0f, animationSpec = tween(500), label = "flip")
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clickable { flipped = !flipped }
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (rotation <= 90f) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Daily Quote (Tap to Flip)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("\"${quoteGoal.quoteText}\"", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("— ${quoteGoal.quoteAuthor}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            } else {
                Column(modifier = Modifier
                    .padding(16.dp)
                    .graphicsLayer { rotationY = 180f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Suggested Goal (Tap to Flip)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.7f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(quoteGoal.goalSuggestion, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    onStartLearning: () -> Unit,
    dao: AppDao,
    checkInHistory: List<CheckInRecordEntity>,
    quoteGoals: List<QuoteGoalEntity>,
    activeFeelings: Set<String>,
    onAddCheckIn: (CheckInRecordEntity) -> Unit,
    activeSelfCareGoal: ActiveGoal?,
    currentEncouragement: EncouragementRecord?,
    encouragementViewCount: Int,
    onGetNewEncouragement: () -> Unit
) {
    var checkInStep by remember { mutableStateOf(CheckInStep.IDLE) }
    var userThought by remember { mutableStateOf("") }
    var reflectionText by remember { mutableStateOf("") }
    var fetchedQuotes by remember { mutableStateOf<List<ApiNinjaQuote>>(emptyList()) }
    var extractedKeywords by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedKeywords by remember { mutableStateOf(setOf<String>()) }
    var matchingQuote by remember { mutableStateOf<ApiNinjaQuote?>(null) }
    var isLoadingQuotes by remember { mutableStateOf(false) }
    var isLoadingReflection by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        lateinit var speech: TextToSpeech
        speech = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) speech.language = Locale.US }
        tts = speech
        onDispose { speech.stop(); speech.shutdown() }
    }

    LaunchedEffect(quoteGoals, activeFeelings) {
        val today = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
        if (quoteGoals.none { it.timestamp.startsWith(today) }) {
            try {
                val past = quoteGoals.take(10).joinToString { it.quoteText }
                val prompt = "Generate a motivational quote and a small self-care goal based on feelings: ${activeFeelings.joinToString()}. Do not use these past quotes: $past. Format the response exactly as: Quote: [quote] | Author: [author] | Goal: [goal]"
                val res = queryCloudflareAI(prompt)
                val parts = res.split("|")
                var q = "Believe you can and you're halfway there."
                var a = "Theodore Roosevelt"
                var g = "Take a moment to breathe."
                for (part in parts) {
                    if (part.trim().startsWith("Quote:", ignoreCase = true)) q = part.substringAfter("Quote:").trim()
                    if (part.trim().startsWith("Author:", ignoreCase = true)) a = part.substringAfter("Author:").trim()
                    if (part.trim().startsWith("Goal:", ignoreCase = true)) g = part.substringAfter("Goal:").trim()
                }
                dao.insertQuoteGoal(QuoteGoalEntity(quoteText = q, quoteAuthor = a, goalSuggestion = g, timestamp = getCurrentTimestamp("MMM dd, yyyy 'at' h:mm:ss a")))
            } catch (e: Exception) {}
        }
    }

    fun toggleSpeech(text: String) {
        val s = tts ?: return
        if (s.isSpeaking) { s.stop(); isSpeaking = false } 
        else { s.speak(text, TextToSpeech.QUEUE_FLUSH, null, "Affirmations"); isSpeaking = true }
    }

    Box(modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(24.dp)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Early Enlightenment", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Your Mindful AI Companion", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(24.dp))

            quoteGoals.firstOrNull()?.let { currentDailyQuote ->
                FlipCard(currentDailyQuote)
                Spacer(modifier = Modifier.height(20.dp))
            }

            when (checkInStep) {
                CheckInStep.IDLE -> {
                    currentEncouragement?.let { enc ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AutoAwesome, "Encouragement", tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Daily Encouragement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("Viewed: $encouragementViewCount") }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("\"${enc.message}\"", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Timestamp: ${enc.timestamp} (${enc.triggerSource})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f))
                                    TextButton(onClick = onGetNewEncouragement) { Text("New Encouragement") }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isLoadingQuotes) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Fetching quotes & keywords...", style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Button(
                            onClick = {
                                isLoadingQuotes = true
                                coroutineScope.launch {
                                    val apiKey = try { File("API_KEY.txt").readText().trim() } catch (_: Exception) { "" }
                                    val quotes = fetchQuotesFromApiNinjas(apiKey)
                                    val topWords = extractTop5Keywords(quotes)
                                    fetchedQuotes = quotes
                                    extractedKeywords = topWords
                                    selectedKeywords = emptySet()
                                    isLoadingQuotes = false
                                    checkInStep = CheckInStep.FORM
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Begin your check-in", style = MaterialTheme.typography.titleLarge)
                        }
                    }

                    activeSelfCareGoal?.let { goal ->
                        Spacer(modifier = Modifier.height(16.dp))
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Active Goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Badge { Text(goal.timestamp) }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(goal.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }

                    if (checkInHistory.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("My Past Check-Ins History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                checkInHistory.take(3).forEach { record ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = LightBlueBackground),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("Check-in Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                Badge { Text(record.timestamp) }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("\"${record.thought}\"", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(record.reflection, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedButton(onClick = onStartLearning, modifier = Modifier.fillMaxWidth()) { Text("Open Dashboard") }
                }

                CheckInStep.FORM -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text("What's been on your mind?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Express your thoughts freely below.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedTextField(
                                value = userThought, onValueChange = { userThought = it },
                                placeholder = { Text("Type what you are feeling or thinking...") },
                                modifier = Modifier.fillMaxWidth().height(140.dp),
                                enabled = !isLoadingReflection
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Select any 3 keywords from quotes (${selectedKeywords.size}/3):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            val rows = extractedKeywords.chunked(3)
                            rows.forEach { rowKw ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowKw.forEach { keyword ->
                                        val isSelected = selectedKeywords.contains(keyword)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedKeywords = if (isSelected) selectedKeywords - keyword
                                                else if (selectedKeywords.size < 3) selectedKeywords + keyword else selectedKeywords
                                            },
                                            label = { Text(keyword) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            if (isLoadingReflection) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = { checkInStep = CheckInStep.IDLE }, modifier = Modifier.weight(1f), enabled = !isLoadingReflection) { Text("Back") }
                                Button(
                                    onClick = {
                                        if (userThought.isNotBlank() && selectedKeywords.size == 3 && !isLoadingReflection) {
                                            isLoadingReflection = true
                                            coroutineScope.launch {
                                                matchingQuote = findBestMatchingQuote(selectedKeywords, fetchedQuotes)
                                                val prompt = "Provide a warm, supportive 2-sentence reflection for someone who expressed: '${userThought.trim()}' and selected keywords: ${selectedKeywords.joinToString()}."
                                                try {
                                                    reflectionText = queryCloudflareAI(prompt)
                                                } catch (_: Exception) {
                                                    reflectionText = "Thank you for sharing your thoughts: '${userThought.trim()}'. It takes self-awareness to express how you feel. Take a gentle breath and acknowledge your efforts today."
                                                } finally {
                                                    isLoadingReflection = false
                                                    checkInStep = CheckInStep.REFLECTION
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1.5f),
                                    enabled = userThought.isNotBlank() && selectedKeywords.size == 3 && !isLoadingReflection
                                ) { Text("Prepare Reflection") }
                            }
                        }
                    }
                }

                CheckInStep.REFLECTION -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text("Your Personal Reflection", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(colors = CardDefaults.cardColors(containerColor = LightBlueBackground), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("What you shared:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("\"$userThought\"", style = MaterialTheme.typography.bodyLarge)
                                    if (selectedKeywords.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("Selected Keywords: ${selectedKeywords.joinToString(", ")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            matchingQuote?.let { q ->
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.FormatQuote, "Quote", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Matching Quote:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("\"${q.quote}\"", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("— ${q.author}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                                        Spacer(modifier = Modifier.height(10.dp))
                                        OutlinedButton(onClick = { toggleSpeech("${q.quote}. $reflectionText") }, modifier = Modifier.fillMaxWidth()) {
                                            Icon(if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isSpeaking) "Stop Audio" else "Listen Aloud")
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                            
                            OutlinedTextField(
                                value = reflectionText,
                                onValueChange = { reflectionText = it },
                                label = { Text("Reflection Insight (Feel free to correct)") },
                                modifier = Modifier.fillMaxWidth().height(150.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    val record = CheckInRecordEntity(
                                        thought = userThought,
                                        reflection = reflectionText,
                                        keywords = selectedKeywords.joinToString(","),
                                        quoteText = matchingQuote?.quote,
                                        quoteAuthor = matchingQuote?.author,
                                        timestamp = getCurrentTimestamp("MMM dd, yyyy 'at' h:mm:ss a")
                                    )
                                    onAddCheckIn(record)
                                    userThought = ""; reflectionText = ""; selectedKeywords = emptySet(); matchingQuote = null
                                    checkInStep = CheckInStep.IDLE
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Complete Check-in") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    onNavigateHome: () -> Unit,
    dao: AppDao,
    checkInHistory: List<CheckInRecordEntity>,
    journalHistory: List<JournalEntryEntity>,
    activeFeelings: Set<String>,
    onFeelingsChanged: (Set<String>) -> Unit,
    activeSelfCareGoal: ActiveGoal?,
    onSelectGoal: (ActiveGoal) -> Unit,
    currentAffirmation: String,
    onAffirmationChange: (String) -> Unit,
    lessonHistory: List<LessonActivity>,
    onCompleteLesson: (LessonActivity) -> Unit,
    currentEncouragement: EncouragementRecord?,
    encouragementViewCount: Int,
    onGetNewEncouragement: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(DashboardTab.HOME) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedTab.title) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = MaterialTheme.colorScheme.onPrimary)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                DashboardTab.entries.forEach { tab ->
                    NavigationBarItem(
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(innerPadding)) {
            when (selectedTab) {
                DashboardTab.HOME -> HomeDashboardTab(
                    onNavigateHome = onNavigateHome,
                    activeSelfCareGoal = activeSelfCareGoal,
                    checkInHistory = checkInHistory,
                    lessonHistory = lessonHistory,
                    currentEncouragement = currentEncouragement,
                    encouragementViewCount = encouragementViewCount,
                    onGetNewEncouragement = onGetNewEncouragement
                )
                DashboardTab.FEELINGS -> FeelingsScreen(
                    activeFeelings = activeFeelings,
                    onFeelingsChanged = onFeelingsChanged
                )
                DashboardTab.JOURNAL -> JournalScreen(
                    dao = dao,
                    activeFeelings = activeFeelings,
                    journalHistory = journalHistory
                )
                DashboardTab.STEPS -> StepsScreen(
                    currentAffirmation = currentAffirmation,
                    onAffirmationChange = onAffirmationChange,
                    activeFeelings = activeFeelings,
                    activeGoal = activeSelfCareGoal,
                    onSelectGoal = onSelectGoal
                )
                DashboardTab.LESSONS -> LessonsScreen(lessonHistory = lessonHistory, onCompleteLesson = onCompleteLesson)
                DashboardTab.AI_TUTOR -> AiTutorScreen()
            }
        }
    }
}

@Composable
fun FeelingsScreen(activeFeelings: Set<String>, onFeelingsChanged: (Set<String>) -> Unit) {
    val allEmotions = listOf("Positive", "Relaxed", "Challenging", "Happy", "Sad", "Anxious", "Energized", "Tired", "Focused", "Distracted", "Motivated", "Stressed")
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("How are you feeling today?", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text("Select up to 3 emotions to set context for AI reflections and steps.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
        
        LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allEmotions) { emotion ->
                val isSelected = activeFeelings.contains(emotion)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (isSelected) onFeelingsChanged(activeFeelings - emotion)
                        else if (activeFeelings.size < 3) onFeelingsChanged(activeFeelings + emotion)
                    },
                    label = { Text(emotion) }
                )
            }
        }
    }
}

@Composable
fun JournalScreen(dao: AppDao, activeFeelings: Set<String>, journalHistory: List<JournalEntryEntity>) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var reflection by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Journal", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (Optional)") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = content, onValueChange = { content = it },
                    label = { Text("Write your thoughts...") }, modifier = Modifier.fillMaxWidth().height(150.dp)
                )
                Text("Characters: ${content.length}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        isLoading = true
                        scope.launch {
                            try {
                                val prompt = "Provide a warm 2-sentence reflection on this journal entry: '$content'. Take into account that I currently feel: ${activeFeelings.joinToString()}."
                                reflection = queryCloudflareAI(prompt)
                            } catch(e: Exception) {
                                reflection = "Thanks for writing this entry. Taking time to journal is a great step toward clarity."
                            }
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = content.isNotBlank() && !isLoading
                ) { Text("AI Reflection") }
                if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                
                if (reflection.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("AI Reflection:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(reflection, style = MaterialTheme.typography.bodyMedium)
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            dao.insertJournalEntry(JournalEntryEntity(title = title, content = content, reflection = reflection, timestamp = getCurrentTimestamp("MMM dd, yyyy h:mm a")))
                            title = ""; content = ""; reflection = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = content.isNotBlank()
                ) { Text("Save Entry") }
            }
        }
        
        if (journalHistory.isNotEmpty()) {
            Text("Past Entries", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            journalHistory.forEach { entry ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if(entry.title.isNotBlank()) entry.title else "Untitled", fontWeight = FontWeight.Bold)
                            Badge { Text(entry.timestamp) }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(entry.content, style = MaterialTheme.typography.bodyMedium)
                        if (!entry.reflection.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(entry.reflection, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun HomeDashboardTab(
    onNavigateHome: () -> Unit,
    activeSelfCareGoal: ActiveGoal? = null,
    checkInHistory: List<CheckInRecordEntity> = emptyList(),
    lessonHistory: List<LessonActivity> = emptyList(),
    currentEncouragement: EncouragementRecord? = null,
    encouragementViewCount: Int = 0,
    onGetNewEncouragement: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Welcome to Early Enlightenment!", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Explore new topics, check in on your thoughts, and reflect with AI.", color = MaterialTheme.colorScheme.onSurface)
            }
        }

        currentEncouragement?.let { enc ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily Encouragement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("Viewed: $encouragementViewCount") }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("\"${enc.message}\"", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Timestamp: ${enc.timestamp} (${enc.triggerSource})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f))
                        TextButton(onClick = onGetNewEncouragement) { Text("New Message") }
                    }
                }
            }
        }

        activeSelfCareGoal?.let { goal ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's Active Self-Care Goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Badge { Text(goal.timestamp) }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(goal.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }

        if (checkInHistory.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("My Recent Check-Ins Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    checkInHistory.take(2).forEach { record ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("\"${record.thought}\"", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge { Text(record.timestamp) }
                        }
                    }
                }
            }
        }

        if (lessonHistory.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("My Recent Lesson Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    lessonHistory.take(2).forEach { lesson ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(lesson.topicTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge { Text(lesson.timestamp) }
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onNavigateHome, modifier = Modifier.fillMaxWidth()) { Text("Back to Home View") }
    }
}

fun parseAndCleanSelfCareSteps(rawResponse: String): List<String> {
    val lines = rawResponse.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
    val steps = mutableListOf<String>()
    for (line in lines) {
        val cleaned = line.replace(Regex("^(Step\\s*\\d*[:.-]?|\\d+[:.-]|[-*•])\\s*"), "").trim()
        if (cleaned.length > 5 && !cleaned.startsWith("Here are", true) && !cleaned.startsWith("Based on", true)) {
            steps.add(cleaned)
        }
    }
    if (steps.isEmpty()) return lines.take(4)
    return steps.take(4)
}

@Composable
fun StepsScreen(
    currentAffirmation: String,
    onAffirmationChange: (String) -> Unit,
    activeFeelings: Set<String>,
    activeGoal: ActiveGoal?,
    onSelectGoal: (ActiveGoal) -> Unit
) {
    var isLoading by remember { mutableStateOf(false) }
    var stepsList by remember { mutableStateOf<List<String>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    var personalGoal by remember { mutableStateOf("") }
    var suggestedStep by remember { mutableStateOf("") }
    var isGoalLoading by remember { mutableStateOf(false) }
    
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Best Small Steps", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Your Current Affirmation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = currentAffirmation, onValueChange = onAffirmationChange, modifier = Modifier.fillMaxWidth(), label = { Text("Affirmation Context") }, enabled = !isLoading)
            }
        }

        Button(
            onClick = {
                val affirmationText = currentAffirmation.trim()
                if (affirmationText.isNotBlank() && !isLoading) {
                    isLoading = true; errorMessage = null
                    coroutineScope.launch {
                        try {
                            val feelingsContext = if (activeFeelings.isNotEmpty()) " and my current feelings are: ${activeFeelings.joinToString()}" else ""
                            val prompt = "Based on this mood affirmation: '$affirmationText'$feelingsContext, generate 4 small, realistic, and practical self-care steps to improve mood. List each step clearly."
                            val response = queryCloudflareAI(prompt)
                            stepsList = parseAndCleanSelfCareSteps(response)
                        } catch (e: Exception) {
                            errorMessage = "Error fetching self-care steps: ${e.localizedMessage}"
                        } finally { isLoading = false }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(), enabled = !isLoading && currentAffirmation.isNotBlank()
        ) { Text("Best Small Steps") }

        if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        errorMessage?.let { err -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) { Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp)) } }

        if (stepsList.isNotEmpty()) {
            Text("Recommended Self-Care Solutions:", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            stepsList.forEach { step ->
                val isSelected = activeGoal != null && activeGoal.text == step
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(step, style = MaterialTheme.typography.bodyLarge, color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { onSelectGoal(ActiveGoal(step, getCurrentTimestamp("h:mm a"))) }) { Text(if (isSelected) "✓ Active Goal Set" else "+ Set as Active Goal for Home") }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        Text("Personal Goal Step Suggestion", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(value = personalGoal, onValueChange = { personalGoal = it }, label = { Text("Enter a large personal goal") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        isGoalLoading = true
                        coroutineScope.launch {
                            try {
                                suggestedStep = queryCloudflareAI("Suggest one small realistic starting step for this personal goal: '$personalGoal'")
                            } catch(e: Exception) {}
                            isGoalLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = personalGoal.isNotBlank() && !isGoalLoading
                ) { Text("Suggest a Small Step") }
                
                if (isGoalLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                
                if (suggestedStep.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("AI Suggestion:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(suggestedStep, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { onSelectGoal(ActiveGoal(suggestedStep, getCurrentTimestamp("h:mm a"))) }) { Text("Set as Active Goal") }
                }
            }
        }
    }
}

data class LessonTopic(val title: String, val category: String, val description: String)

@Composable
fun LessonsScreen(lessonHistory: List<LessonActivity> = emptyList(), onCompleteLesson: (LessonActivity) -> Unit = {}) {
    val topics = remember { listOf(LessonTopic("Mathematics & Logic", "STEM", "Algebra, Geometry, and analytical problem solving."), LessonTopic("Physical Sciences", "STEM", "Physics, Chemistry, and scientific inquiry fundamentals."), LessonTopic("Literature & Composition", "Humanities", "Reading comprehension, essay structure, and critical analysis."), LessonTopic("World History", "Humanities", "Key historical eras, civilizations, and global events."), LessonTopic("Computer Science & AI", "Technology", "Coding fundamentals, algorithms, and artificial intelligence basics.")) }
    var selectedTopic by remember { mutableStateOf<LessonTopic?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(16.dp)) {
        Text("Educational Topics", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Select a topic below to view lessons and start studying.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)

        if (lessonHistory.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("My Studied Lessons History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    lessonHistory.take(3).forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("• ${item.topicTitle} (${item.category})", style = MaterialTheme.typography.bodySmall)
                            Badge { Text(item.timestamp) }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
            items(topics) { topic ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().clickable { selectedTopic = topic }) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(topic.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Badge { Text(topic.category) }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(topic.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }

    selectedTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { selectedTopic = null },
            title = { Text(topic.title) },
            text = { Column { Text("Category: ${topic.category}", fontWeight = FontWeight.Bold); Spacer(modifier = Modifier.height(8.dp)); Text("Detailed lessons for ${topic.title} will be loaded here. Ready to start studying?") } },
            confirmButton = { TextButton(onClick = { onCompleteLesson(LessonActivity(topic.title, topic.category, getCurrentTimestamp("h:mm:ss a"))); selectedTopic = null }) { Text("Start Lesson") } },
            dismissButton = { TextButton(onClick = { selectedTopic = null }) { Text("Close") } }
        )
    }
}

suspend fun queryCloudflareAI(question: String): String = withContext(Dispatchers.IO) {
    val url = URL("https://early-enlightenment-aicopy.jbridg2.workers.dev")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Accept", "application/json")
        doOutput = true
        connectTimeout = 15000
        readTimeout = 15000
    }
    try {
        val jsonInput = JSONObject().apply { put("question", question) }.toString()
        connection.outputStream.use { os -> os.write(jsonInput.toByteArray(Charsets.UTF_8)) }
        val responseCode = connection.responseCode
        if (responseCode in 200..299) {
            val responseString = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { it.readText() }
            val jsonResponse = JSONObject(responseString)
            if (jsonResponse.has("answer")) jsonResponse.getString("answer") else throw Exception("Response missing 'answer' field.")
        } else {
            val errorString = connection.errorStream?.let { stream -> BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() } } ?: "HTTP error code: $responseCode"
            throw Exception(errorString)
        }
    } finally { connection.disconnect() }
}

@Composable
fun AiTutorScreen() {
    var promptText by remember { mutableStateOf("") }
    val chatMessages = remember { mutableStateListOf<ChatMessage>() }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().background(LightBlueBackground).padding(16.dp)) {
        errorMessage?.let { err ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (chatMessages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Ask your AI Tutor anything about your studies!", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)) }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chatMessages) { msg ->
                        Card(colors = CardDefaults.cardColors(containerColor = if (msg.sender == "You") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(msg.sender, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (msg.sender == "You") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                    Badge(containerColor = if (msg.sender == "You") MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.secondaryContainer) { Text(msg.timestamp, style = MaterialTheme.typography.labelSmall) }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(msg.text, color = if (msg.sender == "You") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        if (isLoading) { Spacer(modifier = Modifier.height(8.dp)); LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = promptText, onValueChange = { promptText = it }, placeholder = { Text("Ask your AI tutor a question...") }, modifier = Modifier.weight(1f).padding(end = 8.dp), enabled = !isLoading)
            Button(
                onClick = {
                    val prompt = promptText.trim()
                    if (prompt.isNotBlank() && !isLoading) {
                        promptText = ""
                        chatMessages.add(ChatMessage("You", prompt, getCurrentTimestamp("h:mm:ss a")))
                        isLoading = true; errorMessage = null
                        coroutineScope.launch {
                            try { chatMessages.add(ChatMessage("AI Tutor", queryCloudflareAI(prompt), getCurrentTimestamp("h:mm:ss a"))) }
                            catch (e: Exception) { errorMessage = "Network Error: ${e.localizedMessage}"; chatMessages.add(ChatMessage("System", "Failed to generate AI response.", getCurrentTimestamp("h:mm:ss a"))) }
                            finally { isLoading = false }
                        }
                    }
                },
                enabled = !isLoading && promptText.isNotBlank()
            ) { Text("Send") }
        }
    }
}
