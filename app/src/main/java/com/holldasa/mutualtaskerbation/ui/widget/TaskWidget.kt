package com.holldasa.mutualtaskerbation.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.holldasa.mutualtaskerbation.MainActivity
import com.holldasa.mutualtaskerbation.data.BoardStage
import com.holldasa.mutualtaskerbation.data.TaskItem
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class TaskWidget : GlanceAppWidget() {
    override suspend fun provideContent(context: Context, id: GlanceId) {
        // Fetch tasks from local storage (synced by main app) or Firestore (slow for widget)
        // For prototype, let's use a shared file synced by the repository.
        val tasks = loadTasksFromPrefs(context)

        provideContent {
            PostItWidgetContent(tasks)
        }
    }

    private fun loadTasksFromPrefs(context: Context): List<TaskItem> {
        val prefs = context.getSharedPreferences("widget_data", Context.MODE_PRIVATE)
        val json = prefs.getString("tasks", "[]") ?: "[]"
        val type = object : TypeToken<List<TaskItem>>() {}.type
        return Gson().fromJson(json, type)
    }
}

@Composable
private fun PostItWidgetContent(tasks: List<TaskItem>) {
    val activeTasks = tasks.filter { it.stage != BoardStage.DONE }.take(10)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFFFFF9C4)) // Post-it Yellow
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text(
            text = "Today's Tasks",
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = androidx.glance.unit.ColorProvider(Color.Black)
            )
        )
        
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (activeTasks.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tasks! Go play! :)",
                    style = TextStyle(color = androidx.glance.unit.ColorProvider(Color.Gray))
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(activeTasks) { task ->
                    WidgetTaskRow(task)
                }
            }
        }
    }
}

@Composable
private fun WidgetTaskRow(task: TaskItem) {
    Column(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .background(if (task.linkedCodes.isNotEmpty()) Color(0xFF4285F4) else Color(0xFF1A73E8))
            ) {}
            Spacer(modifier = GlanceModifier.size(8.dp))
            Text(
                text = task.title,
                style = TextStyle(fontSize = 14.sp, color = androidx.glance.unit.ColorProvider(Color.Black)),
                maxLines = 1
            )
        }
    }
}

class TaskWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TaskWidget()
}
