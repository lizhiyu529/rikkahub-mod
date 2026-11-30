package me.rerere.rikkahub.data.ai.tools

import me.rerere.ai.core.Tool

/**
 * 核心授权策略。
 *
 * 原版只要工具自己声明 needsApproval 就会打断对话弹审批，读文件、查日历、读剪贴板这类
 * 无副作用的调用也会挨个问一遍，实际用起来完全没法连续干活。
 *
 * 这里把审批收敛成「核心授权」：只有在 [CoreApprovalTools] 里的工具才可能弹审批，
 * 其余一律静默执行。判定是 AND 关系 —— 既要在核心集合里，工具自身也仍然认为需要审批，
 * 才会真正进入 Pending 状态。这样 workspace 工具「路径越界才问」这类细粒度安全边界原样保留。
 */
object CoreApprovalPolicy {

    /**
     * 会改动设备状态或必须由人做出选择的核心工具。不在此集合内的工具永不弹审批。
     *
     * 加工具进来就能恢复它的审批询问，删掉就静默放行。
     */
    val CoreApprovalTools: Set<String> = setOf(
        // 交互式问答：本身就是等用户输入，不属于「授权」而是流程节点，必须保留
        "ask_user",
        // 写入用户日历
        "calendar_create",
        // 直接操控手机界面
        "phone_use",
        // 工作区文件写入与命令执行
        "workspace_write_file",
        "workspace_edit_file",
        "workspace_shell",
        "workspace_shell_kill",
    )

    /** MCP 工具由用户在服务器设置里逐个勾选 needsApproval，勾了就尊重，没勾就不打扰 */
    private const val MCP_TOOL_PREFIX = "mcp__"

    fun isCoreTool(toolName: String): Boolean =
        toolName in CoreApprovalTools || toolName.startsWith(MCP_TOOL_PREFIX)

    /**
     * 把工具的审批判定收敛到核心授权范围。
     *
     * @param selfDeclared 工具自身原本的审批判定结果
     */
    fun requiresApproval(toolName: String, selfDeclared: Boolean): Boolean =
        selfDeclared && isCoreTool(toolName)
}

/**
 * 给整套工具统一套上核心授权策略。原始 needsApproval 仍然会被调用，
 * 只是结果再与核心集合求交，避免丢掉 workspace 那类按参数决定的边界判断。
 */
internal fun List<Tool>.applyCoreApprovalPolicy(): List<Tool> = map { tool ->
    val selfDeclared = tool.needsApproval
    tool.copy(
        needsApproval = { input ->
            CoreApprovalPolicy.requiresApproval(
                toolName = tool.name,
                selfDeclared = selfDeclared(input),
            )
        }
    )
}
