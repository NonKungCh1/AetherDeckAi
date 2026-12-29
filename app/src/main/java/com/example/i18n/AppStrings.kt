package com.example.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val displayName: String) {
    TH("th", "ภาษาไทย"),
    EN("en", "English")
}

@Immutable
interface OmniStrings {
    val appName: String
    val creatorLabel: String
    val creatorName: String

    // Navigation
    val navChat: String
    val navMcp: String
    val navSkills: String
    val navLinux: String
    val navSettings: String

    // Status & common
    val online: String
    val offline: String
    val offlineBanner: String
    val save: String
    val cancel: String
    val delete: String
    val edit: String
    val close: String
    val add: String
    val copy: String
    val copied: String
    val enabled: String
    val disabled: String
    val testConnection: String
    val testing: String
    val connected: String
    val disconnected: String
    val error: String
    val search: String
    val retry: String
    val done: String

    // Chat
    val newChat: String
    val chatHistory: String
    val searchChats: String
    val noChatsYet: String
    val welcomeTitle: String
    val welcomeSubtitle: String
    val quickSetupKeys: String
    val quickOpenSkills: String
    val quickOpenLinux: String
    val messageHint: String
    val send: String
    val stop: String
    val selectModel: String
    val activeSkills: String
    val activeMcp: String
    val missingKeyTitle: String
    val missingKeyHint: String
    val openSettings: String
    val runInLinux: String
    val previewHtml: String
    val pinChat: String
    val unpinChat: String
    val deleteChat: String
    val thinking: String
    val promptSuggest1: String
    val promptSuggest2: String
    val promptSuggest3: String
    val toolExecuted: String
    val offlineChatHint: String
    val clearChatConfirm: String

    // MCP Hub
    val mcpTitle: String
    val mcpSubtitle: String
    val addCustomMcp: String
    val editMcp: String
    val mcpNameLabel: String
    val mcpEndpointLabel: String
    val mcpTokenLabel: String
    val mcpTokenHint: String
    val mcpDescLabel: String
    val mcpPresetLabel: String
    val syncTools: String
    val discoveredTools: String
    val noToolsDiscovered: String
    val mcpSecurityNote: String
    val mcpTestSuccess: String
    val mcpTestFailed: String
    val mcpConnectedCount: String
    val mcpNoKeyBadge: String
    val mcpWebAuthBadge: String
    val mcpAuthRequired: String
    val mcpOpenConnectPage: String
    val mcpConnectButton: String
    val mcpTokenOptionalHint: String
    val mcpAutoOpenAuthHint: String
    val mcpNoBrowserError: String

    // Skills Library
    val skillsTitle: String
    val skillsSubtitle: String
    val createSkill: String
    val editSkill: String
    val importMarkdown: String
    val skillNameLabel: String
    val skillDescLabel: String
    val skillCategoryLabel: String
    val skillInstructionsLabel: String
    val skillTagsLabel: String
    val skillBuiltInBadge: String
    val skillCustomBadge: String
    val skillInstalled: String
    val skillNotInstalled: String
    val installSkill: String
    val uninstallSkill: String
    val allCategories: String
    val skillsActiveCount: String
    val importPasteHint: String

    // Linux Workspace
    val linuxTitle: String
    val linuxSubtitle: String
    val modeLocalSandbox: String
    val modeRemoteLinux: String
    val badgeLocalSandbox: String
    val badgeLiveRemote: String
    val tabTerminal: String
    val tabFiles: String
    val tabPreview: String
    val commandHint: String
    val runCommand: String
    val clearTerminal: String
    val configureRemote: String
    val remoteUrlLabel: String
    val remoteTokenLabel: String
    val remoteUrlHint: String
    val remoteNotice: String
    val localSandboxNotice: String
    val emptyFiles: String
    val emptyPreview: String
    val fileViewer: String
    val runPreviewSample: String
    val terminalWelcome: String
    val quickCmdLs: String
    val quickCmdTree: String
    val quickCmdUname: String
    val quickCmdDemoHtml: String

    // Settings
    val settingsTitle: String
    val sectionProviders: String
    val sectionCloudSync: String
    val sectionPreferences: String
    val sectionAbout: String
    val addCustomProvider: String
    val apiKeyLabel: String
    val baseUrlLabel: String
    val modelIdLabel: String
    val keyStoredLocally: String
    val fetchOllamaModels: String
    val modelsUpdated: String
    val providerKeySaved: String
    val providerKeyMissing: String
    val providerReadyOffline: String
    val fetchModelsBtn: String
    val selectModelLabel: String
    val configuredProvidersHeader: String
    val setupKeyToUse: String
    val modelsAutoHint: String
    val signInWithGoogle: String
    val signOut: String
    val signedInAs: String
    val notSignedIn: String
    val syncNow: String
    val syncing: String
    val lastSynced: String
    val neverSynced: String
    val syncSuccess: String
    val syncFailed: String
    val syncPrivacyNote: String
    val languageLabel: String
    val themeLabel: String
    val themeDark: String
    val themeLight: String
    val themeSystem: String
    val aboutDesc: String
    val versionLabel: String
    val securitySummaryTitle: String
    val securitySummaryBody: String

    // Optional Windows-like Linux Desktop & AI Control
    val desktopTab: String
    val desktopInstallTitle: String
    val desktopInstallSubtitle: String
    val desktopInstallButton: String
    val desktopInstalling: String
    val desktopUninstall: String
    val desktopLaunchButton: String
    val desktopBackToTerminal: String
    val desktopAiControl: String
    val desktopAiRunning: String
    val desktopAiStop: String
    val desktopAiTaskHint: String
    val desktopTaskDashboard: String
    val desktopTaskSysCheck: String
    val desktopTaskEditReadme: String
    val desktopStartMenu: String
    val desktopAppTerminal: String
    val desktopAppFiles: String
    val desktopAppEditor: String
    val desktopAppPreview: String
    val desktopSimulationBadge: String
    val desktopInstallStep1: String
    val desktopInstallStep2: String
    val desktopInstallStep3: String
    val desktopAiNote: String

    // Minimal Chat & Navigation Drawer
    val greetingMorning: String
    val greetingAfternoon: String
    val greetingEvening: String
    val whatShouldWeWorkOn: String
    val describeTaskHint: String
    val modeCloud: String
    val modeLocal: String
    val modePc: String
    val modePcConnected: String
    val modePcOffline: String
    val noContextPill: String
    val openMenu: String
    val pinnedChats: String
    val recentChats: String
    val keyReadyLabel: String
    val quickActions: String

    // Unified Tools (MCP & Skills)
    val navTools: String
    val toolsTitle: String
    val toolsSubtitle: String
    val sectionAll: String
    val sectionMcp: String
    val sectionSkills: String

    // Provider editor dialog
    val providerNameLabel: String
    val modelsCsvLabel: String
    val showKey: String
    val hideKey: String

