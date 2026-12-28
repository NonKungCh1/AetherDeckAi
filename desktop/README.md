# AetherDeckAi Desktop (`1.0.0-bata`)

เชื่อมคอมพิวเตอร์ (Windows / macOS / Linux) เข้ากับแอปมือถือ **AetherDeckAi `2.3.0-bata`** และส่วนเสริมเว็บ **AetherDeckAi Browser Control `1.0.0-bata`** ด้วยบัญชีเดียวกัน

## ความสามารถ (หน้าต่างโปรแกรม IDE แบบ Antigravity — ไม่มีหน้าจอดำ ไม่มีแท็บเบราว์เซอร์)
- **File Explorer & Multi-tab Code Editor** เปิดโฟลเดอร์โปรเจกต์, สร้างไฟล์/โฟลเดอร์, แก้โค้ดพร้อมเลขบรรทัด, `Ctrl+S` บันทึก และ **HTML Preview** ในตัว
- **AI Agent Panel ในตัวโปรแกรม (BYOK)** รองรับ **Ollama (ในเครื่อง)**, Gemini, OpenAI, DeepSeek, OpenRouter และ Custom — สั่งค้นหา/อ่าน/เขียนไฟล์, เปิดโปรแกรม และควบคุมแท็บเว็บได้จากช่องแชทขวา
- **เปิดโปรแกรมบนคอม** (`vscode`, `chrome`, `edge`, `notepad`, `explorer`, `terminal`, `calculator`)
- **ควบคุมแท็บเว็บจริง** ผ่านส่วนเสริมเบราว์เซอร์ (`/browser-extension`) และจับคู่มือถือด้วยบัญชีเดียวกัน + Pairing Token

## วิธีเปิดใช้งาน

### Windows (แนะนำ — ไฟล์เดียว `.exe` เปิดเป็นหน้าต่างโปรแกรมทันที)
1. ดับเบิลคลิกไฟล์ **`AetherDeckAi-Desktop-1.0.0-bata.exe`**
   - *หมายเหตุ:* เนื่องจากเป็นไฟล์รุ่น beta ที่ยังไม่ได้เซ็นใบรับรองดิจิทัล หาก Windows SmartScreen แจ้งเตือน ให้กด **ข้อมูลเพิ่มเติม → เรียกใช้ต่อไป**
2. โปรแกรมจะเปิดเป็นหน้าต่าง **AetherDeckAi Desktop** แยกเฉพาะ (ไม่มีหน้าต่างจอดำ ไม่มีแถบ URL/แท็บ) และปิดการทำงานอัตโนมัติเมื่อกดปิดหน้าต่างหรือกดปุ่ม **ปิด**
3. กด **AI** เพื่อตั้งค่าโมเดล/API Key และกด **Sync** เพื่อคัดลอก **Pairing Token** & **Wi-Fi URL** ไปใส่ในแอปมือถือและส่วนเสริมเบราว์เซอร์

### macOS / Linux (หรือรันจากซอร์สโค้ด — ต้องมี Node.js 18+)
- **Windows (source):** ดับเบิลคลิก `start-windows.bat`
- **macOS / Linux:** รัน `chmod +x start-mac-linux.sh && ./start-mac-linux.sh`

## วิธีสร้างไฟล์ `.exe` ใหม่เอง
ต้องใช้ Node.js 22+:
```bash
npm run build:exe
```
ผลลัพธ์จะสร้างไฟล์ `.exe` ที่ `release/AetherDeckAi-Desktop-1.0.0-bata.exe` และไฟล์บีบอัดสำหรับเว็บที่ `docs/downloads/AetherDeckAi-Desktop-1.0.0-bata-win-x64.zip`
