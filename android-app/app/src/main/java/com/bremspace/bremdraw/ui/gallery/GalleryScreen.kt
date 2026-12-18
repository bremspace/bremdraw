package com.bremspace.bremdraw.ui.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bremspace.bremdraw.model.CanvasPreset
import com.bremspace.bremdraw.model.GalleryProject
import com.bremspace.bremdraw.ui.theme.StudioAccent
import com.bremspace.bremdraw.ui.theme.StudioBg
import com.bremspace.bremdraw.ui.theme.StudioBorder
import com.bremspace.bremdraw.ui.theme.StudioSurface
import com.bremspace.bremdraw.ui.theme.StudioSurfaceElevated
import com.bremspace.bremdraw.ui.theme.StudioText
import com.bremspace.bremdraw.ui.theme.StudioTextMuted

private val Presets = listOf(
    CanvasPreset("Square HD", 1536, 1536, "1:1 Social / Avatar"),
    CanvasPreset("Pro Square", 2048, 2048, "High-Res Illustration"),
    CanvasPreset("Screen Canvas", 1080, 1920, "9:16 Mobile / Poster"),
    CanvasPreset("Portrait 3:4", 1500, 2000, "Character Art"),
    CanvasPreset("Landscape 16:9", 1920, 1080, "Concept / Scene"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    projects: List<GalleryProject>,
    onOpenProject: (GalleryProject) -> Unit,
    onCreateProject: (title: String, width: Int, height: Int) -> Unit,
    onDeleteProject: (GalleryProject) -> Unit,
) {
    var showNewSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = StudioBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioBg),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Brush,
                            contentDescription = null,
                            tint = StudioAccent,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "BremDraw Gallery",
                            color = StudioText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showNewSheet = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Canvas", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        },
    ) { padding ->
        if (projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No artworks yet", color = StudioText, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("Tap + New Canvas to start painting", color = StudioTextMuted, fontSize = 14.sp)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 165.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                items(projects, key = { it.id }) { project ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        border = BorderStroke(1.dp, StudioBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable { onOpenProject(project) },
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(
                                        (project.width.toFloat() / project.height.toFloat()).coerceIn(0.6f, 1.6f),
                                    )
                                    .background(Color.White, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${project.width} × ${project.height}",
                                    color = Color(0xFF6B7280),
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = project.title,
                                        color = StudioText,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${project.width}×${project.height} px",
                                        color = StudioTextMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteProject(project) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = StudioTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewSheet) {
        NewCanvasSheet(
            onDismiss = { showNewSheet = false },
            onCreate = { title, w, h ->
                showNewSheet = false
                onCreateProject(title, w, h)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCanvasSheet(
    onDismiss: () -> Unit,
    onCreate: (title: String, width: Int, height: Int) -> Unit,
) {
    var title by remember { mutableStateOf("Untitled Artwork") }
    var customW by remember { mutableStateOf("1536") }
    var customH by remember { mutableStateOf("1536") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        contentColor = StudioText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text("Create New Canvas", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = StudioText)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Artwork Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text("Presets", fontSize = 13.sp, color = StudioTextMuted, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Presets.forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                        .clickable {
                            onCreate(title.ifBlank { preset.name }, preset.width, preset.height)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(preset.name, color = StudioText, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(preset.subtitle, color = StudioTextMuted, fontSize = 12.sp)
                    }
                    Text("${preset.width} × ${preset.height}", color = StudioAccent, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Custom Size (px)", fontSize = 13.sp, color = StudioTextMuted, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customW,
                    onValueChange = { customW = it.filter(Char::isDigit) },
                    label = { Text("Width") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = customH,
                    onValueChange = { customH = it.filter(Char::isDigit) },
                    label = { Text("Height") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    val w = (customW.toIntOrNull() ?: 1536).coerceIn(128, 4096)
                    val h = (customH.toIntOrNull() ?: 1536).coerceIn(128, 4096)
                    onCreate(title.ifBlank { "Artwork" }, w, h)
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
            ) {
                Text("Create Custom Canvas", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
