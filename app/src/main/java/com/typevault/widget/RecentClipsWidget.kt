package com.typevault.widget

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.presentation.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun clipboardRepository(): ClipboardRepository
}

class RecentClipsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val clips = runCatching {
            entryPoint.clipboardRepository().observeActiveClips().first().take(4)
        }.getOrDefault(emptyList())

        provideContent {
            GlanceTheme {
                WidgetContent(clips = clips)
            }
        }
    }

    @Composable
    private fun WidgetContent(clips: List<ClipboardClip>) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .padding(12.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TypeVault Clips",
                    style = TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = GlanceTheme.colors.onSurface
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Text(
                    text = "Search",
                    style = TextStyle(
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = GlanceTheme.colors.primary
                    ),
                    modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())
                )
            }
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (clips.isEmpty()) {
                Text(
                    text = "No recent clipboard clips yet.",
                    style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurfaceVariant)
                )
            } else {
                clips.forEach { clip ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable(
                                actionRunCallback<CopyClipAction>(
                                    actionParametersOf(ClipTextKey to clip.content)
                                )
                            )
                    ) {
                        Text(
                            text = clip.content.replace("\n", " ").take(48),
                            style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    companion object {
        val ClipTextKey = ActionParameters.Key<String>("clip_text")
    }
}

class CopyClipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val text = parameters[RecentClipsWidget.ClipTextKey] ?: return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TypeVault", text))
    }
}

class RecentClipsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentClipsWidget()
}
