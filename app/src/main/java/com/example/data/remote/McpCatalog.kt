package com.example.data.remote

import java.util.Locale

enum class McpCategory(
    val id: String,
    val titleTh: String,
    val titleEn: String,
    val accentHex: Long
) {
    GOOGLE_WORKSPACE(
        id = "google_workspace",
        titleTh = "Google Workspace",
        titleEn = "Google Workspace",
        accentHex = 0xFF4285F4
    ),
    GOOGLE_DEV(
        id = "google_dev",
        titleTh = "นักพัฒนา Google",
        titleEn = "Google Developer",
        accentHex = 0xFF34A853
    ),
    CLOUD_WEB(
        id = "cloud_web",
        titleTh = "คลาวด์ & โฮสติ้งเว็บ",
        titleEn = "Cloud & Hosting",
        accentHex = 0xFFF97316
    ),
    PRODUCTIVITY(
        id = "productivity",
        titleTh = "ทำงานร่วมกัน & เอกสาร",
        titleEn = "Productivity & Docs",
        accentHex = 0xFF8B5CF6
    ),
    DESIGN_MEDIA(
        id = "design_media",
        titleTh = "ดีไซน์ & สื่อสร้างสรรค์",
        titleEn = "Design & Creative",
        accentHex = 0xFFEC4899
    ),
    DEV_INFRA(
        id = "dev_infra",
        titleTh = "พัฒนา & โครงสร้างพื้นฐาน",
        titleEn = "Dev & Infrastructure",
        accentHex = 0xFF0EA5E9
    ),
    DEVTOOLS_SECURITY(
        id = "devtools_security",
        titleTh = "DevTools, Auth & Security",
        titleEn = "DevTools, Auth & Security",
        accentHex = 0xFF10B981
    ),
    ROBOTICS_HARDWARE(
        id = "robotics_hardware",
        titleTh = "หุ่นยนต์ & ฮาร์ดแวร์",
        titleEn = "Robotics & Hardware",
        accentHex = 0xFFF59E0B
    ),
    SCIENCE_RESEARCH(
        id = "science_research",
        titleTh = "วิทยาศาสตร์ & วิจัย",
        titleEn = "Science & Research",
        accentHex = 0xFF14B8A6
    ),
    CUSTOM(
        id = "custom",
        titleTh = "กำหนดเอง",
        titleEn = "Custom",
        accentHex = 0xFF64748B
    )
}

data class McpCatalogItem(
    val id: String,
    val name: String,
    val presetType: String,
    val category: McpCategory,
    val descriptionTh: String,
    val descriptionEn: String,
    val endpointUrl: String,
    val authGuideUrl: String,
    val authHintTh: String,
    val monogram: String,
    val accentHex: Long
)

object McpCatalog {
    val browseCategories: List<McpCategory> = McpCategory.entries.filter { it != McpCategory.CUSTOM }

