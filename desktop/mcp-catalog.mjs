// Curated MCP presets mirroring the mobile app's McpCatalog (grouped cleanly for Plugins → MCP)
export const MCP_PRESETS = [
  {
    id: "github",
    name: "GitHub",
    presetType: "github",
    category: "Dev & Infrastructure",
    monogram: "GH",
    accent: "#6366f1",
    endpointUrl: "https://api.githubcopilot.com/mcp/",
    description: "ดู Repo สาธารณะ/ส่วนตัว ค้นหาโค้ด แก้ไฟล์ และจัดการ Issue/PR",
    authHint: "ใส่ GitHub Personal Access Token (PAT)"
  },
  {
    id: "supabase",
    name: "Supabase",
    presetType: "supabase",
    category: "Dev & Infrastructure",
    monogram: "SB",
    accent: "#10b981",
    endpointUrl: "https://mcp.supabase.com/mcp",
    description: "จัดการฐานข้อมูล SQL, ตาราง และโปรเจกต์ Supabase",
    authHint: "ใส่ Supabase Access Token"
  },
  {
    id: "vercel",
    name: "Vercel",
    presetType: "vercel",
    category: "Cloud & Hosting",
    monogram: "VC",
    accent: "#e2e8f0",
    endpointUrl: "https://mcp.vercel.com",
    description: "ตรวจ Deployment, Logs และจัดการเว็บโปรเจกต์บน Vercel",
    authHint: "ใส่ Vercel Bearer Token"
  },
  {
    id: "cloudflare",
    name: "Cloudflare",
    presetType: "cloudflare",
    category: "Cloud & Hosting",
    monogram: "CF",
    accent: "#f97316",
    endpointUrl: "https://docs.mcp.cloudflare.com/mcp",
    description: "ค้นหาเอกสารและจัดการ Workers / DNS บน Cloudflare",
    authHint: "ใส่ Cloudflare API Token (ถ้าจำเป็น)"
  },
  {
    id: "netlify",
    name: "Netlify",
    presetType: "netlify",
    category: "Cloud & Hosting",
    monogram: "NF",
    accent: "#14b8a6",
    endpointUrl: "https://netlify-mcp.netlify.app/mcp",
    description: "Deploy และจัดการเว็บไซต์ / Functions บน Netlify",
    authHint: "ใส่ Netlify Personal Access Token"
  },
  {
    id: "figma",
    name: "Figma",
    presetType: "figma",
    category: "Design & Creative",
    monogram: "FG",
    accent: "#ec4899",
    endpointUrl: "https://mcp.figma.com/mcp",
    description: "แปลงดีไซน์ Figma เป็นโค้ดและอ่าน Component tokens",
    authHint: "ใส่ Figma Access Token"
  },
  {
    id: "canva",
    name: "Canva",
    presetType: "canva",
    category: "Design & Creative",
    monogram: "CV",
    accent: "#38bdf8",
    endpointUrl: "https://mcp.canva.com/mcp",
    description: "สร้างและตรวจสอบงานดีไซน์บน Canva",
    authHint: "ต้องยืนยันสิทธิ์ Canva / Bearer Token"
  },
  {
    id: "google_drive",
    name: "Google Drive",
    presetType: "google_drive",
    category: "Google Workspace",
    monogram: "GD",
    accent: "#4285f4",
    endpointUrl: "https://www.googleapis.com/drive/v3",
    description: "ค้นหา อ่าน และจัดการไฟล์ใน Google Drive",
    authHint: "ใส่ Google OAuth Access Token"
  },
  {
    id: "google_docs",
    name: "Google Docs",
    presetType: "google_docs",
    category: "Google Workspace",
    monogram: "Dc",
    accent: "#60a5fa",
    endpointUrl: "https://docs.googleapis.com/v1",
    description: "อ่าน ร่าง และแก้ไขเอกสาร Google Docs",
    authHint: "ใส่ Google OAuth Access Token"
  },
  {
    id: "google_sheets",
    name: "Google Sheets",
    presetType: "google_sheets",
    category: "Google Workspace",
    monogram: "Gs",
    accent: "#22c55e",
    endpointUrl: "https://sheets.googleapis.com/v4",
    description: "อ่าน เขียน และจัดการตาราง Google Sheets",
    authHint: "ใส่ Google OAuth Access Token"
  },
  {
    id: "gmail",
    name: "Gmail",
    presetType: "gmail",
    category: "Google Workspace",
    monogram: "GM",
    accent: "#ef4444",
    endpointUrl: "https://gmail.googleapis.com/gmail/v1",
    description: "ค้นหา อ่าน และร่างอีเมล Gmail",
    authHint: "ใส่ Google OAuth Access Token"
  },
  {
    id: "mongodb",
    name: "MongoDB Atlas",
    presetType: "mongodb",
    category: "Dev & Infrastructure",
    monogram: "MG",
    accent: "#16a34a",
    endpointUrl: "https://mcp.mongodb.com",
    description: "ค้นหาและจัดการฐานข้อมูล MongoDB Atlas",
    authHint: "ใส่ MongoDB API Key / Token"
  },
  {
    id: "postman",
    name: "Postman",
    presetType: "postman",
    category: "DevTools & Security",
    monogram: "PM",
    accent: "#fb923c",
    endpointUrl: "https://mcp.postman.com/mcp",
    description: "จัดการ API Collections และทดสอบ Endpoints",
    authHint: "ใส่ Postman API Key"
  },
  {
    id: "firebase",
    name: "Firebase",
    presetType: "firebase",
    category: "Google Developer",
    monogram: "FB",
    accent: "#f59e0b",
    endpointUrl: "https://firebase.googleapis.com/v1beta1",
    description: "ดูโปรเจกต์ Firestore, Auth และบริการ Firebase",
    authHint: "ใส่ Google/Firebase Access Token"
  }
];
