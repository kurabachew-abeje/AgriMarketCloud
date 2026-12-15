package com.example.agrimarket.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.remote.ExpertConsultation
import com.example.agrimarket.viewmodel.ExpertConsultationViewModel

private val ExpertGreen = Color(0xFF1B7A4C)
private val ExpertDarkGreen = Color(0xFF0C3823)
private val ExpertPaleGreen = Color(0xFFEAF4ED)

@Composable
fun ExpertDashboardScreen(
    displayName: String,
    onOpenQuestions: () -> Unit,
    onOpenAdvisory: () -> Unit,
    onOpenArticleManagement: () -> Unit,
    viewModel: ExpertConsultationViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) { viewModel.load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Expert workspace", color = ExpertGreen, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Welcome${displayName.takeIf(String::isNotBlank)?.let { ", $it"}.orEmpty()}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = ExpertDarkGreen
                )
                Text("Help farmers and buyers with clear, practical agricultural guidance.", color = Color(0xFF69736B))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = ExpertDarkGreen)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Grower questions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Review the open queue, claim a question, and send an answer from one place.", color = Color(0xFFDCE9E0))
                        Button(
                            onClick = onOpenQuestions,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD5EB81), contentColor = ExpertDarkGreen)
                        ) {
                            Text("Open questions", fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(shape = CircleShape, color = Color(0xFFD5EB81), modifier = Modifier.size(58.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ExpertDarkGreen, modifier = Modifier.padding(15.dp))
                    }
                }
            }
        }
        if (state.isLoading) {
            item { CircularProgressIndicator(color = ExpertGreen, modifier = Modifier.padding(8.dp)) }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    ExpertCountCard("Open queue", state.openQueue.size, Modifier.weight(1f))
                    ExpertCountCard("My active", state.myConsultations.size, Modifier.weight(1f))
                    ExpertCountCard("Closed", state.closedConsultations.size, Modifier.weight(1f))
                }
            }
            state.error?.let { message ->
                item { FeedbackCard(message, isError = true, onRetry = viewModel::refresh) }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = ExpertGreen, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Published farming guidance", fontWeight = FontWeight.Bold, color = ExpertDarkGreen)
                        Text("Browse the advisory articles available to the community.", color = Color(0xFF69736B))
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onOpenArticleManagement,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD5EB81), contentColor = ExpertDarkGreen)
                        ) {
                            Text("My articles", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onOpenAdvisory) { Text("Read feed", color = ExpertGreen) }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpertConsultationsScreen(viewModel: ExpertConsultationViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    var selectedTab by rememberSaveable { mutableStateOf("queue") }
    var answering by remember { mutableStateOf<ExpertConsultation?>(null) }
    var closing by remember { mutableStateOf<ExpertConsultation?>(null) }
    var answerText by rememberSaveable(answering?.id) { mutableStateOf("") }

    LaunchedEffect(viewModel) { viewModel.load() }

    val visibleItems = when (selectedTab) {
        "mine" -> state.myConsultations
        "closed" -> state.closedConsultations
        else -> state.openQueue
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Expert consultations", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ExpertDarkGreen)
                    Text("Claim and respond to questions from the SAMA community.", color = Color(0xFF69736B))
                }
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading && !state.isRefreshing) {
                    if (state.isRefreshing) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = ExpertGreen)
                    else Icon(Icons.Default.Refresh, contentDescription = "Refresh questions", tint = ExpertGreen)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("queue" to "Open queue", "mine" to "My cases", "closed" to "Closed").forEach { (key, label) ->
                    FilterChip(
                        selected = selectedTab == key,
                        onClick = { selectedTab = key },
                        label = { Text(label) }
                    )
                }
            }
        }
        if (state.isLoading) {
            item {
                Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = ExpertGreen)
                }
            }
        }
        state.error?.let { message ->
            item { FeedbackCard(message, isError = true, onRetry = viewModel::refresh) }
        }
        state.message?.let { message ->
            item { FeedbackCard(message, isError = false, onRetry = null) }
        }
        if (!state.isLoading && visibleItems.isEmpty() && state.error == null) {
            item {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Forum, contentDescription = null, tint = ExpertGreen, modifier = Modifier.size(34.dp))
                        Text(
                            when (selectedTab) {
                                "mine" -> "No questions assigned to you yet"
                                "closed" -> "No closed consultations"
                                else -> "No open questions right now"
                            },
                            fontWeight = FontWeight.Bold,
                            color = ExpertDarkGreen
                        )
                        Text("Pull down by using refresh to check for new questions.", color = Color(0xFF69736B))
                    }
                }
            }
        }
        items(visibleItems, key = ExpertConsultation::id) { consultation ->
            ExpertConsultationCard(
                consultation = consultation,
                isQueue = selectedTab == "queue",
                processing = state.processingConsultationId == consultation.id,
                onClaim = { viewModel.claim(consultation.id) },
                onAnswer = { answerText = ""; answering = consultation },
                onClose = { closing = consultation }
            )
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    answering?.let { consultation ->
        AlertDialog(
            onDismissRequest = { if (state.processingConsultationId == null) answering = null },
            title = { Text("Answer this question", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(consultation.topic, color = ExpertGreen, fontWeight = FontWeight.SemiBold)
                    Text(consultation.question, color = Color(0xFF444A45))
                    OutlinedTextField(
                        value = answerText,
                        onValueChange = { answerText = it.take(4000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 7,
                        label = { Text("Your practical guidance") },
                        supportingText = { Text("${answerText.length}/4000") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.answer(consultation.id, answerText); answering = null },
                    enabled = answerText.isNotBlank() && state.processingConsultationId == null,
                    colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)
                ) {
                    if (state.processingConsultationId == consultation.id) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Text("Send answer", modifier = Modifier.padding(start = 8.dp))
                }
            },
            dismissButton = { TextButton(onClick = { answering = null }, enabled = state.processingConsultationId == null) { Text("Cancel") } }
        )
    }

    closing?.let { consultation ->
        AlertDialog(
            onDismissRequest = { if (state.processingConsultationId == null) closing = null },
            title = { Text("Close this consultation?") },
            text = { Text("The answered consultation will remain in your closed history and can no longer be changed through this workflow.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.close(consultation.id); closing = null },
                    enabled = state.processingConsultationId == null,
                    colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)
                ) { Text("Close consultation") }
            },
            dismissButton = { TextButton(onClick = { closing = null }) { Text("Keep open") } }
        )
    }
}

@Composable
fun CommunityConsultationPanel(viewModel: ExpertConsultationViewModel) {
    val state by viewModel.state.collectAsState()
    var showQuestionForm by rememberSaveable { mutableStateOf(false) }
    var topic by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    var selectedExpertId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel) { viewModel.load() }
    LaunchedEffect(state.message, state.isSubmittingQuestion) {
        if (!state.isSubmittingQuestion && state.message?.startsWith("Your question was sent to ") == true) {
            showQuestionForm = false
            topic = ""
            question = ""
            selectedExpertId = ""
        }
    }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = ExpertPaleGreen, modifier = Modifier.size(46.dp)) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ExpertGreen, modifier = Modifier.padding(11.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Ask an Expert", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ExpertDarkGreen)
                    Text("Send a farming question and follow the answer here.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF69736B))
                }
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading && !state.isRefreshing) {
                    if (state.isRefreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = ExpertGreen)
                    else Icon(Icons.Default.Refresh, contentDescription = "Refresh your questions", tint = ExpertGreen)
                }
            }
            Button(
                onClick = {
                    viewModel.clearFeedback()
                    selectedExpertId = ""
                    viewModel.loadExperts()
                    showQuestionForm = true
                },
                enabled = !state.isSubmittingQuestion,
                colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)
            ) {
                Icon(Icons.Default.Forum, contentDescription = null)
                Text("Ask a question", modifier = Modifier.padding(start = 8.dp))
            }
            if (state.isLoading || state.isRefreshing) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = ExpertGreen)
                    Text("Loading your questions…", style = MaterialTheme.typography.bodySmall, color = Color(0xFF69736B))
                }
            }
            state.error?.let { FeedbackCard(it, isError = true, onRetry = viewModel::refresh) }
            state.message?.takeUnless { it.startsWith("Your question was sent to ") }?.let {
                FeedbackCard(it, isError = false, onRetry = null)
            }
            state.requestedConsultations.take(4).forEach { consultation ->
                Card(shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F7F3))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(consultation.topic, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = ExpertDarkGreen)
                            Text(consultation.status.replaceFirstChar(Char::uppercase), color = ExpertGreen, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(consultation.question, color = Color(0xFF454B46), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (consultation.answer.isNotBlank()) {
                            Text("Expert answer", color = ExpertGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(consultation.answer, color = Color(0xFF454B46))
                        } else {
                            Text("Waiting for an Expert response", color = Color(0xFF69736B), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showQuestionForm) {
        val selectedExpert = state.activeExperts.firstOrNull { it.id == selectedExpertId }
        AlertDialog(
            onDismissRequest = { if (!state.isSubmittingQuestion) showQuestionForm = false },
            title = { Text("Ask an Expert", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Describe the crop, animal, or farming issue so an Expert can give useful guidance.", color = Color(0xFF69736B))
                    Text("Choose an Expert", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ExpertDarkGreen)
                    when {
                        state.isLoadingExperts -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ExpertGreen)
                            Text("Loading active Expert accounts…", style = MaterialTheme.typography.bodySmall)
                        }
                        state.expertsError != null -> {
                            FeedbackCard(state.expertsError!!, isError = true, onRetry = viewModel::loadExperts)
                        }
                        state.activeExperts.isEmpty() -> {
                            Text(
                                "No active Experts are available right now. Please try again later.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(onClick = viewModel::loadExperts, enabled = !state.isLoadingExperts) {
                                Text("Retry")
                            }
                        }
                        else -> state.activeExperts.forEach { expert ->
                            ExpertRecipientCard(
                                expert = expert,
                                selected = selectedExpertId == expert.id,
                                onSelect = { selectedExpertId = expert.id }
                            )
                        }
                    }
                    state.error?.let { FeedbackCard(it, isError = true, onRetry = viewModel::refresh) }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it.take(120) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Topic") },
                        supportingText = { Text("${topic.length}/120") }
                    )
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it.take(4000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 7,
                        label = { Text("Your question") },
                        supportingText = { Text("${question.length}/4000") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.submitQuestion(topic, question, selectedExpertId) },
                    enabled = topic.isNotBlank() && question.isNotBlank() && selectedExpert != null && !state.isSubmittingQuestion,
                    colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)
                ) {
                    if (state.isSubmittingQuestion) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Text(selectedExpert?.let { "Send to ${it.displayName}" } ?: "Choose an Expert", modifier = Modifier.padding(start = 8.dp))
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuestionForm = false }, enabled = !state.isSubmittingQuestion) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ExpertRecipientCard(
    expert: com.example.agrimarket.data.remote.ContactRecipient,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onSelect)
            Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
                Text(expert.displayName.ifBlank { "Agricultural Expert" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("SAMA agricultural Expert", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ExpertConsultationCard(
    consultation: ExpertConsultation,
    isQueue: Boolean,
    processing: Boolean,
    onClaim: () -> Unit,
    onAnswer: () -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = RoundedCornerShape(50), color = ExpertPaleGreen) {
                    Text(consultation.status.replaceFirstChar(Char::uppercase), modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp), color = ExpertGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(consultation.createdAt.substringBefore('T'), style = MaterialTheme.typography.labelSmall, color = Color(0xFF777F79))
            }
            Text(consultation.topic, style = MaterialTheme.typography.titleMedium, color = ExpertDarkGreen, fontWeight = FontWeight.Bold)
            Text(consultation.question, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF454B46))
            if (consultation.answer.isNotBlank()) {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = ExpertPaleGreen)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Your answer", fontWeight = FontWeight.Bold, color = ExpertDarkGreen)
                        Text(consultation.answer, color = Color(0xFF454B46), maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isQueue) {
                    Button(onClick = onClaim, enabled = !processing, colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)) {
                        if (processing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Icon(Icons.Default.School, contentDescription = null)
                        Text("Claim question", modifier = Modifier.padding(start = 8.dp))
                    }
                } else if (consultation.status == "open" && consultation.expertId != null) {
                    Button(onClick = onAnswer, enabled = !processing, colors = ButtonDefaults.buttonColors(containerColor = ExpertGreen)) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Text("Answer", modifier = Modifier.padding(start = 8.dp))
                    }
                } else if (consultation.status == "answered") {
                    OutlinedButton(onClick = onClose, enabled = !processing) {
                        if (processing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ExpertGreen)
                        else Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Text("Mark resolved", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpertCountCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, color = ExpertDarkGreen, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xFF69736B))
        }
    }
}

@Composable
private fun FeedbackCard(message: String, isError: Boolean, onRetry: (() -> Unit)?) {
    val background = if (isError) Color(0xFFFDEAEA) else ExpertPaleGreen
    val foreground = if (isError) Color(0xFF9B2C2C) else ExpertGreen
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(message, modifier = Modifier.weight(1f), color = foreground)
            if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry", color = foreground) }
        }
    }
}
