package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val providerId: String,
    val modelId: String,
    val isPinned: Boolean = false,
    val lastPreview: String = "",
    val messageCount: Int = 0,
    val syncPending: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user", "assistant", "tool", "system"
    val content: String,
    val toolName: String? = null,
    val codeLanguage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "provider_configs")
data class ProviderConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    val providerType: String, // "openai", "anthropic", "gemini", "openrouter", "groq", "ollama", "custom"
    val baseUrl: String,
    val defaultModel: String,
    val availableModelsCsv: String,
    val isEnabled: Boolean = true,
    val requiresApiKey: Boolean = true
) {
    val models: List<String>
        get() = (listOf(defaultModel) + availableModelsCsv.split(","))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}

@Entity(tableName = "mcp_servers")
data class McpServerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val presetType: String, // "github", "supabase", "vercel", "custom"
    val endpointUrl: String,
    val description: String = "",
    val isEnabled: Boolean = false,
    val status: String = "disconnected", // "connected", "disconnected", "error"
    val discoveredToolsJson: String = "[]",
    val lastTestedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val systemInstructions: String,
    val tagsCsv: String = "",
    val isInstalled: Boolean = true,
    val isEnabled: Boolean = false,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val tags: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
}

@Entity(tableName = "linux_logs")
data class LinuxLogEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val command: String,
    val output: String,
    val isError: Boolean = false,
    val mode: String = "local", // "local", "remote"
    val timestamp: Long = System.currentTimeMillis()
)

object OmniSeeds {
    fun defaultProviders(): List<ProviderConfigEntity> = listOf(
        ProviderConfigEntity(
            id = "openai",
            name = "OpenAI",
            providerType = "openai",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            availableModelsCsv = "gpt-4o,gpt-4o-mini,o3-mini,gpt-4.1-mini",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "anthropic",
            name = "Anthropic Claude",
            providerType = "anthropic",
            baseUrl = "https://api.anthropic.com/v1",
            defaultModel = "claude-3-5-sonnet-20241022",
            availableModelsCsv = "claude-3-7-sonnet-20250219,claude-3-5-sonnet-20241022,claude-3-5-haiku-20241022",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "gemini",
            name = "Google Gemini",
            providerType = "gemini",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            defaultModel = "gemini-flash-latest",
            availableModelsCsv = "gemini-flash-latest,gemini-pro-latest,gemini-2.5-flash,gemini-2.5-pro",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "openrouter",
            name = "OpenRouter",
            providerType = "openrouter",
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
            availableModelsCsv = "meta-llama/llama-3.3-70b-instruct:free,deepseek/deepseek-r1-0528:free,qwen/qwen3-coder:free,google/gemini-2.0-flash-exp:free,openai/gpt-4o-mini,anthropic/claude-3.5-sonnet",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "groq",
            name = "Groq",
            providerType = "groq",
            baseUrl = "https://api.groq.com/openai/v1",
            defaultModel = "llama-3.3-70b-versatile",
            availableModelsCsv = "llama-3.3-70b-versatile,llama-3.1-8b-instant,qwen-qwq-32b",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "opencode",
            name = "OpenCode Zen",
            providerType = "openai",
            baseUrl = "https://opencode.ai/zen/v1",
            defaultModel = "big-pickle",
            availableModelsCsv = "big-pickle,gpt-5-nano,glm-4.7-free,minimax-m2.5-free,deepseek-r1-0528,qwen3-coder,kimi-k2,grok-3",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "deepseek",
            name = "DeepSeek",
            providerType = "openai",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            availableModelsCsv = "deepseek-chat,deepseek-reasoner",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "grok",
            name = "Grok (xAI)",
            providerType = "openai",
            baseUrl = "https://api.x.ai/v1",
            defaultModel = "grok-3-mini",
            availableModelsCsv = "grok-3,grok-3-mini,grok-2-latest",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "antigravity",
            name = "Google Antigravity",
            providerType = "gemini",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            defaultModel = "gemini-flash-latest",
            availableModelsCsv = "gemini-flash-latest,gemini-pro-latest,gemini-2.5-flash,gemini-2.5-pro",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "qwen",
            name = "Qwen (DashScope)",
            providerType = "openai",
            baseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
            availableModelsCsv = "qwen-max,qwen-plus,qwen-turbo,qwen-coder-plus,qwq-plus",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "kimi",
            name = "Kimi (Moonshot)",
            providerType = "openai",
            baseUrl = "https://api.moonshot.ai/v1",
            defaultModel = "moonshot-v1-8k",
            availableModelsCsv = "kimi-k2-0711-preview,moonshot-v1-8k,moonshot-v1-32k,moonshot-v1-128k",
            requiresApiKey = true
        ),
        ProviderConfigEntity(
            id = "ollama",
            name = "Ollama (Offline / LAN)",
            providerType = "ollama",
            baseUrl = "http://10.0.2.2:11434",
            defaultModel = "llama3.2",
            availableModelsCsv = "llama3.2,qwen2.5-coder:7b,deepseek-r1:7b,gemma3:4b",
            requiresApiKey = false
        )
    )

    fun defaultMcpServers(): List<McpServerEntity> = listOf(
        McpServerEntity(
            id = "mcp_github",
            name = "GitHub MCP",
            presetType = "github",
            endpointUrl = "https://api.githubcopilot.com/mcp/",
            description = "Repositories, issues, pull requests, and code search",
            isEnabled = false,
            status = "disconnected"
        ),
        McpServerEntity(
            id = "mcp_supabase",
            name = "Supabase MCP",
            presetType = "supabase",
            endpointUrl = "https://mcp.supabase.com/mcp",
            description = "SQL queries, schema inspection, and Edge Functions",
            isEnabled = false,
            status = "disconnected"
        ),
        McpServerEntity(
            id = "mcp_vercel",
            name = "Vercel MCP",
            presetType = "vercel",
            endpointUrl = "https://mcp.vercel.com",
            description = "Deployments, build logs, and project management",
            isEnabled = false,
            status = "disconnected"
        )
    )

    fun defaultSkills(): List<SkillEntity> = emptyList()
}
