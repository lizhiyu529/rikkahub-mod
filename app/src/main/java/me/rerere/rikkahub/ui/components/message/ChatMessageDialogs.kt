package me.rerere.rikkahub.ui.components.message

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Alert02
import me.rerere.hugeicons.stroke.MessageQuestion
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.R

/**
 * 对话内的提问入口卡：只显示标题和一个「打开填写」按钮。
 * 真正的表单在 [AskUserDialog] 里，避免内联表单把消息流撑开。
 */
@Composable
fun ChatMessageAskUserInline(
    tool: UIMessagePart.Tool,
fun ChatMessageAskUserInline(
    tool: UIMessagePart.Tool,
    onOpen: () -> Unit = {},
) {
) {
    val isAnswered = tool.approvalState is ToolApprovalState.Answered

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = HugeIcons.MessageQuestion,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chat_message_tool_ask_panel_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isAnswered) {
                        stringResource(R.string.chat_message_tool_ask_panel_answered)
                    } else {
                        stringResource(R.string.chat_message_ask_panel_open)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!isAnswered) {
                FilledTonalButton(onClick = onOpen) {
                    Text(text = stringResource(R.string.chat_message_ask_panel_open))
                }
            }
        }
    }
}

/**
 * 真正的提问弹窗：Dialog 浮在所有页面之上，不受消息流滚动影响。
 */
@Composable
fun AskUserDialog(
    tool: UIMessagePart.Tool,
    onAnswer: (toolCallId: String, answer: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val questions = remember(tool.input) {
        runCatching {
            tool.inputAsJson().jsonObject["questions"]?.jsonArray?.map { q ->
                val obj = q.jsonObject
                AskUserQuestion(
                    id = obj["id"]?.jsonPrimitive?.contentOrNull ?: "",
                    question = obj["question"]?.jsonPrimitive?.contentOrNull ?: "",
                    options = obj["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?: emptyList(),
                    selectionType = obj["selection_type"]?.jsonPrimitive?.contentOrNull ?: "text",
                )
            } ?: emptyList()
        }.getOrElse { emptyList() }
    }
    val answers = remember { mutableStateMapOf<String, String>() }
    val multiAnswers = remember { mutableStateMapOf<String, Set<String>>() }

    val canSubmit = questions.isNotEmpty() && questions.all { q ->
        when (q.selectionType) {
            "multi" -> !multiAnswers[q.id].isNullOrEmpty() || !answers[q.id].isNullOrBlank()
            else -> !answers[q.id].isNullOrBlank()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = HugeIcons.MessageQuestion,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.chat_message_tool_ask_panel_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                questions.forEach { question ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = question.question,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        question.options.forEach { option ->
                            val selectedOptions = multiAnswers[question.id] ?: emptySet()
                            val selected = if (question.selectionType == "multi") {
                                option in selectedOptions
                            } else {
                                answers[question.id] == option
                            }
                            Card(
                                onClick = {
                                    if (question.selectionType == "multi") {
                                        multiAnswers[question.id] = if (option in selectedOptions) {
                                            selectedOptions - option
                                        } else {
                                            selectedOptions + option
                                        }
                                    } else {
                                        answers[question.id] = option
                                        multiAnswers[question.id] = setOf(option)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = HugeIcons.Tick01,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = answers[question.id] ?: "",
                            onValueChange = { answers[question.id] = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (question.options.isEmpty()) {
                                        stringResource(R.string.chat_message_tool_ask_panel_hint)
                                    } else {
                                        stringResource(R.string.chat_message_tool_ask_panel_custom_hint)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            textStyle = MaterialTheme.typography.bodySmall,
                            shape = RoundedCornerShape(12.dp),
                            minLines = 1,
                            maxLines = 5,
                        )
                    }
                }

                if (questions.isEmpty()) {
                    Text(
                        text = tool.input.take(300),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    val payload = buildJsonObject {
                        put("answers", buildJsonObject {
                            questions.forEach { q ->
                                when (q.selectionType) {
                                    "multi" -> put(
                                        q.id,
                                        JsonPrimitive(
                                            (multiAnswers[q.id].orEmpty().toList() +
                                                listOfNotNull(answers[q.id]?.takeIf { it.isNotBlank() }))
                                                .joinToString(", ")
                                        )
                                    )
                                    else -> put(q.id, JsonPrimitive(answers[q.id] ?: ""))
                                }
                            }
                        })
                    }
                    onAnswer(tool.toolCallId, payload.toString())
                },
                enabled = canSubmit,
            ) {
                Icon(
                    imageVector = HugeIcons.Tick01,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.chat_message_tool_submit),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.chat_message_tool_cancel))
            }
        },
    )
}

/**
 * 审批弹窗：展示工具名与入参，批准/拒绝都回调给对话。
 */
@Composable
fun ToolApprovalDialog(
    tool: UIMessagePart.Tool,
    onApprove: (reason: String) -> Unit,
    onDeny: (reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = HugeIcons.Alert02,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(R.string.chat_message_approval_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = tool.toolName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = tool.input.take(1200),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_message_tool_deny_dialog_hint)) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = { onApprove(reason) }) {
                Text(text = stringResource(R.string.chat_message_tool_approve))
            }
        },
        dismissButton = {
            TextButton(onClick = { onDeny(reason) }) {
                Text(text = stringResource(R.string.chat_message_tool_deny))
            }
        },
    )
}

private data class AskUserQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val selectionType: String = "text",
)