    // Attachments & Scoped Folder Access
    val attachImage: String
    val attachAudio: String
    val attachAnyFile: String
    val grantFolderAccess: String
    val revokeFolderAccess: String
    val folderAccessTitle: String
    val folderAccessActive: String
    val folderAccessEmpty: String
    val outsideFilePermTitle: String
    val outsideFilePermBody: String
    val allowAccess: String
    val attachmentAdded: String
    val attachmentFailed: String
    val folderGrantedMsg: String
    val folderRevokedMsg: String
    val attachmentLimitHint: String

    // Enhanced Skill Import
    val importTabPaste: String
    val importTabFileZip: String
    val importTabGithub: String
    val pickSkillFileBtn: String
    val skillFileSupportedHint: String
    val githubUrlLabel: String
    val githubUrlHint: String
    val importFetchBtn: String
    val skillImportedCount: String
    val skillImportFailed: String

    // Multi-model AI Groups
    val aiGroupsTitle: String
    val createGroupBtn: String
    val editGroupTitle: String
    val groupNameLabel: String
    val selectGroupMembersHint: String
    val leadModelLabel: String
    val groupModeBadge: String
    val groupNeedMembersError: String
    val groupEmptyHint: String
    val groupNoReadyMembers: String
    val groupSummaryHeader: String
    val groupThinkingLabel: String
    val groupSearchHint: String
    val groupAllProvidersLabel: String
    val groupSelectedCountLabel: String
    val groupTotalModelsLabel: String

    // First-launch Permissions & Notifications
    val permOnboardingTitle: String
    val permOnboardingSubtitle: String
    val permNotifTitle: String
    val permNotifDesc: String
    val permFolderTitle: String
    val permFolderDesc: String
    val permImagesTitle: String
    val permImagesDesc: String
    val permAllowBtn: String
    val permGrantedBadge: String
    val permReadyBadge: String
    val permSelectFolderBtn: String
    val permVerifyImagesBtn: String
    val permContinueBtn: String
    val permSkipBtn: String
    val permNotifSettingsTitle: String
    val permNotifSettingsGranted: String
    val permNotifSettingsDenied: String
    val permNotifSettingsEnableBtn: String
    val permNotifOpenSettingsBtn: String

    // App Updates & Unknown Apps Install Permission
    val updateCardTitle: String
    val updateCurrentVersionLabel: String
    val updateRepoLabel: String
    val updateRepoHint: String
    val updateSaveRepoBtn: String
    val updateCheckBtn: String
    val updateCheckingLabel: String
    val updateUpToDateLabel: String
    val updateAvailableBadge: String
    val updateNewVersionTitle: String
    val updateDownloadInstallBtn: String
    val updateInstallNowBtn: String
    val updateDownloadingLabel: String
    val updateOpenReleaseBtn: String
    val updateNoRepoHint: String
    val updateNoApkAssetHint: String
    val updateLastCheckedLabel: String
    val updateNeverCheckedLabel: String
    val updateRepoSavedMsg: String
    val updateRepoInvalidMsg: String
    val updateInstallPermTitle: String
    val updateInstallPermGranted: String
    val updateInstallPermDenied: String
    val updateInstallPermBtn: String
    val updateInstallDialogTitle: String
    val updateInstallDialogBody: String
    val updateInstallDialogConfirm: String
    val updateDrawerBadge: String
    val updatePolicyNote: String
}

object ThaiStrings : OmniStrings {
    override val appName = "AetherDeckAi"
    override val creatorLabel = "ผู้สร้าง"
    override val creatorName = "NonKungCh"

    override val navChat = "แชท"
    override val navMcp = "MCP"
    override val navSkills = "สกิล"
    override val navLinux = "Linux"
    override val navSettings = "ตั้งค่า"

    override val online = "ออนไลน์"
    override val offline = "ออฟไลน์"
    override val offlineBanner = "กำลังใช้งานแบบออฟไลน์ — ประวัติ, สกิล และ Ollama ในวง LAN ยังใช้ได้ปกติ"
    override val save = "บันทึก"
    override val cancel = "ยกเลิก"
    override val delete = "ลบ"
    override val edit = "แก้ไข"
    override val close = "ปิด"
    override val add = "เพิ่ม"
    override val copy = "คัดลอก"
    override val copied = "คัดลอกแล้ว"
    override val enabled = "เปิดใช้งาน"
    override val disabled = "ปิดอยู่"
    override val testConnection = "ทดสอบเชื่อมต่อ"
    override val testing = "กำลังทดสอบ..."
    override val connected = "เชื่อมต่อแล้ว"
    override val disconnected = "ยังไม่เชื่อมต่อ"
    override val error = "ผิดพลาด"
    override val search = "ค้นหา"
    override val retry = "ลองใหม่"
    override val done = "เสร็จสิ้น"

    override val newChat = "แชทใหม่"
    override val chatHistory = "ประวัติการแชท"
    override val searchChats = "ค้นหาแชท..."
    override val noChatsYet = "ยังไม่มีประวัติการแชท"
    override val welcomeTitle = "ยินดีต้อนรับสู่ AetherDeckAi"
    override val welcomeSubtitle = "สตูดิโอ AI หลายโมเดลที่เชื่อม API Key ของคุณเอง, MCP, สกิล และ Linux Workspace"
    override val quickSetupKeys = "ใส่ API Key / Ollama"
    override val quickOpenSkills = "เลือกสกิล AI"
    override val quickOpenLinux = "เปิด Linux Workspace"
    override val messageHint = "พิมพ์ข้อความ หรือถาม AI..."
    override val send = "ส่ง"
    override val stop = "หยุด"
    override val selectModel = "เลือกโมเดล"
    override val activeSkills = "สกิลที่เปิด"
    override val activeMcp = "MCP ที่เชื่อม"
    override val missingKeyTitle = "ยังไม่ได้ตั้งค่า API Key"
    override val missingKeyHint = "เพิ่ม API Key ของผู้ให้บริการนี้ หรือสลับไปใช้ Ollama แบบออฟไลน์เพื่อเริ่มแชท"
    override val openSettings = "ไปที่ตั้งค่า"
    override val runInLinux = "รันใน Linux"
    override val previewHtml = "แสดงผล HTML"
    override val pinChat = "ปักหมุด"
    override val unpinChat = "เลิกปักหมุด"
    override val deleteChat = "ลบแชท"
    override val thinking = "กำลังประมวลผล..."
    override val promptSuggest1 = "สร้างหน้าเว็บ Dashboard HTML/CSS สไตล์โทนเข้มให้ดูหน่อย"
    override val promptSuggest2 = "ช่วยรีวิวและอธิบายแนวทางออกแบบ REST API ที่ปลอดภัย"
    override val promptSuggest3 = "สรุปคำสั่ง Linux สำหรับตรวจสอบ Docker และ Log"
    override val toolExecuted = "ทำงานร่วมกับเครื่องมือ"
    override val offlineChatHint = "ออฟไลน์: เชื่อมได้เฉพาะ Ollama / Local URL"
    override val clearChatConfirm = "ต้องการลบแชทนี้หรือไม่?"