    val items: List<McpCatalogItem> = listOf(
        // 1. Google Workspace (6)
        McpCatalogItem(
            id = "google_docs",
            name = "Google Docs",
            presetType = "google_docs",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "อ่าน ร่าง และแก้ไขเอกสาร Google Docs",
            descriptionEn = "Read, draft, and edit docs.",
            endpointUrl = "https://docs.googleapis.com/v1",
            authGuideUrl = "https://console.cloud.google.com/apis/library/docs.googleapis.com",
            authHintTh = "เปิด Google Docs API และสร้าง OAuth/Access Token จาก Google Cloud Console",
            monogram = "Gd",
            accentHex = 0xFF4285F4
        ),
        McpCatalogItem(
            id = "google_sheets",
            name = "Google Sheets",
            presetType = "google_sheets",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "อ่าน เขียน และจัดรูปแบบสเปรดชีต Sheets",
            descriptionEn = "Read, write, and format spreadsheets.",
            endpointUrl = "https://sheets.googleapis.com/v4",
            authGuideUrl = "https://console.cloud.google.com/apis/library/sheets.googleapis.com",
            authHintTh = "เปิด Google Sheets API และรับ Token จาก Google Cloud Console",
            monogram = "Gs",
            accentHex = 0xFF0F9D58
        ),
        McpCatalogItem(
            id = "google_slides",
            name = "Google Slides",
            presetType = "google_slides",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "อ่าน แก้ไข และส่งออกงานนำเสนอ Slides",
            descriptionEn = "Read, edit, and export presentations.",
            endpointUrl = "https://slides.googleapis.com/v1",
            authGuideUrl = "https://console.cloud.google.com/apis/library/slides.googleapis.com",
            authHintTh = "เปิด Google Slides API ใน Google Cloud Console",
            monogram = "Sl",
            accentHex = 0xFFF4B400
        ),
        McpCatalogItem(
            id = "google_drive",
            name = "Google Drive",
            presetType = "google_drive",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "ค้นหา อัปโหลด ดาวน์โหลด และแชร์ไฟล์ใน Drive",
            descriptionEn = "Search, upload, download, and share files.",
            endpointUrl = "https://www.googleapis.com/drive/v3",
            authGuideUrl = "https://console.cloud.google.com/apis/library/drive.googleapis.com",
            authHintTh = "เปิด Google Drive API และสร้างสิทธิ์เข้าถึงใน Google Cloud Console",
            monogram = "Dr",
            accentHex = 0xFF34A853
        ),
        McpCatalogItem(
            id = "google_calendar",
            name = "Google Calendar",
            presetType = "google_calendar",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "เช็กเวลาว่าง นัดหมายกิจกรรม และตอบรับเชิญ",
            descriptionEn = "Check availability, schedule events, and RSVP.",
            endpointUrl = "https://www.googleapis.com/calendar/v3",
            authGuideUrl = "https://console.cloud.google.com/apis/library/calendar-json.googleapis.com",
            authHintTh = "เปิด Google Calendar API ใน Google Cloud Console",
            monogram = "31",
            accentHex = 0xFF4285F4
        ),
        McpCatalogItem(
            id = "gmail",
            name = "Gmail",
            presetType = "gmail",
            category = McpCategory.GOOGLE_WORKSPACE,
            descriptionTh = "ค้นหา อ่าน ร่าง และส่งอีเมลใน Gmail",
            descriptionEn = "Search, read, draft, and send emails in Gmail.",
            endpointUrl = "https://gmail.googleapis.com/gmail/v1",
            authGuideUrl = "https://console.cloud.google.com/apis/library/gmail.googleapis.com",
            authHintTh = "เปิด Gmail API ใน Google Cloud Console",
            monogram = "M",
            accentHex = 0xFFEA4335
        ),

        // 2. Google Developer (14)
        McpCatalogItem(
            id = "gemini_api",
            name = "Gemini API",
            presetType = "gemini_api",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "สร้างแอปและเวิร์กโฟลว์ด้วย Gemini API",
            descriptionEn = "Build applications and shell workflows with Gemini API.",
            endpointUrl = "https://generativelanguage.googleapis.com/v1beta",
            authGuideUrl = "https://aistudio.google.com/apikey",
            authHintTh = "รับ API Key จาก Google AI Studio",
            monogram = "Gm",
            accentHex = 0xFF4285F4
        ),
        McpCatalogItem(
            id = "chrome_devtools",
            name = "Chrome DevTools",
            presetType = "chrome_devtools",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "ดีบัก ตรวจสอบประสิทธิภาพ และออโตเมชันเว็บ",
            descriptionEn = "Reliable automation, in-depth debugging, and performance.",
            endpointUrl = "https://developer.chrome.com/docs/devtools",
            authGuideUrl = "https://github.com/ChromeDevTools/chrome-devtools-mcp",
            authHintTh = "ตั้งค่า endpoint ของ Chrome DevTools MCP server",
            monogram = "CD",
            accentHex = 0xFF34A853
        ),
        McpCatalogItem(
            id = "android_cli",
            name = "Android CLI",
            presetType = "android_cli",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "เครื่องมือและคู่มือหลักสำหรับพัฒนาแอป Android",
            descriptionEn = "Core tools and knowledge required to develop for Android.",
            endpointUrl = "https://developer.android.com/tools",
            authGuideUrl = "https://developer.android.com/studio",
            authHintTh = "เชื่อมต่อ Remote bridge หรือ MCP endpoint ของ Android CLI",
            monogram = "An",
            accentHex = 0xFF3DDC84
        ),
        McpCatalogItem(
            id = "firebase",
            name = "Firebase",
            presetType = "firebase",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "สร้างโปรโตไทป์ ฐานข้อมูล และรันแอปด้วย Firebase",
            descriptionEn = "Prototype, build & run modern apps with Firebase.",
            endpointUrl = "https://firebase.googleapis.com/v1beta1",
            authGuideUrl = "https://console.firebase.google.com/",
            authHintTh = "เข้าสู่ระบบ Firebase Console เพื่อตั้งค่าโปรเจกต์และ Token",
            monogram = "Fb",
            accentHex = 0xFFFFCA28
        ),
        McpCatalogItem(
            id = "google_antigravity_sdk",
            name = "Google Antigravity SDK",
            presetType = "antigravity_sdk",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "สร้าง AI Agent ด้วย Python SDK ของ Antigravity",
            descriptionEn = "Using the Google Antigravity Python SDK to build AI agents.",
            endpointUrl = "https://ai.google.dev/",
            authGuideUrl = "https://aistudio.google.com/apikey",
            authHintTh = "ใส่ API Key หรือ endpoint ของ Antigravity SDK server",
            monogram = "Ag",
            accentHex = 0xFF38BDF8
        ),
        McpCatalogItem(
            id = "google_dev_knowledge",
            name = "Google Developer Knowledge",
            presetType = "google_dev_knowledge",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "ค้นหาเอกสารทางการจากแพลตฟอร์ม Google ทั้งหมด",
            descriptionEn = "Search and retrieve official documentation across Google.",
            endpointUrl = "https://developers.google.com/",
            authGuideUrl = "https://console.cloud.google.com/apis/credentials",
            authHintTh = "รับ API Key จาก Google Cloud Console",
            monogram = "DK",
            accentHex = 0xFF4285F4
        ),
        McpCatalogItem(
            id = "modern_web_guidance",
            name = "Modern Web Guidance",
            presetType = "modern_web_guidance",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "อัปเดตมาตรฐานและเทคนิคพัฒนาเว็บยุคใหม่ให้ AI",
            descriptionEn = "Keep your coding agent up to date with the latest web.",
            endpointUrl = "https://web.dev/",
            authGuideUrl = "https://web.dev/explore",
            authHintTh = "เชื่อมต่อ MCP server หรืออ่านคู่มือ web.dev",
            monogram = "Wb",
            accentHex = 0xFF60A5FA
        ),
        McpCatalogItem(
            id = "google_maps_platform",
            name = "Google Maps Platform",
            presetType = "google_maps",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "เครื่องมือและ API แผนที่ เส้นทาง และสถานที่",
            descriptionEn = "Integration skill and tools for Google Maps Platform APIs.",
            endpointUrl = "https://maps.googleapis.com/maps/api",
            authGuideUrl = "https://console.cloud.google.com/google/maps-apis/credentials",
            authHintTh = "สร้าง Maps API Key ใน Google Cloud Console",
            monogram = "Mp",
            accentHex = 0xFF34A853
        ),
        McpCatalogItem(
            id = "dart_flutter",
            name = "Dart and Flutter",
            presetType = "flutter",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "ปลั๊กอินทางการสำหรับพัฒนาแอป Dart และ Flutter",
            descriptionEn = "Official plugin for Dart and Flutter development.",
            endpointUrl = "https://docs.flutter.dev/",
            authGuideUrl = "https://docs.flutter.dev/get-started",
            authHintTh = "เชื่อมต่อ Flutter MCP server endpoint ของคุณ",
            monogram = "Fl",
            accentHex = 0xFF02569B
        ),
        McpCatalogItem(
            id = "data_agent_kit",
            name = "Data Agent Kit",
            presetType = "data_agent_kit",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "ชุดสกิลสำหรับงานวิเคราะห์และประมวลผลข้อมูล",
            descriptionEn = "Specialized suite of skills for data workflows.",
            endpointUrl = "https://cloud.google.com/bigquery/docs",
            authGuideUrl = "https://console.cloud.google.com/bigquery",
            authHintTh = "ตั้งค่า Token / Endpoint ของ Data Agent Kit",
            monogram = "DA",
            accentHex = 0xFF4285F4
        ),
        McpCatalogItem(
            id = "google_cloud_developer",
            name = "Google Cloud Developer",
            presetType = "google_cloud",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "สร้าง ดีพลอย และจัดการบริการบน Google Cloud",
            descriptionEn = "Build, deploy, and manage Google Cloud with gcloud.",
            endpointUrl = "https://cloudresourcemanager.googleapis.com/v3",
            authGuideUrl = "https://console.cloud.google.com/",
            authHintTh = "เข้าสู่ระบบ Google Cloud Console เพื่อตั้งค่าสิทธิ์",
            monogram = "GC",
            accentHex = 0xFF38BDF8
        ),
        McpCatalogItem(
            id = "google_health_developer",
            name = "Google Health Developer",
            presetType = "google_health",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "ค้นหาเอกสารและ API ด้านสุขภาพของ Google",
            descriptionEn = "Search and retrieve Google Health API documentation.",
            endpointUrl = "https://developer.android.com/health-and-fitness",
            authGuideUrl = "https://console.cloud.google.com/",
            authHintTh = "เข้าสู่ระบบ Google Cloud / Android Health docs",
            monogram = "GH",
            accentHex = 0xFFEA4335
        ),
        McpCatalogItem(
            id = "google_home_developer",
            name = "Google Home Developer",
            presetType = "google_home",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "คู่มือทางการ Google Home, Matter และ OpenThread",
            descriptionEn = "Search official Google Home, Matter, and OpenThread docs.",
            endpointUrl = "https://developers.home.google.com/",
            authGuideUrl = "https://console.home.google.com/",
            authHintTh = "เข้าสู่ระบบ Google Home Developer Console",
            monogram = "Hm",
            accentHex = 0xFFFBBC04
        ),
        McpCatalogItem(
            id = "elephant_goldfish",
            name = "Elephant-Goldfish Model",
            presetType = "elephant_goldfish",
            category = McpCategory.GOOGLE_DEV,
            descriptionTh = "พัฒนาไอเดียร่วมกับบริบทและทบทวนเอกสารอย่างเป็นระบบ",
            descriptionEn = "Develop ideas with context and review documents.",
            endpointUrl = "https://ai.google.dev/",
            authGuideUrl = "https://aistudio.google.com/",
            authHintTh = "ใส่ Endpoint ของเซิร์ฟเวอร์ MCP และ API Key ถ้ามี",
            monogram = "EG",
            accentHex = 0xFFF59E0B
        ),

        // 3. Cloud, Hosting & Web (8)
        McpCatalogItem(
            id = "cloudflare",
            name = "Cloudflare",
            presetType = "cloudflare",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "สร้าง ดีพลอย และจัดการแอปบน Cloudflare Workers",
            descriptionEn = "Build, deploy and manage apps on Cloudflare Workers.",
            endpointUrl = "https://bindings.mcp.cloudflare.com/mcp",
            authGuideUrl = "https://dash.cloudflare.com/profile/api-tokens",
            authHintTh = "สร้าง API Token จาก Cloudflare Dashboard",
            monogram = "CF",
            accentHex = 0xFFF38020
        ),
        McpCatalogItem(
            id = "netlify",
            name = "Netlify",
            presetType = "netlify",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "สร้างและดีพลอยเว็บไซต์และ Edge Functions บน Netlify",
            descriptionEn = "Build and deploy on Netlify: functions & edge functions.",
            endpointUrl = "https://netlify-mcp.netlify.app/mcp",
            authGuideUrl = "https://app.netlify.com/user/applications#personal-access-tokens",
            authHintTh = "สร้าง Personal Access Token ใน Netlify",
            monogram = "Nl",
            accentHex = 0xFF00C7B7
        ),
        McpCatalogItem(
            id = "railway",
            name = "Railway",
            presetType = "railway",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "ดีพลอย ตั้งค่า และตรวจสอบแอปบน Railway",
            descriptionEn = "Deploy, configure, monitor, and troubleshoot apps.",
            endpointUrl = "https://backboard.railway.app/graphql/v2",
            authGuideUrl = "https://railway.com/account/tokens",
            authHintTh = "สร้าง API Token ใน Railway Account Settings",
            monogram = "Rw",
            accentHex = 0xFF94A3B8
        ),
        McpCatalogItem(
            id = "spacefast",
            name = "Spacefast",
            presetType = "spacefast",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "เปลี่ยนไอเดียเป็นเว็บไซต์ แดชบอร์ด หรือรายงานทันที",
            descriptionEn = "Turn an idea into a website, dashboard, or report.",
            endpointUrl = "https://mcp.spacefast.com/mcp",
            authGuideUrl = "https://www.google.com/search?q=Spacefast+MCP+API+key",
            authHintTh = "ใส่ Endpoint และ API Key ของ Spacefast",
            monogram = "S",
            accentHex = 0xFF22C55E
        ),
        McpCatalogItem(
            id = "vercel",
            name = "Vercel",
            presetType = "vercel",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "สร้างและดีพลอยเว็บแอปและ AI Agents บน Vercel",
            descriptionEn = "Build and deploy web apps and AI agents on Vercel.",
            endpointUrl = "https://mcp.vercel.com",
            authGuideUrl = "https://vercel.com/account/settings/tokens",
            authHintTh = "สร้าง Access Token จาก Vercel Account Settings",
            monogram = "▲",
            accentHex = 0xFFE2E8F0
        ),
        McpCatalogItem(
            id = "supabase",
            name = "Supabase",
            presetType = "supabase",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "จัดการฐานข้อมูล SQL, Auth และ Storage บน Supabase",
            descriptionEn = "Manage SQL databases, Auth, and Storage on Supabase.",
            endpointUrl = "https://mcp.supabase.com/mcp",
            authGuideUrl = "https://supabase.com/dashboard/account/tokens",
            authHintTh = "สร้าง Access Token ใน Supabase Dashboard",
            monogram = "Sb",
            accentHex = 0xFF10B981
        ),
        McpCatalogItem(
            id = "wix",
            name = "Wix",
            presetType = "wix",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "สร้างแอป Wix เว็บ headless และจัดการร้านค้า",
            descriptionEn = "Build Wix apps and headless sites, and manage stores.",
            endpointUrl = "https://mcp.wix.com/mcp",
            authGuideUrl = "https://manage.wix.com/account/api-keys",
            authHintTh = "สร้าง API Key ใน Wix Developer Center",
            monogram = "WX",
            accentHex = 0xFFCBD5E1
        ),
        McpCatalogItem(
            id = "wordpress",
            name = "WordPress",
            presetType = "wordpress",
            category = McpCategory.CLOUD_WEB,
            descriptionTh = "สร้าง เผยแพร่ และจัดการเว็บ WordPress.com และ Jetpack",
            descriptionEn = "Build, publish, and manage WordPress.com & Jetpack.",
            endpointUrl = "https://public-api.wordpress.com/wpcom/v2",
            authGuideUrl = "https://developer.wordpress.com/apps/",
            authHintTh = "สร้าง Application Password หรือ Token จาก WordPress.com",
            monogram = "W",
            accentHex = 0xFF21759B
        ),

        // 4. Productivity & Collaboration (11)
        McpCatalogItem(
            id = "anydo",
            name = "Any.do",
            presetType = "anydo",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "จัดการงานส่วนตัว บอร์ดทีม และรายการใน Any.do",
            descriptionEn = "Manage Any.do personal tasks, workspace boards.",
            endpointUrl = "https://mcp.any.do/mcp",
            authGuideUrl = "https://app.any.do/",
            authHintTh = "เข้าสู่ระบบ Any.do เพื่อเชื่อม Token",
            monogram = "Ad",
            accentHex = 0xFF2563EB
        ),
        McpCatalogItem(
            id = "atlassian_teamwork",
            name = "Atlassian Teamwork Graph CLI",
            presetType = "atlassian",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "เชื่อม Jira, Confluence และข้อมูลทีมจาก Atlassian",
            descriptionEn = "Atlassian's agent-first interface for Teamwork Graph.",
            endpointUrl = "https://mcp.atlassian.com/v1/sse",
            authGuideUrl = "https://id.atlassian.com/manage-profile/security/api-tokens",
            authHintTh = "สร้าง API Token ใน Atlassian Security Settings",
            monogram = "At",
            accentHex = 0xFF2684FF
        ),
        McpCatalogItem(
            id = "clickup",
            name = "ClickUp",
            presetType = "clickup",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "เชื่อมเวิร์กสเปซ ClickUp เพื่อจัดการงานและสปรินต์",
            descriptionEn = "Connect to your ClickUp workspace & tasks.",
            endpointUrl = "https://mcp.clickup.com/mcp",
            authGuideUrl = "https://app.clickup.com/settings/apps",
            authHintTh = "สร้าง Personal API Token ใน ClickUp Settings → Apps",
            monogram = "Cu",
            accentHex = 0xFF7B68EE
        ),
        McpCatalogItem(
            id = "docusign",
            name = "Docusign",
            presetType = "docusign",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "สร้าง ทดสอบ และดีบักการเชื่อมต่อเอกสาร Docusign",
            descriptionEn = "Build, test, and debug Docusign integrations.",
            endpointUrl = "https://mcp.docusign.com/mcp",
            authGuideUrl = "https://admindemo.docusign.com/",
            authHintTh = "รับ Access Token จาก Docusign Developer Account",
            monogram = "Ds",
            accentHex = 0xFF4C00FF
        ),
        McpCatalogItem(
            id = "dropbox",
            name = "Dropbox",
            presetType = "dropbox",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "ค้นหา ตรวจสอบ และสรุปไฟล์ใน Dropbox",
            descriptionEn = "Search, inspect, and summarize files in Dropbox.",
            endpointUrl = "https://api.dropboxapi.com/2",
            authGuideUrl = "https://www.dropbox.com/developers/apps",
            authHintTh = "สร้าง App และ Access Token ใน Dropbox Developers",
            monogram = "Db",
            accentHex = 0xFF0061FF
        ),
        McpCatalogItem(
            id = "granola",
            name = "Granola",
            presetType = "granola",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "สมุดจดประชุม AI เชื่อมบันทึกและสรุปการประชุม",
            descriptionEn = "The AI notepad for meetings.",
            endpointUrl = "https://mcp.granola.ai/mcp",
            authGuideUrl = "https://www.granola.ai/",
            authHintTh = "เข้าสู่ระบบ Granola เพื่อเชื่อมบัญชีหรือ Token",
            monogram = "Gr",
            accentHex = 0xFFA3E635
        ),
        McpCatalogItem(
            id = "linear",
            name = "Linear",
            presetType = "linear",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "จัดการ issues, cycles และโปรเจกต์ทีมบน Linear",
            descriptionEn = "The product development system for teams and agents.",
            endpointUrl = "https://mcp.linear.app/mcp",
            authGuideUrl = "https://linear.app/settings/api",
            authHintTh = "สร้าง Personal API Key ใน Linear Settings → API",
            monogram = "Ln",
            accentHex = 0xFF6366F1
        ),
        McpCatalogItem(
            id = "monday",
            name = "monday.com",
            presetType = "monday",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "วางแผนและติดตามงานบนบอร์ด monday.com",
            descriptionEn = "Plan and track work in monday.com.",
            endpointUrl = "https://mcp.monday.com/mcp",
            authGuideUrl = "https://monday.com/developers/v2",
            authHintTh = "สร้าง API Token จาก monday.com Developers",
            monogram = "Mn",
            accentHex = 0xFFFF3D57
        ),
        McpCatalogItem(
            id = "notion",
            name = "Notion",
            presetType = "notion",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "ค้นหา อ่าน และแก้ไขหน้าและฐานข้อมูล Notion",
            descriptionEn = "Connect to your Notion workspace.",
            endpointUrl = "https://mcp.notion.com/mcp",
            authGuideUrl = "https://www.notion.so/profile/integrations",
            authHintTh = "สร้าง Internal Integration Token จาก Notion Integrations",
            monogram = "N",
            accentHex = 0xFFE2E8F0
        ),
        McpCatalogItem(
            id = "pandadoc",
            name = "PandaDoc",
            presetType = "pandadoc",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "สร้างและส่งใบเสนอราคา สัญญา และเอกสารธุรกิจ",
            descriptionEn = "Create and send proposals, quotes, and contracts.",
            endpointUrl = "https://api.pandadoc.com/public/v1",
            authGuideUrl = "https://developers.pandadoc.com/",
            authHintTh = "สร้าง API Key ใน PandaDoc Settings → Integrations",
            monogram = "pd",
            accentHex = 0xFF47B881
        ),
        McpCatalogItem(
            id = "trello",
            name = "Trello",
            presetType = "trello",
            category = McpCategory.PRODUCTIVITY,
            descriptionTh = "จัดการบอร์ด ลิสต์ และการ์ดผ่าน Trello MCP",
            descriptionEn = "Official Trello plugin with the Trello MCP server.",
            endpointUrl = "https://api.trello.com/1",
            authGuideUrl = "https://trello.com/power-ups/admin",
            authHintTh = "สร้าง API Key และ Token จาก Trello Power-Ups Admin",
            monogram = "Tr",
            accentHex = 0xFF0079BF
        ),

        // 5. Design, Media & Creative (7)
        McpCatalogItem(
            id = "blender",
            name = "Blender",
            presetType = "blender",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "เชื่อม Blender Lab MCP เพื่อตรวจสอบและแก้ไขฉาก 3D",
            descriptionEn = "Connect to the official Blender Lab MCP server.",
            endpointUrl = "https://github.com/ahujasid/blender-mcp",
            authGuideUrl = "https://www.blender.org/download/",
            authHintTh = "ตั้งค่า URL ของ Blender MCP server บนเครื่องคอมของคุณ",
            monogram = "Bl",
            accentHex = 0xFFF5792A
        ),
        McpCatalogItem(
            id = "canva",
            name = "Canva",
            presetType = "canva",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "สร้าง แก้ไข ย่อขนาด และตรวจแบรนด์บน Canva",
            descriptionEn = "Create, edit, review, resize, and brand-check Canva.",
            endpointUrl = "https://mcp.canva.com/mcp",
            authGuideUrl = "https://www.canva.com/developers/",
            authHintTh = "สร้าง Token ใน Canva Developers",
            monogram = "Cv",
            accentHex = 0xFF00C4CC
        ),
        McpCatalogItem(
            id = "figma",
            name = "Figma",
            presetType = "figma",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "แปลงดีไซน์ Figma เป็นโค้ดและแมปคอมโพเนนต์",
            descriptionEn = "Turn Figma designs into production code.",
            endpointUrl = "https://mcp.figma.com/mcp",
            authGuideUrl = "https://www.figma.com/settings",
            authHintTh = "สร้าง Personal Access Token ใน Figma Settings → Security",
            monogram = "Fg",
            accentHex = 0xFFA259FF
        ),
        McpCatalogItem(
            id = "invideo",
            name = "invideo",
            presetType = "invideo",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "เชื่อม AI กับโปรแกรมตัดต่อวิดีโอ invideo",
            descriptionEn = "Connect your agent to invideo's AI-native video editor.",
            endpointUrl = "https://mcp.invideo.io/mcp",
            authGuideUrl = "https://invideo.io/",
            authHintTh = "เข้าสู่ระบบ invideo เพื่อรับ Token หรือ Endpoint",
            monogram = "iv",
            accentHex = 0xFFFACC15
        ),
        McpCatalogItem(
            id = "kling_ai",
            name = "Kling AI",
            presetType = "kling_ai",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "สร้างและแก้ไขภาพด้วย Kling Image 4.0 และวิดีโอ AI",
            descriptionEn = "Create and edit images with Kling Image 4.0.",
            endpointUrl = "https://api.klingai.com/v1",
            authGuideUrl = "https://app.klingai.com/global/dev/api-key",
            authHintTh = "สร้าง API Key จาก Kling AI Developer Portal",
            monogram = "Kl",
            accentHex = 0xFFCBD5E1
        ),
        McpCatalogItem(
            id = "mobbin",
            name = "Mobbin",
            presetType = "mobbin",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "ให้ AI ค้นหน้าจอ UI แอปจริงกว่า 600,000+ หน้า",
            descriptionEn = "Give your AI agent 600,000+ real app screens.",
            endpointUrl = "https://mcp.mobbin.com/mcp",
            authGuideUrl = "https://mobbin.com/",
            authHintTh = "เข้าสู่ระบบ Mobbin เพื่อรับ API Key",
            monogram = "Mb",
            accentHex = 0xFFE2E8F0
        ),
        McpCatalogItem(
            id = "stitch_design",
            name = "Stitch Design",
            presetType = "stitch_design",
            category = McpCategory.DESIGN_MEDIA,
            descriptionTh = "สำรวจและร่างดีไซน์บนแคนวาสสดจาก Prompt",
            descriptionEn = "Explore designs on a live canvas from a prompt.",
            endpointUrl = "https://stitch.withgoogle.com/",
            authGuideUrl = "https://stitch.withgoogle.com/",
            authHintTh = "เข้าสู่ระบบ Stitch Design เพื่อรับ Endpoint/Token",
            monogram = "••",
            accentHex = 0xFF94A3B8
        ),

        // 6. Developer & Infrastructure (15)
        McpCatalogItem(
            id = "github",
            name = "GitHub",
            presetType = "github",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "จัดการ repos, PRs, issues และ GitHub Actions",
            descriptionEn = "Manage repos, PRs, issues, and GitHub Actions.",
            endpointUrl = "https://api.githubcopilot.com/mcp/",
            authGuideUrl = "https://github.com/settings/tokens/new?description=AetherDeckAi+MCP&scopes=repo,read:org",
            authHintTh = "สร้าง GitHub Personal Access Token (PAT)",
            monogram = "GH",
            accentHex = 0xFF38BDF8
        ),
        McpCatalogItem(
            id = "exabeam_soc",
            name = "Exabeam Agentic SOC",
            presetType = "exabeam",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "คัดกรองแจ้งเตือนและเคสความปลอดภัย Exabeam New-Scale",
            descriptionEn = "Triage Exabeam New-Scale alerts and cases end to end.",
            endpointUrl = "https://api.exabeam.com/",
            authGuideUrl = "https://www.exabeam.com/",
            authHintTh = "ใส่ Endpoint และ API Token ของ Exabeam",
            monogram = "Ex",
            accentHex = 0xFF22C55E
        ),
        McpCatalogItem(
            id = "expo",
            name = "Expo",
            presetType = "expo",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "พัฒนา ตรวจสอบ ดีพลอย และมอนิเตอร์แอปมือถือ Expo",
            descriptionEn = "Develop, verify, deploy, and monitor mobile apps.",
            endpointUrl = "https://mcp.expo.dev/mcp",
            authGuideUrl = "https://expo.dev/settings/access-tokens",
            authHintTh = "สร้าง Access Token จาก Expo Settings",
            monogram = "⌃",
            accentHex = 0xFFCBD5E1
        ),
        McpCatalogItem(
            id = "grafana_cloud",
            name = "Grafana Cloud",
            presetType = "grafana",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "ค้น metrics, logs, traces และ profiles ใน Grafana Cloud",
            descriptionEn = "Query Grafana Cloud metrics, logs, traces & profiles.",
            endpointUrl = "https://mcp.grafana.net/mcp",
            authGuideUrl = "https://grafana.com/orgs/",
            authHintTh = "สร้าง Service Account Token ใน Grafana Cloud",
            monogram = "Gf",
            accentHex = 0xFFF46800
        ),
        McpCatalogItem(
            id = "harness",
            name = "Harness",
            presetType = "harness",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "สร้างและดีบัก CI/CD pipelines และจัดการ deployments",
            descriptionEn = "Build and debug pipelines, manage deployments.",
            endpointUrl = "https://app.harness.io/gateway/api",
            authGuideUrl = "https://app.harness.io/",
            authHintTh = "สร้าง API Key ใน Harness Profile",
            monogram = "Hn",
            accentHex = 0xFF00ADE4
        ),
        McpCatalogItem(
            id = "incident_io",
            name = "incident.io",
            presetType = "incident_io",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "ตอบสนองและสืบสวน incident พร้อมจัดการเวร on-call",
            descriptionEn = "Respond to and investigate incidents, manage on-call.",
            endpointUrl = "https://mcp.incident.io/mcp",
            authGuideUrl = "https://app.incident.io/settings/api-keys",
            authHintTh = "สร้าง API Key ใน incident.io Settings",
            monogram = "io",
            accentHex = 0xFFF25533
        ),
        McpCatalogItem(
            id = "keenable",
            name = "Keenable",
            presetType = "keenable",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "ค้นหาเว็บและอ่านหน้าเว็บเป็น Markdown ที่สะอาด",
            descriptionEn = "Search the web and read any page as clean markdown.",
            endpointUrl = "https://mcp.keenable.com/mcp",
            authGuideUrl = "https://www.google.com/search?q=Keenable+MCP+API+key",
            authHintTh = "ใส่ Endpoint และ API Key ของ Keenable",
            monogram = "Ke",
            accentHex = 0xFF2563EB
        ),
        McpCatalogItem(
            id = "keenable_select",
            name = "Keenable SELECT",
            presetType = "keenable_select",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "ถามคำถามจากเว็บสดแล้วรับผลลัพธ์เป็นตาราง",
            descriptionEn = "Ask a question of the live web and get a table back.",
            endpointUrl = "https://select.keenable.com/mcp",
            authGuideUrl = "https://www.google.com/search?q=Keenable+SELECT+MCP",
            authHintTh = "ใส่ Endpoint และ API Key ของ Keenable SELECT",
            monogram = "KS",
            accentHex = 0xFF3B82F6
        ),
        McpCatalogItem(
            id = "leapwork_play",
            name = "Leapwork Play",
            presetType = "leapwork",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "สร้าง รัน และดีบักชุดทดสอบอัตโนมัติ Leapwork Play",
            descriptionEn = "Create, run and debug Leapwork Play tests.",
            endpointUrl = "https://mcp.leapwork.com/mcp",
            authGuideUrl = "https://www.leapwork.com/",
            authHintTh = "ใส่ API Key จาก Leapwork Workspace",
            monogram = "Lw",
            accentHex = 0xFF34D399
        ),
        McpCatalogItem(
            id = "mongodb_atlas",
            name = "MongoDB Atlas (Managed MCP)",
            presetType = "mongodb",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "เชื่อมฐานข้อมูล MongoDB Atlas ผ่าน Managed MCP",
            descriptionEn = "Official plugin for MongoDB Atlas hosted MCP.",
            endpointUrl = "https://cloud.mongodb.com/api/atlas/v2",
            authGuideUrl = "https://cloud.mongodb.com/",
            authHintTh = "สร้าง Atlas API Key / Access Token",
            monogram = "Mg",
            accentHex = 0xFF00ED64
        ),
        McpCatalogItem(
            id = "neo4j",
            name = "Neo4j",
            presetType = "neo4j",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "จัดการฐานข้อมูลกราฟ Neo4j และเขียนคำสั่ง Cypher",
            descriptionEn = "Agent skills for Neo4j graph database — write Cypher.",
            endpointUrl = "https://console.neo4j.io/",
            authGuideUrl = "https://console.neo4j.io/",
            authHintTh = "ใส่ Aura API Key หรือ MCP Endpoint ของ Neo4j",
            monogram = "N4",
            accentHex = 0xFF018BFF
        ),
        McpCatalogItem(
            id = "parallel",
            name = "Parallel",
            presetType = "parallel",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "ค้นหาเว็บแบบเรียลไทม์และดึงเนื้อหาหน้าเว็บด้วย Parallel",
            descriptionEn = "Search the live web and fetch page content.",
            endpointUrl = "https://api.parallel.ai/mcp",
            authGuideUrl = "https://parallel.ai/",
            authHintTh = "สร้าง API Key จาก Parallel Dashboard",
            monogram = "Pr",
            accentHex = 0xFF94A3B8
        ),
        McpCatalogItem(
            id = "pingone",
            name = "PingOne",
            presetType = "pingone",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "จัดการระบบตัวตนและสิทธิ์แบบ multi-tenant ด้วย PingOne",
            descriptionEn = "Agent plugin for PingOne multi-tenant identity.",
            endpointUrl = "https://api.pingone.com/v1",
            authGuideUrl = "https://www.pingidentity.com/",
            authHintTh = "ใส่ Access Token และ Environment Endpoint ของ PingOne",
            monogram = "P1",
            accentHex = 0xFFB3282D
        ),
        McpCatalogItem(
            id = "postman",
            name = "Postman",
            presetType = "postman",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "จัดการ collections, tests และเวิร์กโฟลว์ API ของ Postman",
            descriptionEn = "Equip your AI with specialized Postman skills.",
            endpointUrl = "https://mcp.postman.com/mcp",
            authGuideUrl = "https://web.postman.co/settings/me/api-keys",
            authHintTh = "สร้าง Postman API Key ใน Settings → API Keys",
            monogram = "Pm",
            accentHex = 0xFFFF6C37
        ),
        McpCatalogItem(
            id = "qodo",
            name = "Qodo",
            presetType = "qodo",
            category = McpCategory.DEV_INFRA,
            descriptionTh = "สำรวจโค้ด ประวัติ repo และรีวิวโค้ดด้วย Qodo",
            descriptionEn = "Set up Qodo, explore code and repository history.",
            endpointUrl = "https://mcp.qodo.ai/mcp",
            authGuideUrl = "https://www.qodo.ai/",
            authHintTh = "เข้าสู่ระบบ Qodo เพื่อรับ API Key",
            monogram = "Qd",
            accentHex = 0xFF7C3AED
        ),

        // 7. DevTools, Auth & Security (12)
        McpCatalogItem(
            id = "arize_ax",
            name = "Arize AX",
            presetType = "arize_ax",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "ค้นโปรเจกต์ traces, datasets และการทดลองใน Arize AX",
            descriptionEn = "Query Arize AX projects, traces, datasets & experiments.",
            endpointUrl = "https://app.arize.com/api",
            authGuideUrl = "https://app.arize.com/",
            authHintTh = "สร้าง API Key ใน Arize Space Settings",
            monogram = "Ax",
            accentHex = 0xFFEC4899
        ),
        McpCatalogItem(
            id = "auth0",
            name = "Auth0",
            presetType = "auth0",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "เพิ่มระบบล็อกอิน MFA และ SSO ให้แอปด้วย Auth0",
            descriptionEn = "Add Auth0 authentication to any app: login, MFA, SSO.",
            endpointUrl = "https://mcp.auth0.com/mcp",
            authGuideUrl = "https://manage.auth0.com/",
            authHintTh = "สร้าง Management Token ใน Auth0 Dashboard",
            monogram = "A0",
            accentHex = 0xFFE2E8F0
        ),
        McpCatalogItem(
            id = "base44",
            name = "Base44",
            presetType = "base44",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "สร้างและดีพลอยแอป full-stack บน Base44",
            descriptionEn = "Build and deploy Base44 full-stack apps.",
            endpointUrl = "https://app.base44.com/api",
            authGuideUrl = "https://app.base44.com/",
            authHintTh = "เข้าสู่ระบบ Base44 เพื่อรับ API Token",
            monogram = "44",
            accentHex = 0xFFF97316
        ),
        McpCatalogItem(
            id = "better_stack",
            name = "Better Stack",
            presetType = "better_stack",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "สืบสวน incident เช็กเวร on-call และค้น logs",
            descriptionEn = "Investigate incidents, check on-call, and query logs.",
            endpointUrl = "https://mcp.betterstack.com/mcp",
            authGuideUrl = "https://telemetry.betterstack.com/team/0/api-tokens",
            authHintTh = "สร้าง API Token จาก Better Stack",
            monogram = "BS",
            accentHex = 0xFFCBD5E1
        ),
        McpCatalogItem(
            id = "browserbase",
            name = "Browserbase",
            presetType = "browserbase",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "ให้ AI ใช้เบราว์เซอร์จริง: เปิดเว็บ คลิก และพิมพ์",
            descriptionEn = "Give your agent a real browser: navigate, click, type.",
            endpointUrl = "https://mcp.browserbase.com/mcp",
            authGuideUrl = "https://www.browserbase.com/settings",
            authHintTh = "สร้าง API Key ใน Browserbase Settings",
            monogram = "B",
            accentHex = 0xFFEA580C
        ),
        McpCatalogItem(
            id = "clerk",
            name = "Clerk",
            presetType = "clerk",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "เพิ่มระบบสมาชิกและการยืนยันตัวตนด้วย Clerk",
            descriptionEn = "Add authentication and user management with Clerk.",
            endpointUrl = "https://api.clerk.com/v1",
            authGuideUrl = "https://dashboard.clerk.com/",
            authHintTh = "คัดลอก Secret Key จาก Clerk Dashboard",
            monogram = "Ck",
            accentHex = 0xFF6C47FF
        ),
        McpCatalogItem(
            id = "coderabbit",
            name = "CodeRabbit",
            presetType = "coderabbit",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "ระบบควบคุมคุณภาพและรีวิวโค้ดอัตโนมัติสำหรับ AI",
            descriptionEn = "Governance and control layer for agent code review.",
            endpointUrl = "https://api.coderabbit.ai/api/v1",
            authGuideUrl = "https://app.coderabbit.ai/",
            authHintTh = "สร้าง API Key จาก CodeRabbit Dashboard",
            monogram = "CR",
            accentHex = 0xFFEA580C
        ),
        McpCatalogItem(
            id = "context7",
            name = "Context7",
            presetType = "context7",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "ดึงเอกสารไลบรารีและเฟรมเวิร์กเวอร์ชันล่าสุด",
            descriptionEn = "Up-to-date documentation lookup for libraries.",
            endpointUrl = "https://mcp.context7.com/mcp",
            authGuideUrl = "https://context7.com/",
            authHintTh = "ใช้ฟรีหรือใส่ API Key จาก context7.com",
            monogram = "C7",
            accentHex = 0xFF10B981
        ),
        McpCatalogItem(
            id = "crowdstrike_falcon",
            name = "CrowdStrike Falcon",
            presetType = "crowdstrike",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "เชื่อม Falcon MCP สำหรับงานความปลอดภัยไซเบอร์",
            descriptionEn = "Official CrowdStrike-hosted MCP server.",
            endpointUrl = "https://api.crowdstrike.com/",
            authGuideUrl = "https://falcon.crowdstrike.com/",
            authHintTh = "สร้าง API Client Token ใน CrowdStrike Falcon Console",
            monogram = "CS",
            accentHex = 0xFFEF4444
        ),
        McpCatalogItem(
            id = "datadog",
            name = "Datadog",
            presetType = "datadog",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "ตรวจสอบระบบ Logs, APM และ Metrics ผ่าน Datadog",
            descriptionEn = "Use Datadog directly through a preconfigured MCP.",
            endpointUrl = "https://api.datadoghq.com/api/v2",
            authGuideUrl = "https://app.datadoghq.com/organization-settings/api-keys",
            authHintTh = "สร้าง API Key ใน Datadog Organization Settings",
            monogram = "Dd",
            accentHex = 0xFF632CA6
        ),
        McpCatalogItem(
            id = "dynatrace",
            name = "Dynatrace",
            presetType = "dynatrace",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "สืบสวนปัญหาบนระบบโปรดักชันด้วยข้อมูล Dynatrace",
            descriptionEn = "Investigate production issues with Dynatrace data.",
            endpointUrl = "https://www.dynatrace.com/",
            authGuideUrl = "https://www.dynatrace.com/platform/",
            authHintTh = "สร้าง Access Token จาก Dynatrace Environment",
            monogram = "Dt",
            accentHex = 0xFF84CC16
        ),
        McpCatalogItem(
            id = "endor_labs",
            name = "Endor Labs Agent Kit",
            presetType = "endor_labs",
            category = McpCategory.DEVTOOLS_SECURITY,
            descriptionTh = "เวิร์กโฟลว์แก้ไขช่องโหว่ SCA และคัดกรอง AI SAST",
            descriptionEn = "Packaged workflows for SCA remediation & AI SAST.",
            endpointUrl = "https://api.endorlabs.com/v1",
            authGuideUrl = "https://app.endorlabs.com/",
            authHintTh = "สร้าง API Token ใน Endor Labs Dashboard",
            monogram = "EL",
            accentHex = 0xFF10B981
        ),

        // 8. Robotics & Hardware (6)
        McpCatalogItem(
            id = "robotics_overview",
            name = "Robotics Overview",
            presetType = "robotics_overview",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "ภาพรวมและคู่มือเริ่มต้นเวิร์กโฟลว์ด้านหุ่นยนต์",
            descriptionEn = "Overview and routing guide for robotics workflows.",
            endpointUrl = "https://github.com/google-deepmind/mujoco",
            authGuideUrl = "https://mujoco.readthedocs.io/",
            authHintTh = "ตั้งค่า endpoint ของ Robotics MCP server",
            monogram = "Rb",
            accentHex = 0xFF3B82F6
        ),
        McpCatalogItem(
            id = "cad_simulation",
            name = "CAD and Simulation",
            presetType = "cad_simulation",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "สร้างโมเดล 3D CAD, PCB และจำลองฟิสิกส์แบบสด",
            descriptionEn = "Build 3D CAD models, PCBs & physics sims.",
            endpointUrl = "https://github.com/openscad/openscad",
            authGuideUrl = "https://openscad.org/",
            authHintTh = "เชื่อมต่อ CAD / Simulation MCP server endpoint",
            monogram = "3D",
            accentHex = 0xFF38BDF8
        ),
        McpCatalogItem(
            id = "robotics_planning",
            name = "Robotics Planning & Control",
            presetType = "robotics_planning",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "คาลิเบรต รับรู้ วางแผน และควบคุมหุ่นยนต์",
            descriptionEn = "Calibrate, perceive, plan, and control robots.",
            endpointUrl = "https://docs.ros.org/",
            authGuideUrl = "https://docs.ros.org/",
            authHintTh = "เชื่อมต่อ ROS / Robotics Control MCP server",
            monogram = "RC",
            accentHex = 0xFF0EA5E9
        ),
        McpCatalogItem(
            id = "mujoco",
            name = "Robotics Simulation (MuJoCo)",
            presetType = "mujoco",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "สร้างและตรวจสอบการจำลองหุ่นยนต์บน MuJoCo Studio",
            descriptionEn = "Build and inspect live MuJoCo Studio simulations.",
            endpointUrl = "https://mujoco.org/",
            authGuideUrl = "https://mujoco.readthedocs.io/",
            authHintTh = "เชื่อมต่อ MuJoCo MCP server endpoint",
            monogram = "M",
            accentHex = 0xFF2563EB
        ),
        McpCatalogItem(
            id = "human_robot_interaction",
            name = "Human-Robot Interaction",
            presetType = "hri",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "สกิลออกแบบการโต้ตอบระหว่างมนุษย์และหุ่นยนต์",
            descriptionEn = "HRI skills for expressive robot interaction.",
            endpointUrl = "https://docs.ros.org/",
            authGuideUrl = "https://docs.ros.org/",
            authHintTh = "เชื่อมต่อ HRI MCP server endpoint",
            monogram = "HR",
            accentHex = 0xFFA855F7
        ),
        McpCatalogItem(
            id = "robotics_hardware",
            name = "Robotics Hardware Design",
            presetType = "robotics_hardware",
            category = McpCategory.ROBOTICS_HARDWARE,
            descriptionTh = "ออกแบบและตรวจสอบชิ้นส่วนหุ่นยนต์สำหรับพิมพ์ 3D",
            descriptionEn = "Design, verify, and build 3D-printable robot tools.",
            endpointUrl = "https://docs.ros.org/",
            authGuideUrl = "https://docs.ros.org/",
            authHintTh = "เชื่อมต่อ Hardware Design MCP server endpoint",
            monogram = "HW",
            accentHex = 0xFFF59E0B
        ),

        // 9. Science & Research (7)
        McpCatalogItem(
            id = "science_overview",
            name = "Science Overview",
            presetType = "science_overview",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "ไฮไลต์และภาพรวมชุดเครื่องมือวิจัยวิทยาศาสตร์",
            descriptionEn = "Science highlights and overview of research tools.",
            endpointUrl = "https://deepmind.google/science/",
            authGuideUrl = "https://deepmind.google/science/",
            authHintTh = "เชื่อมต่อ Science MCP server หรือดูเอกสาร",
            monogram = "Sc",
            accentHex = 0xFFE2E8F0
        ),
        McpCatalogItem(
            id = "scientific_literature",
            name = "Scientific Literature",
            presetType = "scientific_literature",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "ค้นหา สังเคราะห์ และทบทวนเปเปอร์วิจัยวิทยาศาสตร์",
            descriptionEn = "Search, synthesize, and review scientific literature.",
            endpointUrl = "https://api.semanticscholar.org/graph/v1",
            authGuideUrl = "https://www.semanticscholar.org/product/api",
            authHintTh = "สร้าง API Key จาก Semantic Scholar (หรือใช้แบบสาธารณะ)",
            monogram = "Sl",
            accentHex = 0xFFEAB308
        ),
        McpCatalogItem(
            id = "structural_biology",
            name = "Structural Biology",
            presetType = "structural_biology",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "วิเคราะห์ลำดับ โครงสร้าง และหน้าที่ของโปรตีน",
            descriptionEn = "Analyze protein sequence, structure, and function.",
            endpointUrl = "https://alphafold.ebi.ac.uk/api",
            authGuideUrl = "https://alphafold.ebi.ac.uk/",
            authHintTh = "เชื่อมต่อ AlphaFold / Structural Biology MCP endpoint",
            monogram = "Sb",
            accentHex = 0xFFA855F7
        ),
        McpCatalogItem(
            id = "genomics",
            name = "Genomics",
            presetType = "genomics",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "วิเคราะห์พันธุศาสตร์ด้วย AlphaGenome และฐานข้อมูลจีโนม",
            descriptionEn = "AlphaGenome and genetics databases analysis.",
            endpointUrl = "https://rest.ensembl.org",
            authGuideUrl = "https://deepmind.google/science/",
            authHintTh = "เชื่อมต่อ Genomics MCP server หรือใส่ API Key",
            monogram = "Gn",
            accentHex = 0xFF22C55E
        ),
        McpCatalogItem(
            id = "chemistry",
            name = "Chemistry",
            presetType = "chemistry",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "ทำงานกับโครงสร้างโมเลกุล สมบัติ และปฏิกิริยาเคมี",
            descriptionEn = "Work with molecules, properties, and reactions.",
            endpointUrl = "https://pubchem.ncbi.nlm.nih.gov/rest/pug",
            authGuideUrl = "https://pubchem.ncbi.nlm.nih.gov/",
            authHintTh = "เชื่อมต่อ Chemistry MCP server endpoint",
            monogram = "Ch",
            accentHex = 0xFF3B82F6
        ),
        McpCatalogItem(
            id = "mass_spectrometry",
            name = "Mass Spectrometry",
            presetType = "mass_spectrometry",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "ชุดเครื่องมือวิเคราะห์ข้อมูล Mass Spectrometry (MS)",
            descriptionEn = "Tools for tandem mass spectrometry (MS).",
            endpointUrl = "https://www.ebi.ac.uk/pride/ws/archive/v2",
            authGuideUrl = "https://www.ebi.ac.uk/pride/",
            authHintTh = "เชื่อมต่อ Mass Spectrometry MCP server endpoint",
            monogram = "Ms",
            accentHex = 0xFFEF4444
        ),
        McpCatalogItem(
            id = "earth_science",
            name = "Earth Science",
            presetType = "earth_science",
            category = McpCategory.SCIENCE_RESEARCH,
            descriptionTh = "ชุดเครื่องมือวิเคราะห์ข้อมูลโลกและภูมิอากาศ",
            descriptionEn = "Collection of tools for earth science analysis.",
            endpointUrl = "https://earthengine.googleapis.com/",
            authGuideUrl = "https://earthengine.google.com/",
            authHintTh = "เชื่อมต่อ Earth Science MCP server หรือ Earth Engine Token",
            monogram = "Es",
            accentHex = 0xFF06B6D4
        )
    )

