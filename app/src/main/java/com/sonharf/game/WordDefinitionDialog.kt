package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DefinitionBadgeBlue = Color(0xFF25AFCF)

@Composable
internal fun WordDefinitionDialog(
    word: String,
    language: String,
    onDismiss: () -> Unit,
) {
    val context=androidx.compose.ui.platform.LocalContext.current
    val english=language.lowercase()!="tr"
    val uriHandler=androidx.compose.ui.platform.LocalUriHandler.current
    val sourcePage=remember(word,language){DictionaryDefinitionService.pageUrl(word,language)}
    var linkError by remember(word,language){mutableStateOf(false)}
    val user=remember { com.sonharf.game.data.OnlineGameBackend().currentUserId() ?: "guest" }
    val journal=remember(context,user,english){LearningJournal(context,user,english)}
    var saved by remember(word,journal){mutableStateOf(journal.entries().any { it.word==studyWord(word,english) })}
    var loading by remember(word, language) { mutableStateOf(true) }
    var definition by remember(word, language) { mutableStateOf<DictionaryDefinition?>(null) }

    LaunchedEffect(word, language) {
        loading = true
        val local=offlineStudyMeaning(word,english)
        definition = if(local!=null) DictionaryDefinition(studyWord(word,english),listOf(local),sh("Kelime Tahtı · özgün öğrenme notu","Kelime Tahtı · original learning note"))
            else try { DictionaryDefinitionService.lookup(word, language) }
            catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(_:Exception){null}
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MainUi.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = DefinitionBadgeBlue,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("?", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = definition?.headword ?: studyWord(word,english),
                    color = MainUi.Text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(color = MainUi.Blue, strokeWidth = 3.dp)
                        }
                    }

                    definition != null -> {
                        definition!!.meanings.forEach { meaning ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    Modifier
                                        .padding(top = 8.dp, end = 9.dp)
                                        .size(8.dp)
                                        .background(MainUi.Blue, CircleShape),
                                )
                                Text(
                                    text = meaning,
                                    color = MainUi.Text,
                                    fontSize = 17.sp,
                                    lineHeight = 23.sp,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = definition!!.sourceLabel,
                            color = MainUi.Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    else -> {
                        Text(
                            text = sh(
                                "Bu kelime için güvenilir bir açıklama yüklenemedi. Kelimeyi kaydedebilir veya açık sözlükte inceleyebilirsin. Anlam bulunması oyun geçerliliğini değiştirmez.",
                                "A reliable definition could not be loaded. Save the word or look it up in the open dictionary. A definition does not determine game validity.",
                            ),
                            color = MainUi.Muted,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                    }
                }
                val attributed=definition?.sourceUrl
                val link=attributed ?:sourcePage
                if(!loading && link!=null) {
                    TextButton(onClick={linkError=runCatching{uriHandler.openUri(link)}.isFailure}) {
                        Text(if(attributed!=null)sh("Kaynak ve katkıcılar","Source and contributors")else sh("Vikisözlük'te aç","Open Wiktionary"))
                    }
                    if(attributed!=null)TextButton(onClick={linkError=runCatching{uriHandler.openUri("https://creativecommons.org/licenses/by-sa/4.0/")}.isFailure}){Text("CC BY-SA 4.0")}
                    if(linkError)Text(sh("Bağlantı açılamadı.","Link could not open."),color=MainUi.Muted,fontSize=12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick={saved=journal.add(word)},enabled=!saved && journal.entries().size<LEARNING_LIMIT) { Text(if(saved)sh("Defterde","Saved")else sh("Deftere ekle","Save to journal")) }
            TextButton(onClick = onDismiss) {
                Text(sh("Kapat", "Close"), fontWeight = FontWeight.Bold)
            }
        },
    )
}
