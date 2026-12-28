# AetherDeckAi Desktop (`1.0.0-bata`)

โปรแกรมเดสก์ท็อป **Native Electron** (สถาปัตยกรรมเดียวกับ Antigravity / VS Code — **ไม่ใช่ WebApp** ไม่พึ่งพา Edge/Chrome `--app` และไม่มีหน้าต่างจอดำ)

## ความสามารถ
- **File Explorer & Multi-tab Code Editor** เปิดโฟลเดอร์โปรเจกต์ด้วย Native Dialog, สร้างไฟล์/โฟลเดอร์, แก้โค้ดพร้อมเลขบรรทัด, `Ctrl+S` บันทึก (ไม่มี HTML Web Preview)
- **AI Agent Panel ในตัว (BYOK)** รองรับ **Ollama (ในเครื่อง)**, Gemini, OpenAI, DeepSeek, OpenRouter และ Custom — สั่งค้นหา/อ่าน/เขียนไฟล์, เปิดโปรแกรม และควบคุมแท็บเว็บภายนอกผ่านส่วนเสริม
- **Headless JSON API Bridge** พอร์ต `4789` (รับเฉพาะคำสั่ง JSON จากแอปมือถือ `2.3.0-bata` และ Browser Extension `1.0.0-bata` — **ไม่เปิดหน้าเว็บ UI**)
- **IPC ภายในโปรแกรมโดยตรง** หน้าต่างโปรแกรมคุยกับตัวประมวลผลไฟล์และ AI ผ่าน Electron IPC โดยตรง

## วิธีเปิดใช้งาน
- **Windows (.exe):** ดาวน์โหลด **`AetherDeckAi-Desktop-1.0.0-bata.exe`** จาก GitHub Releases (สร้างอัตโนมัติด้วย `electron-builder` บน `windows-latest`)
- **รันจากซอร์สโค้ด (Windows / macOS / Linux):** ต้องมี Node.js 20+
  - Windows: ดับเบิลคลิก `start-windows.bat`
  - macOS / Linux: `chmod +x start-mac-linux.sh && ./start-mac-linux.sh`
- **สร้างไฟล์ `.exe` เองบน Windows:**
  ```bash
  cd desktop
  npm install
  npm run build:exe
  ```
  ผลลัพธ์จะอยู่ที่ `release/AetherDeckAi-Desktop-1.0.0-bata.exe`
