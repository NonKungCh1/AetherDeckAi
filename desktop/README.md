# AetherDeckAi Desktop Companion (`1.0.0-bata`)

เชื่อมคอมพิวเตอร์ (Windows / macOS / Linux) เข้ากับแอปมือถือ **AetherDeckAi `2.3.0-bata`** และส่วนเสริมเว็บ **AetherDeckAi Browser Control `1.0.0-bata`** ด้วยบัญชีเดียวกัน

## ความสามารถ
- **ค้นหา / อ่าน / เขียนโค้ดลงไฟล์ในคอม** ภายในโฟลเดอร์ Workspace ที่อนุญาต (ป้องกัน path traversal)
- **เปิดโปรแกรมบนคอม** (`vscode`, `chrome`, `edge`, `notepad`, `explorer`, `terminal`, `calculator`)
- **เปิดเว็บไซต์และควบคุมแท็บเว็บจริง** ผ่านส่วนเสริมเบราว์เซอร์ (`/browser-extension`)
- **จับคู่ด้วยบัญชีเดียวกัน + Pairing Token** เพื่อความปลอดภัย

## วิธีเปิดใช้งาน

### Windows (แนะนำ — ไฟล์เดียว `.exe` ไม่ต้องติดตั้ง Node.js)
1. ดับเบิลคลิกไฟล์ **`AetherDeckAi-Desktop-1.0.0-bata.exe`**
   - *หมายเหตุ:* เนื่องจากเป็นไฟล์รุ่น beta ที่ยังไม่ได้เซ็นใบรับรองดิจิทัล (unsigned) หาก Windows SmartScreen แจ้งเตือน ให้กด **More info → Run anyway**
2. ระบบจะเปิดหน้าแดชบอร์ด `http://127.0.0.1:4789` ให้อัตโนมัติ (เปิดหน้าต่างสีดำค้างไว้ขณะใช้งาน)
3. คัดลอก **Pairing Token** และ **Mobile Wi-Fi URL** ไปใส่ในแอปมือถือ (**ตั้งค่า → AetherDeckAi PC Companion**) และส่วนเสริมเบราว์เซอร์

### macOS / Linux (หรือรันจากซอร์สโค้ด — ต้องมี Node.js 18+)
- **Windows (source):** ดับเบิลคลิก `start-windows.bat`
- **macOS / Linux:** รัน `chmod +x start-mac-linux.sh && ./start-mac-linux.sh`

## วิธีสร้างไฟล์ `.exe` ใหม่เอง
ต้องใช้ Node.js 22+:
```bash
npm run build:exe
```
ไฟล์ผลลัพธ์จะถูกสร้างที่ `release/AetherDeckAi-Desktop-1.0.0-bata.exe` และ `docs/downloads/AetherDeckAi-Desktop-1.0.0-bata.exe`
