#!/usr/bin/env bash
# اعدادِ دستیِ باقی‌مانده در صفحه‌ها را نشان می‌دهد (باید تقریباً صفر باشد)
D=app/src/main/java/com/example/quizapp
echo "گوشهٔ دستی:";  grep -rnE "RoundedCornerShape\([0-9]+\.dp\)" $D/screens | grep -v DesignSystem.kt
echo "اندازهٔ متن دستی (زیر ۲۸):"; grep -rnE "fontSize = (1[0-9]|2[0-7])\.sp" $D/screens
echo "رنگ دستی:";   grep -rn "Color(0x" $D/screens
