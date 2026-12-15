package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.viewmodel.ExpertAdvisoryViewModel

private val ArticleGreen = Color(0xFF1B7A4C)
private val ArticleDarkGreen = Color(0xFF0C3823)
private val ArticleLime = Color(0xFFD5EB81)
private val ArticleCanvas = Color(0xFFF2F6EF)

@Composable
fun ExpertAdvisoryManagementScreen(
    viewModel: ExpertAdvisoryViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingArticle by remember { mutableStateOf<AdvisoryArticle?>(null) }
    var articleToDelete by remember { mutableStateOf<AdvisoryArticle?>(null) }
    val visibleArticles = remember(state.articles, search) {
        val query = search.trim()
        if (query.isBlank()) state.articles else state.articles.filter {
            it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)
        }
    }

    LaunchedEffect(viewModel) { viewModel.load() }
    LaunchedEffect(state.message, showEditor) {
        if (showEditor && !state.message.isNullOrBlank()) {
            showEditor = false
            editingArticle = null
        }
    }

    Box(Modifier.fillMaxSize().background(ArticleCanvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Expert workspace", color = ArticleGreen, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("My advisory articles", color = ArticleDarkGreen, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = viewModel::load, enabled = !state.isLoading && !state.isSaving) {
                        if (state.isLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = ArticleGreen)
                        else Icon(Icons.Default.Refresh, contentDescription = "Refresh articles", tint = ArticleGreen)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = ArticleDarkGreen)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("Share practical knowledge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Publish clear, useful guidance for farmers and buyers.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFDCE9E0))
                            Button(
                                onClick = {
                                    viewModel.clearFeedback()
                                    editingArticle = null
                                    showEditor = true
                                },
                                enabled = !state.isSaving,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = ArticleLime, contentColor = ArticleDarkGreen)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Write an article", fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(shape = CircleShape, color = ArticleLime, modifier = Modifier.size(58.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = ArticleDarkGreen, modifier = Modifier.padding(15.dp))
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArticleSummaryCard(
                        value = state.articles.size.toString(),
                        label = "Your articles",
                        modifier = Modifier.weight(1f)
                    )
                    ArticleSummaryCard(
                        value = state.articles.count { it.isPublished }.toString(),
                        label = "Published",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            state.message?.let { message ->
                item { ArticleFeedback(message, isError = false) }
            }
            if (!showEditor) {
                state.error?.let { message ->
                    item {
                        ArticleFeedback(message, isError = true, onRetry = viewModel::load)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search your articles") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ArticleGreen) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )
            }

            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ArticleDarkGreen)
                        Text("Articles you publish appear in the community feed.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF69736B))
                    }
                }
            }

            if (state.isLoading && state.articles.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ArticleGreen)
                    }
                }
            } else if (visibleArticles.isEmpty() && state.error == null) {
                item { ArticleLibraryEmptyState(hasArticles = state.articles.isNotEmpty()) }
            } else {
                items(visibleArticles, key = { it.id }) { article ->
                    ExpertArticleCard(
                        article = article,
                        onEdit = {
                            viewModel.clearFeedback()
                            editingArticle = article
                            showEditor = true
                        },
                        onDelete = { articleToDelete = article }
                    )
                }
            }
        }
    }

    if (showEditor) {
        ExpertArticleEditorDialog(
            article = editingArticle,
            isSaving = state.isSaving,
            error = state.error,
            onDismiss = {
                if (!state.isSaving) {
                    showEditor = false
                    editingArticle = null
                }
            },
            onSave = { title, body, category -> viewModel.save(editingArticle?.id, title, body, category) }
        )
    }

    articleToDelete?.let { article ->
        AlertDialog(
            onDismissRequest = { if (!state.isSaving) articleToDelete = null },
            title = { Text("Delete this article?", fontWeight = FontWeight.Bold) },
            text = { Text("‘${article.title}’ will be removed from the community advisory feed.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.delete(article.id)
                        articleToDelete = null
                    },
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete article") }
            },
            dismissButton = {
                TextButton(onClick = { articleToDelete = null }, enabled = !state.isSaving) { Text("Keep article") }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun ArticleSummaryCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ArticleDarkGreen)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF69736B))
        }
    }
}

@Composable
private fun ArticleFeedback(message: String, isError: Boolean, onRetry: (() -> Unit)? = null) {
    val container = if (isError) Color(0xFFFFE8E8) else Color(0xFFE4F3E8)
    val content = if (isError) Color(0xFF9D2424) else ArticleDarkGreen
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = container)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(message, Modifier.weight(1f), color = content, style = MaterialTheme.typography.bodyMedium)
            if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry", color = content, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ArticleLibraryEmptyState(hasArticles: Boolean) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(shape = CircleShape, color = ArticleGreen.copy(alpha = 0.1f)) {
                Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = ArticleGreen, modifier = Modifier.padding(15.dp).size(28.dp))
            }
            Text(
                if (hasArticles) "No matching articles" else "Your first article starts here",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ArticleDarkGreen
            )
            Text(
                if (hasArticles) "Try a different title or category." else "Publish practical guidance that farmers and buyers can use.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF69736B)
            )
        }
    }
}

@Composable
private fun ExpertArticleCard(
    article: AdvisoryArticle,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(shape = CircleShape, color = ArticleGreen.copy(alpha = 0.1f)) {
                    Text(article.category, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = ArticleGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                Surface(shape = CircleShape, color = Color(0xFFE4F3E8)) {
                    Text("Published", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = ArticleDarkGreen, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Text(article.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ArticleDarkGreen)
            Text(
                article.body,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF59645D)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(article.date, style = MaterialTheme.typography.labelSmall, color = Color(0xFF79837C))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = onEdit, shape = CircleShape, contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete article", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpertArticleEditorDialog(
    article: AdvisoryArticle?,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember(article?.id) { mutableStateOf(article?.title.orEmpty()) }
    var body by remember(article?.id) { mutableStateOf(article?.body.orEmpty()) }
    var category by remember(article?.id) { mutableStateOf(article?.category.orEmpty()) }
    val canPublish = title.isNotBlank() && category.isNotBlank() && body.isNotBlank() && !isSaving

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(15.dp), color = ArticleGreen.copy(alpha = 0.1f)) {
                        Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, modifier = Modifier.padding(12.dp), tint = ArticleGreen)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (article == null) "Write an article" else "Edit your article", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ArticleDarkGreen)
                        Text("Your article will be published immediately.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF69736B))
                    }
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(Icons.Default.Close, contentDescription = "Close article editor")
                    }
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Article title") },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        enabled = !isSaving
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Topic or category") },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        enabled = !isSaving
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Article guidance") },
                        minLines = 7,
                        shape = RoundedCornerShape(15.dp),
                        enabled = !isSaving
                    )
                    if (!error.isNullOrBlank()) ArticleFeedback(error, isError = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(title.trim(), body.trim(), category.trim()) },
                        enabled = canPublish,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = ArticleGreen)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (article == null) "Publish" else "Save changes")
                    }
                }
            }
        }
    }
}
