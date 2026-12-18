package com.bremspace.bremdraw

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bremspace.bremdraw.model.GalleryProject
import com.bremspace.bremdraw.ui.canvas.CanvasScreen
import com.bremspace.bremdraw.ui.gallery.GalleryScreen
import com.bremspace.bremdraw.ui.theme.BremDrawTheme
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BremDrawTheme {
                val projects = remember {
                    mutableStateListOf(
                        GalleryProject(id = "demo-square", title = "Sketchbook 1:1", width = 1536, height = 1536),
                        GalleryProject(id = "demo-portrait", title = "Character Sheet", width = 1500, height = 2000),
                    )
                }
                var activeProject by remember { mutableStateOf<GalleryProject?>(null) }

                val current = activeProject
                if (current == null) {
                    GalleryScreen(
                        projects = projects,
                        onOpenProject = { activeProject = it },
                        onCreateProject = { title, width, height ->
                            val created = GalleryProject(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                width = width,
                                height = height,
                            )
                            projects.add(0, created)
                            activeProject = created
                        },
                        onDeleteProject = { projects.remove(it) },
                    )
                } else {
                    CanvasScreen(
                        project = current,
                        onBackToGallery = { activeProject = null },
                    )
                }
            }
        }
    }
}
