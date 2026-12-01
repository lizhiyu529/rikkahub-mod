package me.rerere.rikkahub.data.ai.tools

import me.rerere.ai.core.Tool

/**
 * 核心授权策略。
 *
 * 原版只要工具自己声明 needsApproval 就会打断对话弹审批，读文件、查日历、读剪贴板这类
 * 无副作用的调用也会挨个问一遍，实际用起来完全没法连续干活。
 *
 * 这里把审批收敛成「核心授权」：
 *
 * - [AlwaysApprove]：核心工具，会改动设备状态或本身就是流程节点，无条件弹审批
 * - 其余工具（含内置搜索、日历查询、剪贴板、图表、workspace 读写等）：一律静默执行，永不弹窗
 *
 * MCP 工具单独处理：用户在服务器设置里逐个勾了 needsApproval，勾了就尊重，没勾就不打扰。
 */
object CoreApprovalPolicy {

    /**
     * 会改动设备状态、或本身就是流程节点的核心工具。
     *
     * 这里只留三类：问答、写日历、操控手机。
     * 工作区写文件/改文件/执行命令一律不在此列——改动文件是高频操作，每次拦一下等于是把审批变成拷炮，
     * 实际用起来手指就废了。
     */
    val AlwaysApprove: Set<String> = setOf(
        // 交互式问答：本身就是等用户输入，不是授权而是流程节点
        "ask_user",
        // 写入用户日历
        "calendar_create",
        // 直接操控手机界面
        "phone_use",
    )

    /**
     * 是否询问取决于参数的敏感工具。这些工具自己的 needsApproval 已经实现了细粒度判断
     * （例如只有目标路径跳出工作区才拦），这里必须把决定权交还给它。
     */
    val DeferToTool: Set<String> = emptySet()

    /** MCP 工具由用户在服务器设置里逐个勾选 needsApproval */
    private const val MCP_TOOL_PREFIX = "mcp__"

    fun isCoreTool(toolName: String): Boolean = toolName in AlwaysApprove

    /**
     * 计算某个工具最终是否需要审批。
     *
     * @param selfDeclared 工具自身原本的审批判定结果
     */
    fun requiresApproval(toolName: String, selfDeclared: Boolean): Boolean = when {
        toolName in AlwaysApprove -> true
        toolName.startsWith(MCP_TOOL_PREFIX) -> selfDeclared
        else -> false
    }
}

/**
 * 给整套工具统一套上核心授权策略。
 *
 * 除 [CoreApprovalPolicy.AlwaysApprove] 里的核心工具外，其余工具一律静默执行，不再打断对话。
 * 用户手动勾选过 needsApproval 的 MCP 工具仍然保留询问。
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