    override val mcpTitle = "เชื่อมต่อ MCP"
    override val mcpSubtitle = "เชื่อมเครื่องมือภายนอก เช่น GitHub, Supabase, Vercel และ MCP แบบไม่ต้องใช้คีย์"
    override val addCustomMcp = "เพิ่ม MCP กำหนดเอง"
    override val editMcp = "แก้ไข MCP"
    override val mcpNameLabel = "ชื่อเซิร์ฟเวอร์ MCP"
    override val mcpEndpointLabel = "Endpoint URL (HTTP / JSON-RPC)"
    override val mcpTokenLabel = "Auth Token (ไม่บังคับ — เก็บเฉพาะในเครื่อง)"
    override val mcpTokenHint = "เว้นว่างได้สำหรับ MCP ที่เปิดสาธารณะหรือเชื่อมผ่านเว็บ (เข้ารหัสในเครื่อง)"
    override val mcpDescLabel = "คำอธิบาย"
    override val mcpPresetLabel = "ประเภทบริการ"
    override val syncTools = "ดึงรายการ Tools"
    override val discoveredTools = "Tools ที่พบ"
    override val noToolsDiscovered = "ยังไม่มีรายการ Tools — กด \"เชื่อมต่อ\" เพื่อเชื่อมแบบไม่ใช้คีย์หรือเปิดหน้ายืนยันตัวตน"
    override val mcpSecurityNote = "MCP บางตัวไม่จำเป็นต้องใส่ API Key — กดเชื่อมต่อได้ทันที หากต้องล็อกอินแอปจะเปิดหน้าเว็บให้อัตโนมัติ"
    override val mcpTestSuccess = "เชื่อมต่อ MCP สำเร็จ"
    override val mcpTestFailed = "เชื่อมต่อ MCP ไม่สำเร็จ"
    override val mcpConnectedCount = "เปิดใช้งาน"
    override val mcpNoKeyBadge = "ไม่ต้องใช้คีย์"
    override val mcpWebAuthBadge = "เชื่อมผ่านเว็บ"
    override val mcpAuthRequired = "ต้องยืนยันตัวตนผ่านเว็บ"
    override val mcpOpenConnectPage = "เปิดหน้าเชื่อมต่อ"
    override val mcpConnectButton = "เชื่อมต่อ"
    override val mcpTokenOptionalHint = "ไม่บังคับ — เว้นว่างได้สำหรับ MCP ที่ไม่ต้องใช้ API Key หรือเชื่อมผ่านเว็บ"
    override val mcpAutoOpenAuthHint = "ต้องใช้ Token หรือกดปุ่มด้านล่างเพื่อสร้างคีย์แล้วนำมาวาง"
    override val mcpNoBrowserError = "ไม่พบแอปเบราว์เซอร์สำหรับเปิดลิงก์นี้"

    override val skillsTitle = "คลังสกิล AI"
    override val skillsSubtitle = "ยังไม่มีสกิลเริ่มต้น — สร้างเอง นำเข้าไฟล์/.zip หรือวางลิงก์ GitHub ได้เลย"
    override val createSkill = "สร้างสกิลใหม่"
    override val editSkill = "แก้ไขสกิล"
    override val importMarkdown = "นำเข้า Markdown"
    override val skillNameLabel = "ชื่อสกิล"
    override val skillDescLabel = "คำอธิบายสั้นๆ"
    override val skillCategoryLabel = "หมวดหมู่"
    override val skillInstructionsLabel = "คำสั่งระบบ (System Instructions / Markdown)"
    override val skillTagsLabel = "แท็ก (คั่นด้วยลูกน้ำ)"
    override val skillBuiltInBadge = "ในตัว"
    override val skillCustomBadge = "กำหนดเอง"
    override val skillInstalled = "ติดตั้งแล้ว"
    override val skillNotInstalled = "ยังไม่ติดตั้ง"
    override val installSkill = "ติดตั้ง"
    override val uninstallSkill = "ถอนติดตั้ง"
    override val allCategories = "ทั้งหมด"
    override val skillsActiveCount = "เปิดใช้อยู่"
    override val importPasteHint = "วางเนื้อหา Markdown ของสกิลที่นี่ (บรรทัดแรกเป็นชื่อได้)..."

    override val linuxTitle = "Linux Workspace"
    override val linuxSubtitle = "ดูการทำงานของ AI ผ่าน Terminal, ไฟล์โค้ด และหน้าต่าง Preview"
    override val modeLocalSandbox = "Local Sandbox"
    override val modeRemoteLinux = "Remote Linux"
    override val badgeLocalSandbox = "Local Sandbox Mode"
    override val badgeLiveRemote = "Live Remote Linux"
    override val tabTerminal = "Terminal"
    override val tabFiles = "ไฟล์"
    override val tabPreview = "Preview"
    override val commandHint = "พิมพ์คำสั่ง Linux เช่น ls, cat index.html, help"
    override val runCommand = "รันคำสั่ง"
    override val clearTerminal = "ล้างหน้าจอ"
    override val configureRemote = "ตั้งค่าเซิร์ฟเวอร์"
    override val remoteUrlLabel = "Remote Linux API URL"
    override val remoteTokenLabel = "Bearer Token (เก็บเฉพาะในเครื่อง)"
    override val remoteUrlHint = "รองรับ POST /exec ส่งคืน JSON { stdout, stderr }"
    override val remoteNotice = "เชื่อมต่อกับเซิร์ฟเวอร์ Linux ภายนอกของคุณเอง"
    override val localSandboxNotice = "โหมดจำลองในเครื่อง — ทดลองคำสั่ง จัดการไฟล์ และดู Live Preview ได้ทันทีโดยไม่ต้องมีเซิร์ฟเวอร์"
    override val emptyFiles = "ยังไม่มีไฟล์ในเวิร์กสเปซ"
    override val emptyPreview = "ยังไม่มีไฟล์ HTML สำหรับแสดงผล — กดปุ่ม \"Preview\" จากโค้ดในแชท หรือรันคำสั่งสร้าง demo"
    override val fileViewer = "ดูเนื้อหาไฟล์"
    override val runPreviewSample = "สร้างหน้า Demo HTML"
    override val terminalWelcome = "AetherDeckAi Linux Workspace พร้อมใช้งาน — พิมพ์ help เพื่อดูคำสั่งที่รองรับ"
    override val quickCmdLs = "ls -la"
    override val quickCmdTree = "find ."
    override val quickCmdUname = "uname -a"
    override val quickCmdDemoHtml = "สร้าง demo.html"

