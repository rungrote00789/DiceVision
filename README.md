# Dice Vision 3D — Android prototype

แอป Android สำหรับเปิดกล้องและทดลองอ่านแต้มลูกเต๋าสีแดงสูงสุด 3 ลูกแบบเรียลไทม์

## วิธีเปิดโปรเจกต์
1. แตก ZIP แล้วเปิดโฟลเดอร์ `DiceVisionAndroid` ด้วย Android Studio
2. ใช้ JDK 17 และ Android SDK Platform 35
3. รอ Gradle Sync ให้ดาวน์โหลด dependencies
4. ต่อมือถือ Android เปิด USB debugging แล้วกด Run หรือเลือก Build > Build APK(s)

## สิ่งที่ทำในต้นแบบนี้
- CameraX แสดงภาพกล้องหลังแบบสด
- วิเคราะห์เฟรมจากกล้องด้วย OpenCV
- ค้นหาบริเวณสีแดงในกรอบกลางภาพ
- นับจุดสีขาวภายในบริเวณที่คาดว่าเป็นลูกเต๋า
- แสดงแต้มแยกไม่เกิน 3 ลูกและผลรวม เมื่อได้ผลซ้ำต่อเนื่อง

## ข้อจำกัดสำคัญ
ตัวตรวจจับในรุ่นนี้เป็น computer-vision heuristic ไม่ใช่โมเดล AI ที่ผ่านการฝึก และยังไม่ผ่านการทดสอบกับอุปกรณ์/ถ้วยจริงหลายสภาพแสง ผลอาจคลาดเคลื่อนเมื่อมีวัตถุสีแดงอื่น แสงสะท้อน จุดถูกบัง ลูกเต๋าซ้อนกัน หรือพื้นหลังมีสีใกล้เคียง ควรทดสอบก่อนใช้งานจริง และไม่ควรใช้ผลลัพธ์เพื่อเดิมพันหรือการตัดสินใจที่มีมูลค่าเงิน

## Dependencies
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- CameraX 1.4.1
- OpenCV Android 4.10.0

## Build APK using an Android phone (GitHub Actions)
This ZIP includes `.github/workflows/build-apk.yml`. From a phone:
1. Create a GitHub account or sign in, then create a new repository.
2. Upload the extracted project files (including the hidden `.github` folder) to the repository's `main` branch.
3. Open the repository's Actions tab and run **Build Dice Vision APK** (or push to `main`).
4. When the workflow finishes successfully, open its run, scroll to Artifacts, and download `DiceVision-debug-apk`.
5. Extract the artifact ZIP and install the APK. Android may ask permission to install unknown apps.

A successful build is not guaranteed until the project compiles in CI. This prototype detector is experimental and must be validated with the real dice/camera.