    private val byPreset: Map<String, McpCatalogItem> by lazy {
        items.associateBy { it.presetType.lowercase(Locale.US) }
    }

    fun findMatch(presetType: String, name: String, endpointUrl: String): McpCatalogItem? {
        val p = presetType.lowercase(Locale.US)
        if (p != "custom" && byPreset.containsKey(p)) return byPreset[p]
        val nameLower = name.lowercase(Locale.US).removeSuffix(" mcp").trim()
        items.firstOrNull { it.name.lowercase(Locale.US) == nameLower }?.let { return it }
        val urlLower = endpointUrl.lowercase(Locale.US)
        return items.firstOrNull { item ->
            val host = runCatching { java.net.URI(item.endpointUrl).host.orEmpty() }.getOrDefault("")
            host.isNotBlank() && host != "github.com" && host != "docs.ros.org" && host != "ai.google.dev" && urlLower.contains(host, ignoreCase = true)
        }
    }

    fun categoryForServer(presetType: String, name: String, endpointUrl: String): McpCategory {
        return findMatch(presetType, name, endpointUrl)?.category ?: McpCategory.CUSTOM
    }

    fun search(query: String, category: McpCategory?): List<McpCatalogItem> {
        val q = query.trim().lowercase(Locale.US)
        return items.filter { item ->
            val catOk = category == null || item.category == category
            if (!catOk) return@filter false
            if (q.isEmpty()) return@filter true
            item.name.lowercase(Locale.US).contains(q) ||
                item.descriptionTh.lowercase(Locale.US).contains(q) ||
                item.descriptionEn.lowercase(Locale.US).contains(q) ||
                item.category.titleTh.lowercase(Locale.US).contains(q) ||
                item.category.titleEn.lowercase(Locale.US).contains(q) ||
                item.presetType.lowercase(Locale.US).contains(q)
        }
    }
}