    override val settingsTitle = "ตั้งค่า"
    override val sectionProviders = "API Keys & ผู้ให้บริการ AI"
    override val sectionCloudSync = "บัญชี Google & Cloud Sync"
    override val sectionPreferences = "ภาษาและธีม"
    override val sectionAbout = "เกี่ยวกับแอป"
    override val addCustomProvider = "เพิ่มผู้ให้บริการกำหนดเอง"
    override val apiKeyLabel = "API Key"
    override val baseUrlLabel = "Base URL"
    override val modelIdLabel = "ชื่อโมเดลเริ่มต้น"
    override val keyStoredLocally = "เข้ารหัสเก็บไว้ในเครื่องเท่านั้น"
    override val fetchOllamaModels = "ดึงรายชื่อโมเดลจาก Ollama"
    override val modelsUpdated = "อัปเดตรายชื่อโมเดลแล้ว"
    override val providerKeySaved = "มี Key พร้อมใช้"
    override val providerKeyMissing = "ยังไม่มี Key"
    override val providerReadyOffline = "รองรับออฟไลน์ / LAN"
    override val fetchModelsBtn = "ดึงโมเดล"
    override val selectModelLabel = "โมเดล AI (ดึงอัตโนมัติ)"
    override val configuredProvidersHeader = "พร้อมใช้งาน"
    override val setupKeyToUse = "แตะเพื่อใส่คีย์"
    override val modelsAutoHint = "ดึงรายชื่อโมเดลจาก API Key ที่ตั้งไว้โดยอัตโนมัติ"
    override val signInWithGoogle = "เข้าสู่ระบบด้วย Google"
    override val signOut = "ออกจากระบบ"
    override val signedInAs = "เชื่อมต่อแล้ว"
    override val notSignedIn = "ยังไม่ได้เข้าสู่ระบบ — ข้อมูลเก็บในเครื่องแบบออฟไลน์"
    override val syncNow = "ซิงก์ทันที"
    override val syncing = "กำลังซิงก์..."
    override val lastSynced = "ซิงก์ล่าสุด"
    override val neverSynced = "ยังไม่เคยซิงก์"
    override val syncSuccess = "ซิงก์แชท, ตั้งค่า, API Key (เข้ารหัส), สกิล และ MCP สำเร็จ"
    override val syncFailed = "ซิงก์ไม่สำเร็จ"
    override val syncPrivacyNote = "จำข้อมูลแชท, การตั้งค่า, สกิล, MCP และ API Key (เข้ารหัส AES-256-GCM ผูกกับบัญชีของคุณ) เมื่อล็อกอินหรือสมัครใหม่"
    override val languageLabel = "ภาษาแอปพลิเคชัน"
    override val themeLabel = "โหมดสีหน้าจอ"
    override val themeDark = "โหมดมืด"
    override val themeLight = "โหมดสว่าง"
    override val themeSystem = "ตามระบบ"
    override val aboutDesc = "แอปแชท AI แบบ Multi-Provider BYOK พร้อม MCP, ระบบสกิล, Linux Workspace และโหมดออฟไลน์ในเครื่อง"
    override val versionLabel = "เวอร์ชัน 2.3.1-bata"
    override val securitySummaryTitle = "ความปลอดภัยและข้อมูลส่วนตัว"
    override val securitySummaryBody = "API Keys และ Token ทั้งหมดถูกเข้ารหัสด้วย Android Keystore บนเครื่องเท่านั้น และหน้าต่าง Preview ปิดการเข้าถึงไฟล์ระบบและสคริปต์ภายนอก"

    override val desktopTab = "Desktop"
    override val desktopInstallTitle = "AetherOS Desktop (สไตล์ Windows)"
    override val desktopInstallSubtitle = "หน้าต่าง Linux Desktop จำลองหน้าตาคล้าย Windows (แนว Zorin OS / Linux Mint) พร้อม Taskbar, Start Menu, แอปหน้าต่างลอย และให้ AI ควบคุมเมาส์ทำงานแทนได้ — ไม่ติดตั้งก็ใช้ Terminal ได้ตามปกติ"
    override val desktopInstallButton = "ติดตั้ง Desktop Mode"
    override val desktopInstalling = "กำลังติดตั้ง..."
    override val desktopUninstall = "ถอนติดตั้ง Desktop"
    override val desktopLaunchButton = "เปิด Desktop"
    override val desktopBackToTerminal = "สลับกลับไป Terminal"
    override val desktopAiControl = "ให้ AI ควบคุม"
    override val desktopAiRunning = "AI กำลังควบคุมหน้าจอ"
    override val desktopAiStop = "หยุด AI"
    override val desktopAiTaskHint = "สั่งงาน เช่น สร้างหน้าเว็บ, ตรวจไฟล์, แก้ README..."
    override val desktopTaskDashboard = "สร้างและเปิด Dashboard"
    override val desktopTaskSysCheck = "เช็คระบบ & ดูไฟล์"
    override val desktopTaskEditReadme = "แก้ README.md"
    override val desktopStartMenu = "เมนูเริ่ม"
    override val desktopAppTerminal = "Terminal"
    override val desktopAppFiles = "ไฟล์"
    override val desktopAppEditor = "Code Editor"
    override val desktopAppPreview = "Preview"
    override val desktopSimulationBadge = "Desktop Simulation"
    override val desktopInstallStep1 = "กำลังเตรียม Window Manager..."
    override val desktopInstallStep2 = "กำลังติดตั้ง Taskbar & Start Menu..."
    override val desktopInstallStep3 = "กำลังเชื่อมระบบ AI Cursor Control..."
    override val desktopAiNote = "เลือกงานอัตโนมัติหรือพิมพ์คำสั่งเพื่อให้ AI เคลื่อนเมาส์ เปิดแอป รันคำสั่งจริง และแสดงผลให้ดู"

    override val greetingMorning = "สวัสดีตอนเช้า"
    override val greetingAfternoon = "สวัสดีตอนบ่าย"
    override val greetingEvening = "สวัสดีตอนเย็น"
    override val whatShouldWeWorkOn = "วันนี้เราจะทำอะไรดี?"
    override val describeTaskHint = "อธิบายงานที่ต้องการ หรือถามคำถาม..."
    override val modeCloud = "Cloud"
    override val modeLocal = "Local"
    override val modePc = "PC"
    override val modePcConnected = "PC พร้อม"
    override val modePcOffline = "PC ยังไม่เชื่อม"
    override val noContextPill = "ยังไม่เลือกสกิล"
    override val openMenu = "เปิดเมนูแชท"
    override val pinnedChats = "ปักหมุดแล้ว"
    override val recentChats = "แชทล่าสุด"
    override val keyReadyLabel = "พร้อมใช้งาน"
    override val quickActions = "ทางลัด"

    override val navTools = "ส่วนเสริม"
    override val toolsTitle = "MCP & สกิล AI"
    override val toolsSubtitle = "จัดการเซิร์ฟเวอร์ MCP และคลังสกิลแยกหมวดหมู่ในหน้าเดียว"
    override val sectionAll = "ทั้งหมด"
    override val sectionMcp = "เชื่อมต่อ MCP"
    override val sectionSkills = "คลังสกิล AI"

    override val providerNameLabel = "ชื่อผู้ให้บริการ"
    override val modelsCsvLabel = "รายชื่อโมเดล (คั่นด้วยลูกน้ำ)"
    override val showKey = "แสดง Key"
    override val hideKey = "ซ่อน Key"

