# AetherDeckAi Desktop (`1.0.3-bata`)

โปรแกรมเดสก์ท็อป **Native Electron** (สถาปัตยกรรมเดียวกับ Antigravity / VS Code — **ไม่ใช่ WebApp** ไม่พึ่งพา Edge/Chrome `--app` และไม่มีหน้าต่างจอดำ)

## ความสามารถ
- **หน้าตาโปรแกรมแบบ Antigravity** แถบเมนูด้านบนใส, แถบซ้าย (`+ New Conversation`, `Automations`, `Plugins`, ประวัติแชท `Idle` ที่บันทึกในเครื่อง และ `Settings`), แถบพิมพ์คำสั่งกระจกสีม่วงลอยกลางหน้าจอ พร้อมโน้ต **Background Wallpaper (ฟีเจอร์ในอนาคต)**
- **Plugins (MCP & Skill เหมือนแอปมือถือ)** เพิ่ม/ทดสอบ/เปิดปิด **MCP Server** (JSON-RPC `tools/list` & `tools/call` + Preset แนะนำ) และนำเข้า **Skill (`.md`)** จากไฟล์ในเครื่อง, GitHub URL หรือวาง Markdown ได้โดยตรง
- **File Explorer & Multi-tab Code Editor** เปิดโฟลเดอร์โปรเจกต์ด้วย Native Dialog, สร้างไฟล์, แก้โค้ดพร้อมเลขบรรทัด, `Ctrl+S` บันทึก และปุ่ม **Ask AI** แนบไฟล์เข้าแชท (ไม่มี HTML Web Preview)
- **AI Agent Panel ในตัว (BYOK)** รองรับ **Ollama (ในเครื่อง)**, Gemini, OpenAI, DeepSeek, OpenRouter และ Custom — สั่งค้นหา/อ่าน/เขียนไฟล์, เปิดโปรแกรม, เรียก MCP tools และควบคุมแท็บเว็บภายนอกผ่านส่วนเสริม
- **Headless JSON API Bridge** พอร์ต `4789` (รับเฉพาะคำสั่ง JSON จากแอปมือถือ `2.4.0-bata` และ Browser Extension `1.0.0-bata` — **ไม่เปิดหน้าเว็บ UI**)
- **IPC ภายในโปรแกรมโดยตรง** หน้าต่างโปรแกรมคุยกับตัวประมวลผลไฟล์, Plugins และ AI ผ่าน Electron IPC โดยตรง

## วิธีเปิดใช้งาน
- **Windows (.exe):** ดาวน์โหลด **`AetherDeckAi-Desktop-1.0.3-bata.exe`** จาก GitHub Releases (สร้างอัตโนมัติด้วย `electron-builder` บน `windows-latest`)
- **รันจากซอร์สโค้ด (Windows / macOS / Linux):** ต้องมี Node.js 20+
  - Windows: ดับเบิลคลิก `start-windows.bat`
  - macOS / Linux: `chmod +x start-mac-linux.sh && ./start-mac-linux.sh`
- **สร้างไฟล์ `.exe` เองบน Windows:**
  ```bash
  cd desktop
  npm install
  npm run build:exe
  ```
  ผลลัพธ์จะอยู่ที่ `release/AetherDeckAi-Desktop-1.0.3-bata.exe`
