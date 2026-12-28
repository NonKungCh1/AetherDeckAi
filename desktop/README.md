# AetherDeckAi Desktop Companion (`1.0.0-bata`)

เชื่อมคอมพิวเตอร์ (Windows / macOS / Linux) เข้ากับแอปมือถือ **AetherDeckAi `2.3.0-bata`** และส่วนเสริมเว็บ **AetherDeckAi Browser Control `1.0.0-bata`** ด้วยบัญชีเดียวกัน

## ความสามารถ
- **ค้นหา / อ่าน / เขียนโค้ดลงไฟล์ในคอม** ภายในโฟลเดอร์ Workspace ที่อนุญาต (ป้องกัน path traversal)
- **เปิดโปรแกรมบนคอม** (`vscode`, `chrome`, `edge`, `notepad`, `explorer`, `terminal`, `calculator`)
- **เปิดเว็บไซต์และควบคุมแท็บเว็บจริง** ผ่านส่วนเสริมเบราว์เซอร์ (`/browser-extension`)
- **จับคู่ด้วยบัญชีเดียวกัน + Pairing Token** เพื่อความปลอดภัย

## วิธีเปิดใช้งาน (ต้องมี Node.js 18+)
- **Windows:** ดับเบิลคลิก `start-windows.bat`
- **macOS / Linux:** รัน `chmod +x start-mac-linux.sh && ./start-mac-linux.sh`
- เปิดหน้าแดชบอร์ดที่ `http://127.0.0.1:4789`
- คัดลอก **Pairing Token** และ **Mobile Wi-Fi URL** ไปใส่ในแอปมือถือ (**ตั้งค่า → AetherDeckAi PC Companion**) และส่วนเสริมเบราว์เซอร์