    override val attachImage = "แนบรูปภาพ"
    override val attachAudio = "แนบไฟล์เสียง"
    override val attachAnyFile = "แนบไฟล์ทุกชนิด"
    override val grantFolderAccess = "อนุญาตโฟลเดอร์ให้ AI ดูในเครื่อง"
    override val revokeFolderAccess = "ยกเลิกสิทธิ์โฟลเดอร์"
    override val folderAccessTitle = "สิทธิ์เข้าถึงโฟลเดอร์ในเครื่อง"
    override val folderAccessActive = "AI เข้าถึงได้:"
    override val folderAccessEmpty = "ยังไม่ได้เลือกโฟลเดอร์ — AI จะอ่านเฉพาะไฟล์ที่คุณอนุญาตเท่านั้น"
    override val outsideFilePermTitle = "ขออนุญาตเข้าถึงไฟล์"
    override val outsideFilePermBody = "ไฟล์หรือข้อมูลนี้อยู่นอกโฟลเดอร์ที่อนุญาตไว้ คุณต้องการอนุญาตให้เลือกและให้ AI อ่านไฟล์นี้หรือไม่?"
    override val allowAccess = "อนุญาต"
    override val attachmentAdded = "แนบไฟล์แล้ว"
    override val attachmentFailed = "อ่านไฟล์ไม่สำเร็จ"
    override val folderGrantedMsg = "อนุญาตให้ AI ดูไฟล์ในโฟลเดอร์แล้ว"
    override val folderRevokedMsg = "ยกเลิกสิทธิ์โฟลเดอร์แล้ว"
    override val attachmentLimitHint = "รองรับรูปภาพ, เสียง (mp3/wav/m4a/ogg), PDF, โค้ด, เอกสาร และ ZIP"

    override val importTabPaste = "วางข้อความ"
    override val importTabFileZip = "ไฟล์ / ZIP"
    override val importTabGithub = "GitHub"
    override val pickSkillFileBtn = "เลือกไฟล์สกิล (.md / .txt / .json / .zip)"
    override val skillFileSupportedHint = "รองรับ .md, .txt, .json, .yaml และแพ็กไฟล์ .zip (นำเข้าหลายสกิลพร้อมกันได้)"
    override val githubUrlLabel = "ลิงก์ GitHub Repo หรือไฟล์"
    override val githubUrlHint = "เช่น https://github.com/user/repo หรือลิงก์ไฟล์ SKILL.md"
    override val importFetchBtn = "ดึงและติดตั้งสกิล"
    override val skillImportedCount = "นำเข้าสกิลสำเร็จ"
    override val skillImportFailed = "นำเข้าสกิลไม่สำเร็จ"

    override val aiGroupsTitle = "กลุ่มโมเดล AI (ช่วยกันคิด)"
    override val createGroupBtn = "สร้างกลุ่ม"
    override val editGroupTitle = "แก้ไขกลุ่มโมเดล AI"
    override val groupNameLabel = "ชื่อกลุ่ม เช่น ทีมวิเคราะห์โค้ด"
    override val selectGroupMembersHint = "เลือกอย่างน้อย 2 โมเดลให้ช่วยกันวิเคราะห์คำถาม"
    override val leadModelLabel = "โมเดลสรุปคำตอบหลัก"
    override val groupModeBadge = "กลุ่ม AI"
    override val groupNeedMembersError = "กรุณาเลือกโมเดลอย่างน้อย 2 ตัว"
    override val groupEmptyHint = "ยังไม่มีกลุ่ม AI — กด \"สร้างกลุ่ม\" เพื่อรวมหลายโมเดลมาช่วยกันคิด"
    override val groupNoReadyMembers = "ไม่มีโมเดลในกลุ่มที่ตั้งค่า API Key ไว้"
    override val groupSummaryHeader = "ข้อสรุปรวม"
    override val groupThinkingLabel = "กำลังให้โมเดลในกลุ่มช่วยกันคิด..."
    override val groupSearchHint = "ค้นหาโมเดลหรือผู้ให้บริการ..."
    override val groupAllProvidersLabel = "ทั้งหมด"
    override val groupSelectedCountLabel = "เลือกแล้ว"
    override val groupTotalModelsLabel = "โมเดลทั้งหมด"

    override val permOnboardingTitle = "ตั้งค่าสิทธิ์การใช้งาน"
    override val permOnboardingSubtitle = "อนุญาตสิทธิ์ที่จำเป็นเพียงครั้งเดียว เพื่อให้ AetherDeckAi แจ้งเตือนและทำงานกับไฟล์หรือรูปภาพได้สะดวก"
    override val permNotifTitle = "การแจ้งเตือน"
    override val permNotifDesc = "แจ้งเตือนเมื่อ AI ตอบกลับเสร็จตอนพับแอป นำเข้าสกิลเสร็จ หรือสถานะการเชื่อมต่อ MCP เปลี่ยน"
    override val permFolderTitle = "สิทธิ์เข้าถึงไฟล์"
    override val permFolderDesc = "กดอนุญาตเพียงครั้งเดียวเพื่อเปิดโฟลเดอร์ไฟล์ให้ AI อ่านได้ทุกไฟล์ภายในโดยไม่ต้องมานั่งเลือกทีละไฟล์ (ตามมาตรฐานความปลอดภัยของ Android)"
    override val permImagesTitle = "สิทธิ์ใช้รูปภาพ"
    override val permImagesDesc = "กดอนุญาตเพื่อพร้อมแนบรูปภาพได้ทุกรูปและหลายรูปพร้อมกันทันทีจากคลังภาพ (ใช้ Android Photo Picker ไม่ต้องขอสิทธิ์เข้าถึงทั้งเครื่อง)"
    override val permAllowBtn = "อนุญาตการแจ้งเตือน"
    override val permGrantedBadge = "อนุญาตแล้ว"
    override val permReadyBadge = "พร้อมใช้งาน"
    override val permSelectFolderBtn = "อนุญาตเข้าถึงไฟล์"
    override val permVerifyImagesBtn = "อนุญาตใช้รูปภาพทุกรูป"
    override val permContinueBtn = "เริ่มใช้งาน"
    override val permSkipBtn = "ข้ามไปก่อน"
    override val permNotifSettingsTitle = "สิทธิ์การแจ้งเตือน"
    override val permNotifSettingsGranted = "เปิดใช้งานแล้ว — แจ้งเตือนเมื่อ AI ตอบเสร็จ, นำเข้าสกิล และ MCP เปลี่ยนสถานะ"
    override val permNotifSettingsDenied = "ยังไม่ได้รับอนุญาต — เปิดสิทธิ์เพื่อให้แอปแจ้งเตือนได้"
    override val permNotifSettingsEnableBtn = "ขอสิทธิ์แจ้งเตือน"
    override val permNotifOpenSettingsBtn = "เปิดตั้งค่าระบบ"

    override val updateCardTitle = "อัปเดตแอป"
    override val updateCurrentVersionLabel = "เวอร์ชันปัจจุบัน"
    override val updateRepoLabel = "เว็บไซต์อัปเดต หรือ GitHub (URL / owner/repo)"
    override val updateRepoHint = "เช่น https://.../updates.json หรือ NonKungCh/AetherDeckAi"
    override val updateSaveRepoBtn = "บันทึก"
    override val updateCheckBtn = "ตรวจสอบอัปเดต"
    override val updateCheckingLabel = "กำลังตรวจสอบเวอร์ชันใหม่..."
    override val updateUpToDateLabel = "คุณใช้เวอร์ชันล่าสุดแล้ว"
    override val updateAvailableBadge = "มีอัปเดต"
    override val updateNewVersionTitle = "พบเวอร์ชันใหม่"
    override val updateDownloadInstallBtn = "ดาวน์โหลดและอัปเดต"
    override val updateInstallNowBtn = "ติดตั้งอัปเดตเลย"
    override val updateDownloadingLabel = "กำลังดาวน์โหลด APK..."
    override val updateOpenReleaseBtn = "เปิดหน้า Release"
    override val updateNoRepoHint = "ระบุ URL เว็บไซต์ (ดึง updates.json) หรือชื่อคลัง GitHub (owner/repo)"
    override val updateNoApkAssetHint = "ไม่พบไฟล์ .apk ใน Release นี้ กรุณาเปิดหน้า Release เพื่อดาวน์โหลด"
    override val updateLastCheckedLabel = "ตรวจล่าสุด"
    override val updateNeverCheckedLabel = "ยังไม่เคยตรวจสอบ"
    override val updateRepoSavedMsg = "บันทึกแหล่งอัปเดตแล้ว"
    override val updateRepoInvalidMsg = "รูปแบบไม่ถูกต้อง กรุณาใส่ https:// URL หรือ GitHub owner/repo"
    override val updateInstallPermTitle = "สิทธิ์ติดตั้งแอปภายนอก"
    override val updateInstallPermGranted = "อนุญาตแล้ว — พร้อมติดตั้งไฟล์อัปเดต APK"
    override val updateInstallPermDenied = "ยังไม่ได้รับอนุญาต — ต้องเปิดสิทธิ์ก่อนอัปเดตจาก APK"
    override val updateInstallPermBtn = "อนุญาตการติดตั้ง"
    override val updateInstallDialogTitle = "ต้องอนุญาตติดตั้งแอปภายนอก"
    override val updateInstallDialogBody = "เพื่อให้อัปเดตแอป AetherDeckAi จากไฟล์ APK ได้ กรุณาเปิดสิทธิ์ \"ติดตั้งแอปที่ไม่รู้จัก\" ในหน้าตั้งค่าของ Android แล้วกลับมาแตะติดตั้งอีกครั้ง"
    override val updateInstallDialogConfirm = "ไปหน้าตั้งค่า"
    override val updateDrawerBadge = "ใหม่"
    override val updatePolicyNote = "หมายเหตุ: การอัปเดตด้วยไฟล์ APK ภายนอกเหมาะสำหรับเวอร์ชันที่ติดตั้งจาก GitHub Releases"
}

object EnglishStrings : OmniStrings {
    override val appName = "AetherDeckAi"
    override val creatorLabel = "Created by"
    override val creatorName = "NonKungCh"

    override val navChat = "Chat"
    override val navMcp = "MCP"
    override val navSkills = "Skills"
    override val navLinux = "Linux"
    override val navSettings = "Settings"

    override val online = "Online"
    override val offline = "Offline"
    override val offlineBanner = "Offline mode — local history, skills, and LAN Ollama remain available"
    override val save = "Save"
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val edit = "Edit"
    override val close = "Close"
    override val add = "Add"
    override val copy = "Copy"
    override val copied = "Copied"
    override val enabled = "Enabled"
    override val disabled = "Disabled"
    override val testConnection = "Test Connection"
    override val testing = "Testing..."
    override val connected = "Connected"
    override val disconnected = "Disconnected"
    override val error = "Error"
    override val search = "Search"
    override val retry = "Retry"
    override val done = "Done"

    override val newChat = "New Chat"
    override val chatHistory = "Chat History"
    override val searchChats = "Search chats..."
    override val noChatsYet = "No conversations yet"
    override val welcomeTitle = "Welcome to AetherDeckAi"
    override val welcomeSubtitle = "Multi-provider BYOK AI studio with MCP tools, installable skills, and Linux Workspace"
    override val quickSetupKeys = "Add API Key / Ollama"
    override val quickOpenSkills = "Browse AI Skills"
    override val quickOpenLinux = "Open Linux Workspace"
    override val messageHint = "Message AetherDeckAi..."
    override val send = "Send"
    override val stop = "Stop"
    override val selectModel = "Select Model"
    override val activeSkills = "Active Skills"
    override val activeMcp = "Active MCP"
    override val missingKeyTitle = "API key not configured"
    override val missingKeyHint = "Add an API key for this provider or switch to local Ollama to start chatting."
    override val openSettings = "Open Settings"
    override val runInLinux = "Run in Linux"
    override val previewHtml = "Preview HTML"
    override val pinChat = "Pin"
    override val unpinChat = "Unpin"
    override val deleteChat = "Delete chat"
    override val thinking = "Thinking..."
    override val promptSuggest1 = "Build a sleek dark HTML/CSS dashboard preview"
    override val promptSuggest2 = "Review best practices for securing a REST API"
    override val promptSuggest3 = "Summarize essential Linux commands for Docker & logs"
    override val toolExecuted = "Tool execution"
    override val offlineChatHint = "Offline: Ollama / local LAN URL only"
    override val clearChatConfirm = "Delete this conversation?"

    override val mcpTitle = "MCP Connections"
    override val mcpSubtitle = "Connect GitHub, Supabase, Vercel, and keyless or web-auth MCP servers"
    override val addCustomMcp = "Add Custom MCP"
    override val editMcp = "Edit MCP"
    override val mcpNameLabel = "MCP Server Name"
    override val mcpEndpointLabel = "Endpoint URL (HTTP / JSON-RPC)"
    override val mcpTokenLabel = "Auth Token (optional — device-only)"
    override val mcpTokenHint = "Leave blank for public or web-auth MCP servers (encrypted locally)"
    override val mcpDescLabel = "Description"
    override val mcpPresetLabel = "Preset Type"
    override val syncTools = "Discover Tools"
    override val discoveredTools = "Discovered Tools"
    override val noToolsDiscovered = "No tools yet — tap \"Connect\" for keyless sync or web sign-in"
    override val mcpSecurityNote = "Many MCP servers need no API key — tap Connect to sync or open their web sign-in page."
    override val mcpTestSuccess = "MCP connected successfully"
    override val mcpTestFailed = "MCP connection failed"
    override val mcpConnectedCount = "Enabled"
    override val mcpNoKeyBadge = "No key needed"
    override val mcpWebAuthBadge = "Web auth"
    override val mcpAuthRequired = "Web sign-in required"
    override val mcpOpenConnectPage = "Open Connect Page"
    override val mcpConnectButton = "Connect"
    override val mcpTokenOptionalHint = "Optional — leave blank for keyless or browser-auth MCP servers"
    override val mcpAutoOpenAuthHint = "Token required — open the token page below or paste your token"
    override val mcpNoBrowserError = "No browser app found to open this link"

    override val skillsTitle = "AI Skills Library"
    override val skillsSubtitle = "No bundled skills — create your own or import files, .zip packs, or GitHub URLs"
    override val createSkill = "Create Skill"
    override val editSkill = "Edit Skill"
    override val importMarkdown = "Import Markdown"
    override val skillNameLabel = "Skill Name"
    override val skillDescLabel = "Short Description"
    override val skillCategoryLabel = "Category"
    override val skillInstructionsLabel = "System Instructions / Markdown"
    override val skillTagsLabel = "Tags (comma-separated)"
    override val skillBuiltInBadge = "Built-in"
    override val skillCustomBadge = "Custom"
    override val skillInstalled = "Installed"
    override val skillNotInstalled = "Not installed"
    override val installSkill = "Install"
    override val uninstallSkill = "Uninstall"
    override val allCategories = "All"
    override val skillsActiveCount = "Active"
    override val importPasteHint = "Paste Markdown skill content here (first heading becomes the name)..."

    override val linuxTitle = "Linux Workspace"
    override val linuxSubtitle = "Watch AI work through a Terminal, file explorer, and live HTML preview"
    override val modeLocalSandbox = "Local Sandbox"
    override val modeRemoteLinux = "Remote Linux"
    override val badgeLocalSandbox = "Local Sandbox Mode"
    override val badgeLiveRemote = "Live Remote Linux"
    override val tabTerminal = "Terminal"
    override val tabFiles = "Files"
    override val tabPreview = "Preview"
    override val commandHint = "Type Linux command e.g. ls, cat index.html, help"
    override val runCommand = "Run"
    override val clearTerminal = "Clear"
    override val configureRemote = "Configure Remote"
    override val remoteUrlLabel = "Remote Linux API URL"
    override val remoteTokenLabel = "Bearer Token (device-only)"
    override val remoteUrlHint = "Expects POST /exec returning JSON { stdout, stderr }"
    override val remoteNotice = "Connected to your own remote Linux sandbox endpoint"
    override val localSandboxNotice = "In-device simulated sandbox — run commands, inspect files, and preview HTML without a server"
    override val emptyFiles = "No workspace files yet"
    override val emptyPreview = "No HTML file to preview — tap \"Preview\" on a chat code block or create a demo page"
    override val fileViewer = "File Viewer"
    override val runPreviewSample = "Generate Demo HTML"
    override val terminalWelcome = "AetherDeckAi Linux Workspace ready — type help for available commands"
    override val quickCmdLs = "ls -la"
    override val quickCmdTree = "find ."
    override val quickCmdUname = "uname -a"
    override val quickCmdDemoHtml = "Create demo.html"

    override val settingsTitle = "Settings"
    override val sectionProviders = "API Keys & AI Providers"
    override val sectionCloudSync = "Google Account & Cloud Sync"
    override val sectionPreferences = "Language & Theme"
    override val sectionAbout = "About"
    override val addCustomProvider = "Add Custom Provider"
    override val apiKeyLabel = "API Key"
    override val baseUrlLabel = "Base URL"
    override val modelIdLabel = "Default Model ID"
    override val keyStoredLocally = "Encrypted on-device only"
    override val fetchOllamaModels = "Fetch Ollama Models"
    override val modelsUpdated = "Models list updated"
    override val providerKeySaved = "Key saved"
    override val providerKeyMissing = "Key missing"
    override val providerReadyOffline = "Offline / LAN ready"
    override val fetchModelsBtn = "Fetch Models"
    override val selectModelLabel = "AI Model (auto-loaded)"
    override val configuredProvidersHeader = "Configured"
    override val setupKeyToUse = "Tap to add key"
    override val modelsAutoHint = "Models are loaded automatically from your API key"
    override val signInWithGoogle = "Sign in with Google"
    override val signOut = "Sign Out"
    override val signedInAs = "Signed in as"
    override val notSignedIn = "Not signed in — data is saved offline on-device"
    override val syncNow = "Sync Now"
    override val syncing = "Syncing..."
    override val lastSynced = "Last synced"
    override val neverSynced = "Never synced"
    override val syncSuccess = "Synced chats, settings, encrypted API keys, skills, and MCP"
    override val syncFailed = "Sync failed"
    override val syncPrivacyNote = "Remembers chats, settings, skills, MCP, and API keys (AES-256-GCM encrypted per account) across sign-in and new accounts."
    override val languageLabel = "Application Language"
    override val themeLabel = "Appearance"
    override val themeDark = "Dark"
    override val themeLight = "Light"
    override val themeSystem = "System"
    override val aboutDesc = "Multi-provider BYOK AI chat studio featuring MCP connections, installable skills, Linux Workspace, and offline-first storage."
    override val versionLabel = "Version 2.3.1-bata"
    override val securitySummaryTitle = "Privacy & Safeguards"
    override val securitySummaryBody = "All API keys and tokens are encrypted with Android Keystore on-device only. HTML Preview runs sandboxed with file and script restrictions."

    override val desktopTab = "Desktop"
    override val desktopInstallTitle = "AetherOS Desktop (Windows-style)"
    override val desktopInstallSubtitle = "Optional Linux desktop simulation inspired by Windows / Zorin OS / Linux Mint with Taskbar, Start Menu, floating windows, and animated AI cursor control. Leave uninstalled for Terminal-only mode."
    override val desktopInstallButton = "Install Desktop Mode"
    override val desktopInstalling = "Installing..."
    override val desktopUninstall = "Uninstall Desktop"
    override val desktopLaunchButton = "Launch Desktop"
    override val desktopBackToTerminal = "Back to Terminal"
    override val desktopAiControl = "AI Control"
    override val desktopAiRunning = "AI controlling desktop"
    override val desktopAiStop = "Stop AI"
    override val desktopAiTaskHint = "Ask AI to build dashboard, check files, edit README..."
    override val desktopTaskDashboard = "Build & preview dashboard"
    override val desktopTaskSysCheck = "System check & files"
    override val desktopTaskEditReadme = "Update README.md"
    override val desktopStartMenu = "Start"
    override val desktopAppTerminal = "Terminal"
    override val desktopAppFiles = "Files"
    override val desktopAppEditor = "Code Editor"
    override val desktopAppPreview = "Preview"
    override val desktopSimulationBadge = "Desktop Simulation"
    override val desktopInstallStep1 = "Preparing Window Manager..."
    override val desktopInstallStep2 = "Installing Taskbar & Start Menu..."
    override val desktopInstallStep3 = "Linking AI Cursor Control..."
    override val desktopAiNote = "Pick a workflow or type a task to watch the AI move the cursor, launch apps, run commands, and show results live."

    override val greetingMorning = "Morning"
    override val greetingAfternoon = "Afternoon"
    override val greetingEvening = "Evening"
    override val whatShouldWeWorkOn = "What should we work on?"
    override val describeTaskHint = "Describe a task or ask a question"
    override val modeCloud = "Cloud"
    override val modeLocal = "Local"
    override val modePc = "PC"
    override val modePcConnected = "PC Ready"
    override val modePcOffline = "PC Offline"
    override val noContextPill = "No skills"
    override val openMenu = "Open chat menu"
    override val pinnedChats = "Pinned"
    override val recentChats = "Recent chats"
    override val keyReadyLabel = "Ready"
    override val quickActions = "Quick actions"

    override val navTools = "Tools"
    override val toolsTitle = "MCP & AI Skills"
    override val toolsSubtitle = "Manage MCP servers and AI skills organized by category in one place"
    override val sectionAll = "All"
    override val sectionMcp = "MCP Servers"
    override val sectionSkills = "AI Skills"

    override val providerNameLabel = "Provider Name"
    override val modelsCsvLabel = "Models (comma-separated)"
    override val showKey = "Show key"
    override val hideKey = "Hide key"

    override val attachImage = "Attach Image"
    override val attachAudio = "Attach Audio"
    override val attachAnyFile = "Attach Any File"
    override val grantFolderAccess = "Grant Folder Access for AI"
    override val revokeFolderAccess = "Revoke Folder"
    override val folderAccessTitle = "Device Folder Access"
    override val folderAccessActive = "AI can browse:"
    override val folderAccessEmpty = "No folder granted — AI can only read files you approve"
    override val outsideFilePermTitle = "File Access Permission"
    override val outsideFilePermBody = "This file is outside your authorized folder. Allow choosing and letting the AI read it?"
    override val allowAccess = "Allow"
    override val attachmentAdded = "Attached"
    override val attachmentFailed = "Failed to read file"
    override val folderGrantedMsg = "Folder access granted for AI"
    override val folderRevokedMsg = "Folder access revoked"
    override val attachmentLimitHint = "Supports images, audio (mp3/wav/m4a/ogg), PDF, code, docs, and ZIP"

    override val importTabPaste = "Paste"
    override val importTabFileZip = "File / ZIP"
    override val importTabGithub = "GitHub"
    override val pickSkillFileBtn = "Pick skill file (.md / .txt / .json / .zip)"
    override val skillFileSupportedHint = "Supports .md, .txt, .json, .yaml, and multi-skill .zip packs"
    override val githubUrlLabel = "GitHub Repo or File URL"
    override val githubUrlHint = "e.g. https://github.com/user/repo or direct SKILL.md link"
    override val importFetchBtn = "Fetch & Install"
    override val skillImportedCount = "Skills imported"
    override val skillImportFailed = "Skill import failed"

    override val aiGroupsTitle = "AI Model Groups (Multi-Model)"
    override val createGroupBtn = "Create Group"
    override val editGroupTitle = "Edit AI Group"
    override val groupNameLabel = "Group name e.g. Coding Council"
    override val selectGroupMembersHint = "Pick at least 2 models to collaborate on each prompt"
    override val leadModelLabel = "Lead synthesizer model"
    override val groupModeBadge = "AI Group"
    override val groupNeedMembersError = "Select at least 2 models for the group"
    override val groupEmptyHint = "No groups yet — tap Create Group to combine multiple models"
    override val groupNoReadyMembers = "No models in this group have an API key configured"
    override val groupSummaryHeader = "Combined Conclusion"
    override val groupThinkingLabel = "Multiple AI models are thinking together..."
    override val groupSearchHint = "Search models or providers..."
    override val groupAllProvidersLabel = "All"
    override val groupSelectedCountLabel = "Selected"
    override val groupTotalModelsLabel = "Total models"

    override val permOnboardingTitle = "Set Up Permissions"
    override val permOnboardingSubtitle = "Configure notifications, files, and images once so AetherDeckAi works smoothly while staying Android-safe."
    override val permNotifTitle = "Notifications"
    override val permNotifDesc = "Get notified when AI replies finish in the background, skills finish importing, or MCP status changes."
    override val permFolderTitle = "File Access"
    override val permFolderDesc = "Tap once to allow a folder so AI can read all files inside without picking them one by one (Android SAF privacy standard)."
    override val permImagesTitle = "All Images Access"
    override val permImagesDesc = "Tap allow to immediately pick any or multiple photos from your entire gallery via Android's zero-permission Photo Picker."
    override val permAllowBtn = "Allow Notifications"
    override val permGrantedBadge = "Allowed"
    override val permReadyBadge = "Ready"
    override val permSelectFolderBtn = "Allow File Access"
    override val permVerifyImagesBtn = "Allow All Images"
    override val permContinueBtn = "Continue"
    override val permSkipBtn = "Skip for now"
    override val permNotifSettingsTitle = "Notification Permission"
    override val permNotifSettingsGranted = "Enabled — alerts for background AI replies, skill imports, and MCP status."
    override val permNotifSettingsDenied = "Not allowed yet — enable to receive alerts."
    override val permNotifSettingsEnableBtn = "Enable Alerts"
    override val permNotifOpenSettingsBtn = "System Settings"

    override val updateCardTitle = "App Updates"
    override val updateCurrentVersionLabel = "Current version"
    override val updateRepoLabel = "Website update URL or GitHub repo"
    override val updateRepoHint = "e.g. https://.../updates.json or NonKungCh/AetherDeckAi"
    override val updateSaveRepoBtn = "Save"
    override val updateCheckBtn = "Check for Updates"
    override val updateCheckingLabel = "Checking for newer releases..."
    override val updateUpToDateLabel = "You are on the latest version"
    override val updateAvailableBadge = "Update"
    override val updateNewVersionTitle = "New version available"
    override val updateDownloadInstallBtn = "Download & Update"
    override val updateInstallNowBtn = "Install Update"
    override val updateDownloadingLabel = "Downloading APK..."
    override val updateOpenReleaseBtn = "Open Release Page"
    override val updateNoRepoHint = "Enter a website URL (loads updates.json) or GitHub owner/repo."
    override val updateNoApkAssetHint = "No .apk asset found in this release. Open the release page to download."
    override val updateLastCheckedLabel = "Last checked"
    override val updateNeverCheckedLabel = "Never checked"
    override val updateRepoSavedMsg = "Update source saved"
    override val updateRepoInvalidMsg = "Invalid format. Use an https:// URL or GitHub owner/repo."
    override val updateInstallPermTitle = "Install Unknown Apps"
    override val updateInstallPermGranted = "Allowed — ready to install downloaded APK updates"
    override val updateInstallPermDenied = "Not allowed — enable permission before installing APK updates"
    override val updateInstallPermBtn = "Allow Installs"
    override val updateInstallDialogTitle = "External Install Permission Required"
    override val updateInstallDialogBody = "To update AetherDeckAi from a downloaded APK, please enable \"Install unknown apps\" in Android settings, then return and tap install."
    override val updateInstallDialogConfirm = "Open Settings"
    override val updateDrawerBadge = "New"
    override val updatePolicyNote = "Note: In-app APK updates are intended for builds distributed via GitHub Releases."
}

fun stringsFor(language: AppLanguage): OmniStrings =
    if (language == AppLanguage.TH) ThaiStrings else EnglishStrings

val LocalAppStrings = staticCompositionLocalOf<OmniStrings> { ThaiStrings }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.TH }
